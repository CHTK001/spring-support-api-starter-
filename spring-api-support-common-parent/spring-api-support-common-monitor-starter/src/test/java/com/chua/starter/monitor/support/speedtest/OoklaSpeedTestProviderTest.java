package com.chua.starter.monitor.support.speedtest;

import com.chua.common.support.nativeapi.SpeedTestDirection;
import com.chua.common.support.nativeapi.SpeedTestMode;
import com.chua.common.support.nativeapi.SpeedTestReport;
import com.chua.common.support.nativeapi.SpeedTestRequest;
import com.chua.common.support.nativeapi.SpeedTestResult;
import com.chua.common.support.nativeapi.SpeedTestStatus;
import com.chua.common.support.nativeapi.SpeedTestTarget;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link OoklaSpeedTestProvider} 门户测试。
 *
 * <p>全部经 {@code SpeedTestProvider.measure(...)} 公共入口断言业务结论，
 * 桩只模拟外部 Ookla 服务端（本地 HttpServer），不 mock 被测实现。</p>
 *
 * @author CH
 */
class OoklaSpeedTestProviderTest {

    private static final int FILE_BYTES = 512 * 1024;

    private static HttpServer okServer;
    private static int okPort;
    private static HttpServer forbiddenServer;
    private static int forbiddenPort;

