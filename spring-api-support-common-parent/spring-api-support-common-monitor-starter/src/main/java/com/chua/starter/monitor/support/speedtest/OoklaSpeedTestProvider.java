package com.chua.starter.monitor.support.speedtest;

import com.chua.common.support.nativeapi.SpeedTestDirection;
import com.chua.common.support.nativeapi.SpeedTestMode;
import com.chua.common.support.nativeapi.SpeedTestProvider;
import com.chua.common.support.nativeapi.SpeedTestReport;
import com.chua.common.support.nativeapi.SpeedTestRequest;
import com.chua.common.support.nativeapi.SpeedTestResult;
import com.chua.common.support.nativeapi.SpeedTestStatus;
import com.chua.common.support.nativeapi.SpeedTestSummary;
import com.chua.common.support.nativeapi.SpeedTestTarget;
import com.chua.common.support.spi.annotations.Spi;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * 互联网测速实现，自动识别两种协议。
 *
 * <p>与 iperf3 的 {@code NativeIperfSpi} 并列：内网目标用 iperf3，互联网目标用本实现，
 * 由业务层按目标类型路由。</p>
 *
 * <p>支持的协议（同一实现内自动探测，调用方无需区分）：</p>
 * <ol>
 *   <li><b>标准 Ookla</b>（电信公共节点，如 {@code 115.169.22.22:8080}）：
 *       {@code GET /speedtest/latency.txt}、{@code GET /speedtest/random4000x4000.jpg}、
 *       {@code POST /speedtest/upload.php}。</li>
 *   <li><b>speedtest.cn 私有协议</b>（联通/移动节点，如 {@code node-111-20-163-124.speedtest.cn:51090}）：
 *       {@code GET /hello}、{@code GET /download?r=<随机>&size=<字节>}、
 *       {@code POST /upload?r=<随机>}。</li>
 * </ol>
 *
 * <p>探测顺序：先试 Ookla 的 {@code /speedtest/latency.txt}，非 200 再试 speedtest.cn 的
 * {@code /hello}。两种都不通才判失败——不猜测、不伪造。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Spi(value = "ookla", order = -10)
public final class OoklaSpeedTestProvider implements SpeedTestProvider {

    /**
     * 协议类型
     */
    private enum Protocol {
        /**
         * 标准 Ookla（电信公共节点）
         */
        OOKLA,
        /**
         * speedtest.cn 私有协议（联通/移动节点）
         */
        SPEEDTEST_CN
    }

    private static final String OOKLA_LATENCY = "/speedtest/latency.txt";
    private static final String OOKLA_UPLOAD = "/speedtest/upload.php";
    private static final String[] OOKLA_DOWNLOAD = {
            "/speedtest/random1000x1000.jpg",
            "/speedtest/random2000x2000.jpg"
    };
    private static final String CN_HELLO = "/hello";
    private static final String CN_DOWNLOAD = "/download";
    private static final String CN_UPLOAD = "/upload";
    /**
     * speedtest.cn 单次下载量（8 MB）：节点忽略 size 时会返回自身固定大小，
     * 给 size 时按此值流式返回。块太小（如 256KB）单次请求的握手/建连开销占比过高，
     * 会严重低估真实带宽（实测同一节点 256KB 只测出 5~15 Mbps，8MB 能测到 ~36 Mbps）。
     * 读取仍按 {@code budgetMillis} 截止，慢节点读到预算用完即结算，块大不会卡死。
     */
    private static final int CN_BLOCK_BYTES = 8 * 1024 * 1024;

