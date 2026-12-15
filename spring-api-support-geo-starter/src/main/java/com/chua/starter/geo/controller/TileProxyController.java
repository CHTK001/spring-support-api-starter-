package com.chua.starter.geo.controller;

import com.chua.starter.geo.config.GeoProperties;
import com.chua.starter.geo.config.GeoTileSources;
import com.chua.starter.geo.model.TileSource;
import com.chua.starter.geo.service.TileDownloaderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 瓦片代理控制器：前端底图按张取图时经本端点回源，避免把天地图 tk 暴露到前端。
 *
 * <p>路径 {@code GET /v1/geo/tile-proxy/{source}/{z}/{x}/{y}}，source 为图源 id
 * （如 tianditu_vec/tianditu_cva/tianditu_img/tianditu_cia 及各免 Key 图源）。
 * tk 只从服务端配置 {@code geo.tianditu-token} 注入；请求参数里的 tiandituToken
 * 仅保留给本地测试覆盖，生产由配置决定（见 {@link GeoTileSources}）。</p>
 */
@RestController
@RequestMapping("/v1/geo/tile-proxy")
@Tag(name = "瓦片代理", description = "前端底图按张取图代理（密钥只在服务端）")
@RequiredArgsConstructor
@Slf4j
public class TileProxyController {

    private final GeoTileSources tileSources;
    private final TileDownloaderService downloaderService;
    private final GeoProperties properties;

    /** 允许代理的图源白名单：天地图四层 + 已有免 Key 图源 key 集合外的自定义源由配置决定时再加。 */
    private static final java.util.Set<String> ALLOWED = java.util.Set.of(
            "tianditu_vec", "tianditu_cva", "tianditu_img", "tianditu_cia",
            "google_satellite", "google_map", "google_hybrid",
            "osm", "arcgis_satellite", "arcgis_world", "carto_light", "carto_dark",
            "gaode_satellite", "gaode_map", "esri_world", "open_topo");

    private static final Map<String, MediaType> CONTENT_TYPES = Map.of(
            "png", MediaType.IMAGE_PNG,
            "jpg", MediaType.IMAGE_JPEG,
            "jpeg", MediaType.IMAGE_JPEG);

    /**
     * 代理单张瓦片图片。
     *
     * @param source 图源 id
     * @param z      缩放级别
     * @param x      瓦片列
     * @param y      瓦片行
     * @return 瓦片图片字节；图源未知或未配置 tk 时 404，上游失败时 502（均带中文说明）
     */
    @GetMapping("/{source}/{z}/{x}/{y}")
    @Operation(summary = "代理单张瓦片")
    public ResponseEntity<byte[]> proxyTile(@PathVariable String source,
                                            @PathVariable int z,
                                            @PathVariable int x,
                                            @PathVariable int y,
                                            @RequestParam(required = false) String tiandituToken) {
        if (z < 0 || z > 22 || x < 0 || y < 0) {
            return ResponseEntity.badRequest()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(("瓦片坐标越界: z=" + z + " x=" + x + " y=" + y).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        if (!ALLOWED.contains(source)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(("未知图源: " + source).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        String token = resolveToken(tiandituToken);
        TileSource tileSource = tileSources.getByName(source, token);
        if (tileSource == null) {
            String msg = source.startsWith("tianditu")
                    ? "天地图未配置 tk：请在服务端配置 geo.tianditu-token（不要写进前端）"
                    : "未知图源: " + source;
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(msg.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        if (z > tileSource.maxZoom()) {
            return ResponseEntity.badRequest()
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(("缩放级别超过图源上限: z=" + z + " max=" + tileSource.maxZoom()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        String proxy = properties.getProxy() != null && properties.getProxy().isEnabled()
                ? properties.getProxy().getUrl() : null;
        byte[] data = downloaderService.downloadTile(tileSource, x, y, z, proxy);
        if (data == null || data.length == 0) {
            log.warn("[TileProxy] 上游取图失败: source={} z={} x={} y={}", source, z, x, y);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body("瓦片上游暂时不可用，请稍后重试".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
                .contentType(detectContentType(data))
                .body(data);
    }

    /** 服务端配置优先；请求参数仅供本地测试覆盖（生产不应由前端传入）。 */
    private String resolveToken(String requestToken) {
        String configured = properties.getTiandituToken();
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        return requestToken != null ? requestToken : "";
    }

    /** 按魔数猜图片类型（PNG/JPEG/WebP），猜不到按 PNG。 */
    private MediaType detectContentType(byte[] data) {
        if (data.length >= 8
                && (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') {
            return MediaType.IMAGE_PNG;
        }
        if (data.length >= 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8) {
            return MediaType.IMAGE_JPEG;
        }
        if (data.length >= 12 && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return new MediaType("image", "webp");
        }
        return MediaType.IMAGE_PNG;
    }
}