    @BeforeAll
    static void startServers() throws Exception {
        okServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        okServer.createContext("/speedtest/latency.txt", exchange -> {
            byte[] body = "test=test\n".getBytes();
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        for (String path : List.of("/speedtest/random1000x1000.jpg",
                "/speedtest/random2000x2000.jpg", "/speedtest/random4000x4000.jpg")) {
            okServer.createContext(path, exchange -> {
                exchange.sendResponseHeaders(200, FILE_BYTES);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(new byte[FILE_BYTES]);
                }
            });
        }
        okServer.createContext("/speedtest/upload.php", exchange -> {
            byte[] drain = new byte[8192];
            try (InputStream in = exchange.getRequestBody()) {
                while (in.read(drain) > 0) {
                    // 读空请求体，模拟真实上传接收
                }
            }
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        okServer.setExecutor(new java.util.concurrent.ThreadPoolExecutor(
                8, 8, 0L, java.util.concurrent.TimeUnit.MILLISECONDS,
                new java.util.concurrent.LinkedBlockingQueue<>()));
        okServer.start();
        okPort = okServer.getAddress().getPort();

        forbiddenServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        forbiddenServer.createContext("/speedtest/latency.txt", exchange -> {
            exchange.sendResponseHeaders(403, -1);
            exchange.close();
        });
        forbiddenServer.createContext("/speedtest/random4000x4000.jpg", exchange -> {
            exchange.sendResponseHeaders(403, -1);
            exchange.close();
        });
        forbiddenServer.start();
        forbiddenPort = forbiddenServer.getAddress().getPort();
    }

    @AfterAll
    static void stopServers() {
        if (okServer != null) {
            okServer.stop(0);
        }
        if (forbiddenServer != null) {
            forbiddenServer.stop(0);
        }
    }

    @Test
    @DisplayName("下载测速：标准 Ookla 端点可测出正吞吐并带回延迟")
    void downloadMeasuresThroughput() {
        OoklaSpeedTestProvider provider = new OoklaSpeedTestProvider();
        SpeedTestTarget target = new SpeedTestTarget("127.0.0.1", okPort, "stub-ok", "ISP",
                SpeedTestTarget.TargetType.INTERNET);
        SpeedTestReport report = provider.measure(new SpeedTestRequest(
                List.of(target), Duration.ofSeconds(2), SpeedTestDirection.DOWN,
                SpeedTestMode.PER_IP, 1));

        assertEquals(1, report.results().size());
        SpeedTestResult result = report.results().get(0);
        assertEquals(SpeedTestStatus.SUCCESS, result.status());
        assertTrue(result.bitsPerSecond() > 0, "下载应测出正吞吐，实际 " + result.bitsPerSecond());
        assertTrue(result.jitterMillis() >= 0, "延迟应为有效的非负值");
        assertNull(result.error());
    }

    @Test
    @DisplayName("上传测速：POST upload.php 可测出正吞吐")
    void uploadMeasuresThroughput() {
        OoklaSpeedTestProvider provider = new OoklaSpeedTestProvider();
        SpeedTestTarget target = new SpeedTestTarget("127.0.0.1", okPort, "stub-ok", "ISP",
                SpeedTestTarget.TargetType.INTERNET);
        SpeedTestReport report = provider.measure(new SpeedTestRequest(
                List.of(target), Duration.ofSeconds(2), SpeedTestDirection.UP,
                SpeedTestMode.PER_IP, 1));

        SpeedTestResult result = report.results().get(0);
        assertEquals(SpeedTestStatus.SUCCESS, result.status());
        assertTrue(result.bitsPerSecond() > 0, "上传应测出正吞吐，实际 " + result.bitsPerSecond());
    }

    @Test
    @DisplayName("节点返回 403：判失败且不伪造吞吐")
    void forbiddenNodeFailsWithoutFakeThroughput() {
        OoklaSpeedTestProvider provider = new OoklaSpeedTestProvider();
        SpeedTestTarget target = new SpeedTestTarget("127.0.0.1", forbiddenPort, "stub-403", "ISP",
                SpeedTestTarget.TargetType.INTERNET);
        SpeedTestReport report = provider.measure(new SpeedTestRequest(
                List.of(target), Duration.ofSeconds(2), SpeedTestDirection.DOWN,
                SpeedTestMode.PER_IP, 1));

        SpeedTestResult result = report.results().get(0);
        assertEquals(SpeedTestStatus.FAILED, result.status());
        assertEquals(0L, result.bitsPerSecond(), "失败时不得返回伪造吞吐");
        assertNotNull(result.error());
    }

    @Test
    @DisplayName("总计模式：汇总合计吞吐与成功计数")
    void totalModeAggregates() {
        OoklaSpeedTestProvider provider = new OoklaSpeedTestProvider();
        SpeedTestTarget ok = new SpeedTestTarget("127.0.0.1", okPort, "stub-ok", "ISP",
                SpeedTestTarget.TargetType.INTERNET);
        SpeedTestTarget bad = new SpeedTestTarget("127.0.0.1", forbiddenPort, "stub-403", "ISP",
                SpeedTestTarget.TargetType.INTERNET);
        SpeedTestReport report = provider.measure(new SpeedTestRequest(
                List.of(ok, bad), Duration.ofSeconds(2), SpeedTestDirection.DOWN,
                SpeedTestMode.TOTAL, 2));

        assertTrue(report.results().isEmpty(), "总计模式不返回逐目标明细");
        assertNotNull(report.summary());
        assertEquals(2, report.summary().total());
        assertEquals(1, report.summary().success());
        assertEquals(1, report.summary().failed());
        assertTrue(report.summary().aggregateBitsPerSecond() > 0);
    }

    @Test
    @DisplayName("不可达目标：判失败，不抛异常")
    void unreachableTargetFails() {
        OoklaSpeedTestProvider provider = new OoklaSpeedTestProvider();
        SpeedTestTarget target = new SpeedTestTarget("127.0.0.1", 1, "stub-dead", "ISP",
                SpeedTestTarget.TargetType.INTERNET);
        SpeedTestReport report = provider.measure(new SpeedTestRequest(
                List.of(target), Duration.ofSeconds(1), SpeedTestDirection.DOWN,
                SpeedTestMode.PER_IP, 1));

        assertEquals(SpeedTestStatus.FAILED, report.results().get(0).status());
        assertEquals(0L, report.results().get(0).bitsPerSecond());
    }

    @Test
    @DisplayName("空请求被契约拒绝")
    void emptyTargetsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new SpeedTestRequest(
                List.of(), Duration.ofSeconds(1), SpeedTestDirection.DOWN,
                SpeedTestMode.PER_IP, 1));
    }

    @Test
    @DisplayName("能力与版本文本稳定")
    void capabilityContract() {
        OoklaSpeedTestProvider provider = new OoklaSpeedTestProvider();
        assertTrue(provider.available());
        assertTrue(provider.version().startsWith("ookla-http/"));
    }
}