    /**
     * 单次协议探测超时（秒）：4 个候选最坏 4×4=16s，仍小于 measure 的预算
     */
    private static final int PROBE_TIMEOUT_SECONDS = 4;
    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int UPLOAD_BLOCK_BYTES = 2 * 1024 * 1024;
    /**
     * 流式读取缓冲区大小
     */
    private static final int READ_CHUNK = 64 * 1024;
    /**
     * 单次下载请求的最小时间预算（毫秒）：测量临近结束时剩余预算可能只有几十毫秒，
     * 给它一个下限避免请求刚发出就判超时；同时不要太大，否则一次请求就吃掉整个测量时长。
     */
    private static final long CN_REQUEST_MIN_MS = 1500;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(CONNECT_TIMEOUT_MS))
            .version(HttpClient.Version.HTTP_1_1)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /**
     * 下载读取用线程池：低速/半死节点会让 {@code InputStream.read} 永久阻塞，
     * 必须能在外层硬超时后取消任务。守护线程避免拖住 JVM 退出。
     */
    private final ExecutorService fetchPool = new java.util.concurrent.ThreadPoolExecutor(
            0, Integer.MAX_VALUE, 60L, java.util.concurrent.TimeUnit.SECONDS,
            new java.util.concurrent.SynchronousQueue<>(), r -> {
        Thread t = new Thread(r, "ookla-fetch");
        t.setDaemon(true);
        return t;
    });

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public String version() {
        return "ookla-http/1.1 (ookla+speedtest.cn)";
    }

    @Override
    public SpeedTestReport measure(SpeedTestRequest request) {
        if (request == null || request.targets().isEmpty()) {
            return new SpeedTestReport(List.of(), SpeedTestSummary.empty());
        }
        List<SpeedTestTarget> targets = request.targets();
        int parallelism = Math.min(Math.max(request.parallelism(), 1), targets.size());
        List<SpeedTestResult> results = new ArrayList<>(targets.size());
        ExecutorService pool = new java.util.concurrent.ThreadPoolExecutor(
                parallelism, parallelism, 0L, java.util.concurrent.TimeUnit.MILLISECONDS,
                new java.util.concurrent.LinkedBlockingQueue<>(), r -> {
            Thread t = new Thread(r, "ookla-speedtest");
            t.setDaemon(true);
            return t;
        });
        try {
            List<Future<SpeedTestResult>> futures = new ArrayList<>(targets.size());
            for (SpeedTestTarget target : targets) {
                futures.add(pool.submit(() -> measureOne(target, request)));
            }
            for (int i = 0; i < futures.size(); i++) {
                SpeedTestTarget target = targets.get(i);
                try {
                    results.add(futures.get(i).get(request.duration().toMillis() + 90000, TimeUnit.MILLISECONDS));
                } catch (Exception e) {
                    results.add(SpeedTestResult.failed(target.ip(), target.port(), target.label(),
                            target.category(), "测速失败: " + rootMessage(e)));
                }
            }
        } finally {
            pool.shutdownNow();
        }
        if (request.mode() == SpeedTestMode.TOTAL) {
            return new SpeedTestReport(List.of(), SpeedTestSummary.of(results));
        }
        return new SpeedTestReport(results, SpeedTestSummary.empty());
    }

    /**
     * 探测结果：协议 + 实际可用的根地址（http/https 由探测决定）+ 首次探测耗时
     *
     * @param protocol  协议
     * @param base      根地址，含 scheme
     * @param latencyMs 首次探测往返毫秒
     */
    private record Endpoint(Protocol protocol, String base, double latencyMs) {
    }

    /**
     * 单目标测速：先探测协议与 scheme，再按协议取延迟与吞吐。
     *
     * @param target  目标
     * @param request 请求
     * @return 结果
     */
    private SpeedTestResult measureOne(SpeedTestTarget target, SpeedTestRequest request) {
        Endpoint endpoint = detectEndpoint(target.ip(), target.port());
        if (endpoint == null) {
            return SpeedTestResult.failed(target.ip(), target.port(), target.label(), target.category(),
                    "目标不可达或协议不识别（既非 Ookla 也非 speedtest.cn，或 http/https 均不通）");
        }
        String base = endpoint.base();
        Protocol protocol = endpoint.protocol();
        double latency = endpoint.latencyMs();
        long bitsPerSecond;
        try {
            bitsPerSecond = request.direction() == SpeedTestDirection.UP
                    ? uploadBitsPerSecond(base, protocol, request.duration())
                    : downloadBitsPerSecond(base, protocol, request.duration());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return SpeedTestResult.failed(target.ip(), target.port(), target.label(), target.category(), "测速被中断");
        } catch (Exception e) {
            return SpeedTestResult.failed(target.ip(), target.port(), target.label(), target.category(),
                    "测速失败: " + rootMessage(e));
        }
        if (bitsPerSecond <= 0) {
            return SpeedTestResult.failed(target.ip(), target.port(), target.label(), target.category(),
                    "未测得有效吞吐");
        }
        return new SpeedTestResult(target.ip(), target.port(), target.label(), target.category(),
                bitsPerSecond, latency, 0.0, SpeedTestStatus.SUCCESS, null);
    }

    /**
     * 探测目标支持哪种协议、哪种 scheme。
     *
     * <p>顺序按「最可能命中」排：联通/移动是 {@code https:51090 + /hello}，
     * 电信是 {@code http:8080 + /speedtest/latency.txt}。每个探测都是独立连接
     * （{@code Connection: close}），避免前一个 404 留下的半死连接被复用后卡到超时。</p>
     *
     * @param host 主机
     * @param port 端口
     * @return 可用端点；全部不通返回 {@code null}
     */
    private Endpoint detectEndpoint(String host, int port) {
        String https = "https://" + host + ":" + port;
        String http = "http://" + host + ":" + port;
        Endpoint[] candidates = {
                new Endpoint(Protocol.SPEEDTEST_CN, https, 0),
                new Endpoint(Protocol.OOKLA, http, 0),
                new Endpoint(Protocol.OOKLA, https, 0),
                new Endpoint(Protocol.SPEEDTEST_CN, http, 0)
        };
        for (Endpoint candidate : candidates) {
            String path = candidate.protocol() == Protocol.OOKLA ? OOKLA_LATENCY : CN_HELLO;
            long costMs = probeCostMs(candidate.base() + path);
            if (costMs >= 0) {
                return new Endpoint(candidate.protocol(), candidate.base(), costMs);
            }
        }
        return null;
    }

    /**
     * 单次 GET 是否返回 2xx，并返回耗时。
     *
     * <p>用独立 HttpClient（HTTP/1.1）：JDK 客户端会复用连接，而测速节点在返回
     * 404 后常留下半死连接，复用会一直卡到超时。每次探测都新建客户端虽慢，
     * 但能保证探测结果可信。</p>
     *
     * @param url 地址
     * @return 2xx 时返回耗时毫秒；失败返回 -1
     */
    private long probeCostMs(String url) {
        HttpClient probeClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(CONNECT_TIMEOUT_MS))
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(PROBE_TIMEOUT_SECONDS))
                    .GET()
                    .build();
            long t0 = System.currentTimeMillis();
            boolean ok = probeClient.send(req, HttpResponse.BodyHandlers.discarding()).statusCode() / 100 == 2;
            return ok ? System.currentTimeMillis() - t0 : -1L;
        } catch (Exception e) {
            return -1L;
        } finally {
            probeClient.shutdownNow();
        }
    }

    /**
     * 在时长内循环下载，按累计字节 / 实际耗时算吞吐。
     *
     * @param base     目标根地址
     * @param protocol 协议
     * @param duration 时长
     * @return bit/s；无数据返回 0
     */
    private long downloadBitsPerSecond(String base, Protocol protocol, Duration duration) throws Exception {
        long deadline = System.nanoTime() + duration.toNanos();
        long totalBytes = 0L;
        long start = System.nanoTime();
        int index = 0;
        while (System.nanoTime() < deadline) {
            long remainingMs = Math.max(1L, (deadline - System.nanoTime()) / 1_000_000L);
            // 单次请求预算 = 剩余测量时长（不再强制 8s，否则一次请求就把整个时长吃满）
            long budgetMs = Math.max(remainingMs, CN_REQUEST_MIN_MS);
            String url = protocol == Protocol.OOKLA
                    ? base + OOKLA_DOWNLOAD[index++ % OOKLA_DOWNLOAD.length]
                    : base + CN_DOWNLOAD + "?r=" + Math.random() + "&size=" + CN_BLOCK_BYTES;
            long n;
            try {
                n = fetchBytes(url, budgetMs);
            } catch (Exception e) {
                // 单次失败：已拿到数据就按已有量结算，否则向上抛
                if (totalBytes > 0) {
                    break;
                }
                throw e;
            }
            if (n <= 0) {
                break;
            }
            totalBytes += n;
        }
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        if (seconds <= 0 || totalBytes <= 0) {
            return 0L;
        }
        return (long) (totalBytes * 8.0 / seconds);
    }

    /**
     * 在时长内循环上传，按累计字节 / 实际耗时算吞吐。
     *
     * @param base     目标根地址
     * @param protocol 协议
     * @param duration 时长
     * @return bit/s；无数据返回 0
     */
    private long uploadBitsPerSecond(String base, Protocol protocol, Duration duration) throws Exception {
        byte[] payload = new byte[UPLOAD_BLOCK_BYTES];
        new Random().nextBytes(payload);
        long deadline = System.nanoTime() + duration.toNanos();
        long totalBytes = 0L;
        long start = System.nanoTime();
        while (System.nanoTime() < deadline) {
            String url = protocol == Protocol.OOKLA
                    ? base + OOKLA_UPLOAD
                    : base + CN_UPLOAD + "?r=" + Math.random();
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofMillis(Math.max(duration.toMillis() + 5000, 15000)))
                    .header("Content-Type", "application/octet-stream")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(payload))
                    .build();
            HttpResponse<Void> resp = http.send(req, HttpResponse.BodyHandlers.discarding());
            if (resp.statusCode() / 100 != 2) {
                break;
            }
            totalBytes += payload.length;
        }
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        if (seconds <= 0 || totalBytes <= 0) {
            return 0L;
        }
        return (long) (totalBytes * 8.0 / seconds);
    }

    /**
     * 读取一次下载并计数。
     *
     * <p>必须流式读取、按到手字节计数，不能等完整 body：联通/移动的 speedtest.cn 节点
     * 常把响应拉得很长（忽略 {@code size}、固定回 2MB+），且低速节点会在中途直接掐断
     * TLS 流（{@code BUFFER_UNDERFLOW}）。{@code ofByteArray} 会一直等一个永远不会干净
     * 结束的 body，最终报超时；curl 能测是因为它读到超时就结算。这里改成同样的口径：
     * 读到自己的截止时间就停，中途被掐断（{@link IOException}）也把已拿到的字节算数。</p>
     *
     * <p>请求超时用 {@code sendAsync + get(timeout)} 保证「连不上/迟迟不给响应头」能中断，
     * 拿到 {@link InputStream} 后由本方法按 {@code budgetMillis} 自行控制读循环。</p>
     *
     * @param url          地址
     * @param budgetMillis 本次读取的时间预算（毫秒）
     * @return 实际读到的字节数；非 2xx 返回 -1
     */
    private long fetchBytes(String url, long budgetMillis) throws Exception {
        long hardTimeoutMs = budgetMillis + 3000L;
        java.util.concurrent.atomic.AtomicLong total = new java.util.concurrent.atomic.AtomicLong();
        long requestTimeoutMs = Math.max(budgetMillis, 1000);
        java.util.concurrent.Future<?> task = fetchPool.submit(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofMillis(requestTimeoutMs))
                        .GET()
                        .build();
                java.util.concurrent.CompletableFuture<HttpResponse<java.io.InputStream>> future =
                        http.sendAsync(req, HttpResponse.BodyHandlers.ofInputStream());
                HttpResponse<java.io.InputStream> resp;
                try {
                    resp = future.get(requestTimeoutMs, TimeUnit.MILLISECONDS);
                } catch (Exception e) {
                    future.cancel(true);
                    return;
                }
                if (resp.statusCode() / 100 != 2) {
                    closeQuietly(resp.body());
                    return;
                }
                long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(budgetMillis);
                byte[] buffer = new byte[READ_CHUNK];
                java.io.InputStream in = resp.body();
                try {
                    int read;
                    while (System.nanoTime() < deadline && (read = in.read(buffer)) > 0) {
                        total.addAndGet(read);
                    }
                } catch (java.io.IOException ignored) {
                    // 节点中途掐断 TLS 流：已读到的字节照算
                } finally {
                    closeQuietly(in);
                }
            } catch (Exception ignored) {
                // 建连/URI 等失败：交由外层按已累计字节数判定
            }
        });
        try {
            task.get(hardTimeoutMs, TimeUnit.MILLISECONDS);
        } catch (java.util.concurrent.TimeoutException e) {
            // 服务器发完响应头就挂住、in.read 永久阻塞：硬超时取消，返回已累计字节
            task.cancel(true);
        } catch (InterruptedException e) {
            task.cancel(true);
            Thread.currentThread().interrupt();
            throw e;
        } catch (java.util.concurrent.ExecutionException e) {
            Throwable cause = e.getCause();
            if (total.get() == 0) {
                throw cause instanceof Exception ? (Exception) cause : e;
            }
        }
        return total.get();
    }

    /**
     * 安静关闭输入流。
     *
     * @param in 流
     */
    private static void closeQuietly(java.io.InputStream in) {
        if (in == null) {
            return;
        }
        try {
            in.close();
        } catch (java.io.IOException ignored) {
            // 关闭失败无需处理
        }
    }

    /**
     * 取异常链最内层可读消息。
     *
     * @param e 异常
     * @return 消息文本
     */
    private static String rootMessage(Throwable e) {
        Throwable cause = e;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String msg = cause.getMessage();
        return msg == null || msg.isBlank() ? cause.getClass().getSimpleName() : msg;
    }
}
