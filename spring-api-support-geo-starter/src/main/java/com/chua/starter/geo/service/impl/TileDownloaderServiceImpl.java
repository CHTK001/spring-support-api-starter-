package com.chua.starter.geo.service.impl;

import com.chua.starter.geo.config.GeoProperties;
import com.chua.starter.geo.model.Bounds;
import com.chua.starter.geo.model.TileSource;
import com.chua.starter.geo.service.TileCacheService;
import com.chua.starter.geo.service.TileDownloaderService;
import com.chua.starter.geo.util.TileMathUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.Proxy;
import java.net.ProxySelector;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import com.chua.common.support.utils.StringUtils;
import com.chua.common.support.utils.ArrayUtils;

/**
 * 瓦片下载服务实现，使用 虚拟 Thread + Semaphore 控制并发。
 *
 * @author CH
 * @since 1.0.0
 * @param source 源
 * @param x x
 * @param y y
 * @param z z
 * @return 构建瓷砖url的结果
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TileDownloaderServiceImpl implements TileDownloaderService {

    /**
     * download瓷砖。
     * @param source 源
     * @param bounds bounds
     * @param zoom zoom
     * @param proxy 代理
     * @param parallel 并行
     * @return download瓷砖的结果
     */
    private final GeoProperties properties;
    private final TileCacheService cacheService; // 缓存服务
    private static final int TILE_SIZE = 256; // 瓷砖大小

    @Override
    public DownloadResult downloadTiles(TileSource source, Bounds bounds, int zoom, String proxy, boolean parallel) {
        int[] tl = TileMathUtils.toTile(bounds.north(), bounds.west(), zoom);
        int[] br = TileMathUtils.toTile(bounds.south(), bounds.east(), zoom);
        int rowWidth = br[0] - tl[0] + 1;
        int total = rowWidth * (br[1] - tl[1] + 1);

        if (total == 0) {
            return new DownloadResult(Collections.emptyMap(), 0, 0, 0);
        }

        int concurrency = Math.min(properties.getTile().getMaxConcurrency(), total);
        Semaphore sem = new Semaphore(concurrency);
        AtomicInteger completed = new AtomicInteger(0);
        AtomicInteger failed = new AtomicInteger(0);
        Map<String, byte[]> results = new ConcurrentHashMap<>();

        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        CountDownLatch latch = new CountDownLatch(total);

        for (int idx = 0; idx < total; idx++) {
            final int i = idx;
            executor.submit(() -> {
                try {
                    sem.acquire();
                    int x = tl[0] + (i / rowWidth);
                    int y = tl[1] + (i % rowWidth);
                    String key = zoom + "_" + x + "_" + y;
                    String url = buildTileUrl(source, x, y, zoom);

                    if (properties.getTile().isCacheEnabled()) {
                        byte[] cached = cacheService.get(key);
                        if (ArrayUtils.isNotEmpty(cached)) {
                            results.put(key, cached);
                            completed.incrementAndGet();
                            latch.countDown();
                            return;
                        }
                    }

                    byte[] data = doDownload(url, source, proxy);
                    if (ArrayUtils.isNotEmpty(data)) {
                        if (properties.getTile().isCacheEnabled()) {
                            cacheService.put(key, data);
                        }
                        results.put(key, data);
                        completed.incrementAndGet();
                    } else {
                        failed.incrementAndGet();
                    }
                } catch (Exception e) {
                    failed.incrementAndGet();
                    log.warn("[{}] 瓦片下载异常: x={} y={} z={}: {}", source.id(),
                            tl[0] + (i / rowWidth), tl[1] + (i % rowWidth), zoom, e.getMessage());
                } finally {
                    sem.release();
                    latch.countDown();
                }
            });
        }

        try {
            latch.await(600, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("下载任务被中断");
        }
        executor.shutdown();

        /**
         * 执行download。
         * @param url url
         * @param source 源
         * @param proxy 代理
         * @return 执行download的结果
         */
        log.info("[{}] 瓦片下载完成: {}/{} 成功, {} 失败", source.id(),
                completed.get(), total, failed.get());
        return new DownloadResult(results, total, completed.get(), failed.get());
    }

    /**
     * 下载单张瓦片：拼 URL → 走缓存 → 回源下载。供前端底图代理端点按张取图。
     */
    @Override
    public byte[] downloadTile(TileSource source, int x, int y, int z, String proxy) {
        String key = source.id() + ":" + z + "_" + x + "_" + y;
        if (properties.getTile().isCacheEnabled()) {
            byte[] cached = cacheService.get(key);
            if (ArrayUtils.isNotEmpty(cached)) {
                return cached;
            }
        }
        String url = buildTileUrl(source, x, y, z);
        byte[] data = doDownload(url, source, proxy);
        if (ArrayUtils.isNotEmpty(data) && properties.getTile().isCacheEnabled()) {
            cacheService.put(key, data);
        }
        return data;
    }

    /**
     * doDownload。
     *
     * @param url URL，不允许为 null
     * @param source 来源，不允许为 null
     * @param proxy 方法入参 proxy
     * @return 结果值
     */
    private byte[] doDownload(String url, TileSource source, String proxy) {
        try {
            HttpClient.Builder builder = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(properties.getTile().getTimeoutSeconds()))
                    /**
                     * 选择。
                     * @param uri uri
                     * @return 选择的结果
                     */
                    .followRedirects(HttpClient.Redirect.NORMAL);
            if (StringUtils.isNotEmpty(proxy)) {
                URI proxyUri = new URI(proxy);
                builder.proxy(new ProxySelector() {
                    @Override
                    public List<Proxy> select(URI uri) {
                        return List.of(new Proxy(Proxy.Type.HTTP,
                                new InetSocketAddress(proxyUri.getHost(), proxyUri.getPort())));
                    }

                    @Override
                    public void connectFailed(URI uri, java.net.SocketAddress sa, IOException ie) {
                    }
                });
            }
            HttpClient client = builder.build();
            HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Safari/537.36")
                    .header("Accept", "image/*")
                    .timeout(Duration.ofSeconds(properties.getTile().getTimeoutSeconds()))
                    .GET();
            // 天地图 tk 为浏览器端类型：无浏览器 UA/Referer 时服务端回 403（301012），后端代理必须带上
            if (url.contains("tianditu.gov.cn")) {
                requestBuilder.header("Referer", "https://www.tianditu.gov.cn/");
            }
            HttpRequest request = requestBuilder.build();
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 200 && response.body() != null) {
                return response.body();
            }
            log.warn("[{}] HTTP {} (url 已脱敏)", source.id(), response.statusCode());
            return null;
        } catch (Exception e) {
            // 异常信息为空时记类名（连接重置等），URL 不入日志（tk 脱敏）
            String detail = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            log.warn("[{}] 下载失败: {}", source.id(), detail);
            return null;
        }
    }

    /**
     * 构建TileURL。
     *
     * @param source 来源，不允许为 null
     * @param x 方法入参 x
     * @param y 方法入参 y
     * @param z 方法入参 z
     * @return 结果字符串
     */
    private String buildTileUrl(TileSource source, int x, int y, int z) {
        String url = source.url();
        if (source.subdomains() != null && !source.subdomains().isEmpty()) {
            int idx = (x + y + z) % source.subdomains().size();
            url = url.replace("{s}", source.subdomains().get(idx));
        }
        url = url.replace("{x}", String.valueOf(x));
        url = url.replace("{y}", String.valueOf(y));
        url = url.replace("{z}", String.valueOf(z));
        return url;
    }}