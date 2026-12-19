package com.chua.starter.server.support.terminal.agent;

import com.chua.common.support.network.com.ComProxyFrames;
import com.chua.starter.server.support.terminal.SerialConnectionFactory;
import com.fazecast.jSerialComm.SerialPort;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * PC 侧串口代理（ComAgent）：板子插在用户 PC 时主动出站连到 194 上的 ComProxyServer，
 * 把本机 jSerialComm 串口字节与控制面双向转发给浏览器 ComClient。
 *
 * <p>拓扑 B（默认）：{@code ComClient --WS--> ComProxyServer(194) <--WS-- ComAgent(PC) --jSerialComm--> COMx}。
 * Agent 只做转发与本机信号/断线处理，不持有审批裁决（审批事件由代理登记转发 Client 裁决）。</p>
 *
 * <p>帧契约与代理一致：二进制 = 串口原始字节；文本 JSON {@code c} 为命令名
 * （{@code signals/break/reopen/release/resize/ping/approval/approved}）。</p>
 *
 * <p>独立入口 {@link #main(String[])}：{@code java ... ComAgentMain --device COM9 --proxy ws://194:19091/agent --token xxx}；
 * 嵌入式宿主直接构造后 {@link #start()}。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Slf4j
public class ComAgent extends ComProxyFrames.TextPump {

    /**
     * 设备（switchPort 可切换）。
     */
    private volatile String device;

    /**
     * 代理 WS 地址（到 /agent 路由）
     */
    private final String proxyUrl;

    /**
     * 认证令牌
     */
    private final String token;

    /**
     * 波特率（&lt;=0 用工厂默认）
     */
    private volatile int baudRate;

    /**
     * 数据位
     */
    private volatile int dataBits;

    /**
     * 停止位
     */
    private volatile int stopBits;

    /**
     * 校验位
     */
    private volatile int parity;

    /**
     * 流控位掩码
     */
    private volatile int flowControl;

    /**
     * 是否运行中
     */
    private final AtomicBoolean running = new AtomicBoolean(false);

    /**
     * 已打开串口（重开后替换）
     */
    private volatile SerialPort port;

    /**
     * 当前出站 Sink
     */
    private volatile ComProxyFrames.Sink sink;

    /**
     * 底层 JDK WebSocket
     */
    private volatile WebSocket socket;

    /**
     * 串口读线程
     */
    private volatile Thread serialReader;

    /**
     * 心跳调度
     */
    private ScheduledExecutorService heartbeat;

    /**
     * 心跳未来
     */
    private ScheduledFuture<?> heartbeatFuture;

    /**
     * 重连未来
     */
    private ScheduledFuture<?> reconnectFuture;

    /**
     * 串口首开失败重试未来（release 后取消，不与 release 冲突）。
     */
    private ScheduledFuture<?> serialRetryFuture;

    /**
     * 串口重试次数（成功打开后清零）。
     */
    private final java.util.concurrent.atomic.AtomicInteger serialRetryCount =
            new java.util.concurrent.atomic.AtomicInteger(0);

    /**
     * 重连调度（与心跳共用同一池不同任务即可，这里独立避免交叉取消）。
     */
    private ScheduledExecutorService reconnectScheduler;

    /**
     * 连接工厂（参数来自工厂自带 SerialProperties，Agent 侧用默认参数打开）。
     */
    private final SerialConnectionFactory factory;

    /**
     * 构造 Agent（嵌入式宿主用）。
     *
     * @param device  串口设备（如 COM9 / /dev/ttyUSB0）
     * @param proxyUrl 代理 WS 地址（到 /agent 路由，不带 token）
     * @param token   Agent 认证令牌（与节点 config.token 一致）
     * @param baudRate 波特率
     * @param dataBits 数据位
     * @param stopBits 停止位
     * @param parity  校验位
     * @param flowControl 流控位掩码
     * @param factory 串口工厂（参数来源，可为 null 时按默认参数新建）
     */
    public ComAgent(String device, String proxyUrl, String token, int baudRate, int dataBits,
                    int stopBits, int parity, int flowControl, SerialConnectionFactory factory) {
        this.device = device;
        this.proxyUrl = proxyUrl;
        this.token = token == null ? "" : token;
        this.baudRate = baudRate;
        this.dataBits = dataBits;
        this.stopBits = stopBits;
        this.parity = parity;
        this.flowControl = flowControl;
        this.factory = factory;
    }

    /**
     * 构造 Agent（默认串口参数：115200/8/1/0/0）。
     *
     * @param device   串口设备
     * @param proxyUrl 代理 WS 地址
     * @param token    认证令牌
     */
    public ComAgent(String device, String proxyUrl, String token) {
        this(device, proxyUrl, token, 115200, 8, 1, 0, 0, null);
    }

    /**
     * 独立入口：{@code --device COM9 --proxy ws://194:19091/agent --token xxx [--baud 115200]...}
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        String device = null;
        String proxy = null;
        String token = null;
        int baud = 115200;
        int dataBits = 8;
        int stopBits = 1;
        int parity = 0;
        int flow = 0;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--device" -> device = next(args, ++i);
                case "--proxy" -> proxy = next(args, ++i);
                case "--token" -> token = next(args, ++i);
                case "--baud" -> baud = Integer.parseInt(next(args, ++i));
                case "--data-bits" -> dataBits = Integer.parseInt(next(args, ++i));
                case "--stop-bits" -> stopBits = Integer.parseInt(next(args, ++i));
                case "--parity" -> parity = Integer.parseInt(next(args, ++i));
                case "--flow" -> flow = Integer.parseInt(next(args, ++i));
                case "--help" -> {
                    System.out.println("ComAgent: --device COM9 --proxy ws://host:19091/agent --token xxx "
                            + "[--baud 115200 --data-bits 8 --stop-bits 1 --parity 0 --flow 0]");
                    return;
                }
                default -> System.err.println("unknown arg: " + args[i]);
            }
        }
        if (device == null || proxy == null || token == null) {
            System.err.println("必填: --device --proxy --token");
            System.exit(2);
        }
        ComAgent agent = new ComAgent(device, proxy, token, baud, dataBits, stopBits, parity, flow, null);
        agent.start();
        Runtime.getRuntime().addShutdownHook(new Thread(agent::stop, "com-agent-shutdown"));
        try {
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            agent.stop();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 取下一个参数。
     *
     * @param args 参数数组
     * @param idx  下标
     * @return 值
     */
    private static String next(String[] args, int idx) {
        return idx < args.length ? args[idx] : "";
    }

    /**
     * 启动 Agent（建连 + 开串口 + 起心跳/读线程）。
     */
    public void start() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        if (heartbeat == null) {
            heartbeat = new java.util.concurrent.ScheduledThreadPoolExecutor(1, r -> {
                Thread t = new Thread(r, "com-agent-heartbeat");
                t.setDaemon(true);
                return t;
            });
        }
        if (reconnectScheduler == null) {
            reconnectScheduler = new java.util.concurrent.ScheduledThreadPoolExecutor(1, r -> {
                Thread t = new Thread(r, "com-agent-reconnect");
                t.setDaemon(true);
                return t;
            });
        }
        connectOnce();
        // 心跳：每 10s 回 ping（代理 30s 超时）
        heartbeatFuture = heartbeat.scheduleAtFixedRate(() -> {
            ComProxyFrames.Sink s = sink;
            if (s != null && s.isOpen()) {
                try {
                    s.sendText("{\"c\":\"ping\"}");
                } catch (IOException e) {
                    log.debug("[com-agent] ping 发送失败: {}", e.getMessage());
                }
            }
        }, 10, 10, TimeUnit.SECONDS);
        log.info("[com-agent] started device={} proxy={}", device, proxyUrl);
    }

    /**
     * 停止 Agent。
     */
    public void stop() {
        if (!running.compareAndSet(true, false)) {
            return;
        }
        if (heartbeatFuture != null) {
            heartbeatFuture.cancel(false);
            heartbeatFuture = null;
        }
        if (heartbeat != null) {
            heartbeat.shutdownNow();
            heartbeat = null;
        }
        if (reconnectFuture != null) {
            reconnectFuture.cancel(false);
            reconnectFuture = null;
        }
        cancelSerialRetry();
        if (reconnectScheduler != null) {
            reconnectScheduler.shutdownNow();
            reconnectScheduler = null;
        }
        ComProxyFrames.Sink s = sink;
        if (s != null) {
            s.close(1000, "agent stopping");
        }
        closeSerial();
        log.info("[com-agent] stopped");
    }

    /**
     * 是否运行中。
     *
     * @return 运行中返回 true
     */
    public boolean isRunning() {
        return running.get();
    }

    /**
     * 建立一次出站连接并起分发循环（阻塞直到断开）。
     */
    private void connectOnce() {
        String url = proxyUrl.contains("?") ? proxyUrl + "&token=" + token : proxyUrl + "?token=" + token;
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        try {
            socket = client.newWebSocketBuilder()
                    .buildAsync(URI.create(url), this)
                    .join();
            sink = new ComProxyFrames.JdkSink(socket);
            log.info("[com-agent] 已连代理 {}", proxyUrl);
            openSerialAndReport();
            // 分发循环：文本控制 + 二进制字节
            Thread dispatcher = new Thread(() -> {
                while (running.get() && sink != null && sink.isOpen()) {
                    try {
                        // 二进制与文本共用队列时序：先轮询文本（带超时），再取二进制
                        String text = pollText(20);
                        if (text != null) {
                            if (isClosedFrame(text)) {
                                break;
                            }
                            handleControl(text);
                            continue;
                        }
                        byte[] bin = takeBinaryPoll(50);
                        if (bin != null) {
                            writeSerial(bin);
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
                onDisconnected();
            }, "com-agent-dispatch");
            dispatcher.setDaemon(true);
            dispatcher.start();
        } catch (Exception e) {
            log.warn("[com-agent] 连接代理失败: {}", e.getMessage());
            scheduleReconnect();
        }
    }

    /**
     * 是否关闭帧（TextPump 的 __closed 哨兵）。
     *
     * @param text 文本
     * @return 关闭返回 true
     */
    private boolean isClosedFrame(String text) {
        return text != null && text.contains("\"__closed\"");
    }

    /**
     * 轮询取二进制（带超时）。
     *
     * @param timeoutMs 超时毫秒
     * @return 二进制帧，超时返回 null
     */
    private byte[] takeBinaryPoll(long timeoutMs) {
        try {
            return pollBinary(timeoutMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    /**
     * 处理控制文本。
     *
     * @param text 控制 JSON
     */
    private void handleControl(String text) {
        String c = ComProxyFrames.readString(text, "c");
        if (c == null) {
            return;
        }
        switch (c) {
            case "signals" -> applySignals(text);
            case "break" -> {
                long ms = ComProxyFrames.readLong(text, "ms", 250);
                applyBreak(ms);
            }
            case "reopen" -> reopenSerial();
            case "release" -> releaseSerial();
            case "switchPort" -> switchPort(ComProxyFrames.readString(text, "device"));
            case "setParams" -> applyParams(text);
            case "listPorts" -> reportPorts();
            case "resize" -> log.debug("[com-agent] resize 忽略 {}x{}", 
                    ComProxyFrames.readLong(text, "cols", 0), ComProxyFrames.readLong(text, "rows", 0));
            case "approved" -> log.debug("[com-agent] 审批回执: {}", prune(text));
            default -> log.debug("[com-agent] 未知控制 c={}", c);
        }
    }

    /**
     * 应用信号线（DTR/RTS），缺省字段不动，并回读信号。
     *
     * @param text signals JSON
     */
    private void applySignals(String text) {
        SerialPort p = port;
        if (p == null || !p.isOpen()) {
            sendError("serial_not_open", "串口未打开");
            return;
        }
        String dtrRaw = ComProxyFrames.readRawPublic(text, "dtr");
        String rtsRaw = ComProxyFrames.readRawPublic(text, "rts");
        if (dtrRaw != null) {
            boolean on = "true".equals(dtrRaw) || "1".equals(dtrRaw);
            if (on) {
                p.setDTR();
            } else {
                p.clearDTR();
            }
        }
        if (rtsRaw != null) {
            boolean on = "true".equals(rtsRaw) || "1".equals(rtsRaw);
            if (on) {
                p.setRTS();
            } else {
                p.clearRTS();
            }
        }
        reportSignals();
    }

    /**
     * 执行 BREAK（保持指定毫秒后清除）。
     *
     * @param ms 毫秒
     */
    private void applyBreak(long ms) {
        SerialPort p = port;
        if (p == null || !p.isOpen()) {
            sendError("serial_not_open", "串口未打开");
            return;
        }
        long hold = ms <= 0 ? 250 : ms;
        p.setBreak();
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(hold);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            SerialPort cur = port;
            if (cur != null && cur.isOpen()) {
                cur.clearBreak();
            }
        }, "com-agent-break");
        t.setDaemon(true);
        t.start();
    }

    /**
     * 信号回读上报。
     */
    private void reportSignals() {
        SerialPort p = port;
        ComProxyFrames.Sink s = sink;
        if (p == null || s == null || !s.isOpen()) {
            return;
        }
        String payload = "{\"c\":\"signals\",\"dtr\":" + (p.getDTR() ? 1 : 0)
                + ",\"rts\":" + (p.getRTS() ? 1 : 0)
                + ",\"cts\":" + (p.getCTS() ? 1 : 0)
                + ",\"dsr\":" + (p.getDSR() ? 1 : 0)
                + ",\"ri\":" + (p.getRI() ? 1 : 0)
                + ",\"cd\":" + (p.getDCD() ? 1 : 0)
                + ",\"rtsManual\":true}";
        try {
            s.sendText(payload);
        } catch (IOException e) {
            log.debug("[com-agent] 信号上报失败: {}", e.getMessage());
        }
    }

    /**
     * 上报错误。
     *
     * @param code 错误码
     * @param msg  可读原因
     */
    private void sendError(String code, String msg) {
        ComProxyFrames.Sink s = sink;
        if (s == null || !s.isOpen()) {
            return;
        }
        try {
            s.sendText("{\"c\":\"error\",\"code\":\"" + ComProxyFrames.escape(code)
                    + "\",\"msg\":\"" + ComProxyFrames.escape(msg) + "\"}");
        } catch (IOException ignored) {
            // 上报失败由断开收口
        }
    }

    /**
     * 上报状态。
     *
     * @param state 状态
     * @param error 错误（可为 null）
     */
    private void sendState(String state, String error) {
        ComProxyFrames.Sink s = sink;
        if (s == null || !s.isOpen()) {
            return;
        }
        String payload = "{\"c\":\"state\",\"state\":\"" + ComProxyFrames.escape(state) + "\""
                + (error == null ? ",\"error\":null"
                        : ",\"error\":\"" + ComProxyFrames.escape(error) + "\"")
                + "}";
        try {
            s.sendText(payload);
        } catch (IOException ignored) {
            // 断开收口
        }
    }

    /**
     * 开串口并上报 state/signals。首开失败自动退避重试（3s 起步、30s 封顶）：
     * 设备被占用/驱动未就绪时不能只报 failed 就停等人工 reopen。
     * release 成功交还后不再重试（见 {@link #releaseSerial()} 清调度）。
     */
    private void openSerialAndReport() {
        try {
            openSerial();
            serialRetryCount.set(0);
            cancelSerialRetry();
            sendState("open", null);
            reportSignals();
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.toString();
            sendState("failed", msg);
            sendError("serial_open_failed", msg);
            log.warn("[com-agent] 串口打开失败 device={}: {}", device, msg);
            scheduleSerialRetry();
        }
    }

    /**
     * 调度串口重试（退避 3s→30s）：仅在 Agent 运行中且连接仍在时重试；
     * release 已交还端口时由 {@link #releaseSerial()} 取消本调度，不会误开。
     */
    private void scheduleSerialRetry() {
        if (!running.get() || reconnectScheduler == null) {
            return;
        }
        int attempt = serialRetryCount.incrementAndGet();
        long delay = Math.min(3L << Math.min(attempt - 1, 3), 30L);
        cancelSerialRetry();
        serialRetryFuture = reconnectScheduler.schedule(() -> {
            if (!running.get()) {
                return;
            }
            ComProxyFrames.Sink s = sink;
            if (s == null || !s.isOpen()) {
                // 代理连接已断：次重连的 connectOnce 会重新开串口，这里不叠加
                return;
            }
            SerialPort p = port;
            if (p != null && p.isOpen()) {
                return;
            }
            log.info("[com-agent] 重试打开串口 device={} attempt={} delay={}s", device, attempt, delay);
            openSerialAndReport();
        }, delay, TimeUnit.SECONDS);
    }

    /**
     * 取消待执行的串口重试（release/stop/成功打开时调用）。
     */
    private void cancelSerialRetry() {
        ScheduledFuture<?> f = serialRetryFuture;
        if (f != null) {
            f.cancel(false);
        }
        serialRetryFuture = null;
    }

    /**
     * 打开串口（参数走工厂或本地参数）。
     */
    private void openSerial() {
        closeSerial();
        SerialPort p;
        if (factory != null) {
            p = factory.openDevice(device);
        } else {
            p = SerialPort.getCommPort(SerialConnectionFactory.normalizePortName(device));
            boolean ok = p.setComPortParameters(baudRate, dataBits, stopBits, parity);
            if (!ok) {
                throw new IllegalStateException("设置串口参数失败: " + device);
            }
            boolean flowOk = p.setFlowControl(flowControl);
            if (!flowOk) {
                throw new IllegalStateException("设置流控失败: " + device);
            }
            p.setComPortTimeouts(SerialPort.TIMEOUT_NONBLOCKING, 1000, 0);
            p.openPort();
            if (!p.isOpen()) {
                throw new IllegalStateException("打开串口失败: " + device);
            }
        }
        port = p;
        startSerialReader();
    }

    /**
     * 起串口读线程（串口 -> 代理二进制）。
     */
    private void startSerialReader() {
        Thread reader = new Thread(() -> {
            byte[] buffer = new byte[4096];
            while (running.get()) {
                SerialPort p = port;
                if (p == null || !p.isOpen()) {
                    break;
                }
                int len;
                try {
                    len = p.readBytes(buffer, 0);
                } catch (RuntimeException e) {
                    log.warn("[com-agent] 串口读取异常: {}", e.getMessage());
                    break;
                }
                if (len <= 0) {
                    try {
                        Thread.sleep(1);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                    continue;
                }
                byte[] copy = java.util.Arrays.copyOf(buffer, len);
                ComProxyFrames.Sink s = sink;
                if (s != null && s.isOpen()) {
                    try {
                        s.sendBinary(copy);
                    } catch (IOException e) {
                        log.debug("[com-agent] 转发字节失败: {}", e.getMessage());
                        break;
                    }
                }
            }
        }, "com-agent-serial-reader");
        reader.setDaemon(true);
        serialReader = reader;
        reader.start();
    }

    /**
     * 写串口。
     *
     * @param data 字节
     */
    private void writeSerial(byte[] data) {
        SerialPort p = port;
        if (p == null || !p.isOpen()) {
            sendError("serial_not_open", "串口未打开");
            return;
        }
        try {
            synchronized (this) {
                p.writeBytes(data, data.length);
            }
        } catch (RuntimeException e) {
            sendError("serial_write_failed", "写入串口失败: " + e.getMessage());
        }
    }

    /**
     * 重开串口（保留连接与会话）。
     */
    private void reopenSerial() {
        try {
            openSerialAndReport();
        } catch (Exception e) {
            log.warn("[com-agent] 重开串口失败: {}", e.getMessage());
        }
    }

    /**
     * 交还端口给烧录器（关串口，保留连接）。
     */
    private void releaseSerial() {
        // 交还端口是人工动作：先取消首开重试调度，避免 3s 后又把端口抢回来
        cancelSerialRetry();
        serialRetryCount.set(0);
        closeSerial();
        sendState("closed", null);
        log.info("[com-agent] 串口已交还（release）device={}", device);
    }

    /**
     * 切换串口设备（保留代理连接，关旧开新）。
     *
     * @param target 新设备名（为空直接报错不切换）
     */
    private void switchPort(String target) {
        if (target == null || target.isBlank()) {
            sendError("serial_switch_failed", "切换目标设备不能为空");
            return;
        }
        String trimmed = target.trim();
        if (trimmed.equals(device)) {
            sendStateSerialOpen();
            return;
        }
        String previous = device;
        cancelSerialRetry();
        serialRetryCount.set(0);
        closeSerial();
        device = trimmed;
        try {
            openSerial();
            sendState("open", null);
            reportSignals();
            sendTextFrame("{\"c\":\"ports\",\"current\":\"" + ComProxyFrames.escape(trimmed) + "\"}");
            log.info("[com-agent] 已切换串口 {} -> {}", previous, trimmed);
        } catch (Exception e) {
            device = previous;
            String msg = e.getMessage() != null ? e.getMessage() : e.toString();
            sendState("failed", msg);
            sendError("serial_switch_failed", msg);
            log.warn("[com-agent] 切换串口失败 {} -> {}: {}", previous, trimmed, msg);
            // 回滚后尝试恢复旧口，失败则由首开退避重试兜底
            try {
                openSerial();
                sendState("open", null);
                reportSignals();
            } catch (Exception rollbackFailure) {
                scheduleSerialRetry();
            }
        }
    }

    /**
     * 应用串口参数（关口重开 + 回读 params/ports）。
     * 校验口径与页面一致：baud>0、dataBits 5..8、stopBits/ parity/flowControl 合法掩码；
     * 任一字段缺省保持现值。失败不改已生效参数并回错误帧。</p>
     *
     * @param text setParams JSON
     */
    private void applyParams(String text) {
        int nextBaud = (int) ComProxyFrames.readLong(text, "baud", baudRate);
        int nextData = (int) ComProxyFrames.readLong(text, "dataBits", dataBits);
        int nextStop = (int) ComProxyFrames.readLong(text, "stopBits", stopBits);
        int nextParity = (int) ComProxyFrames.readLong(text, "parity", parity);
        int nextFlow = (int) ComProxyFrames.readLong(text, "flowControl", flowControl);
        if (nextBaud <= 0 || nextData < 5 || nextData > 8
                || !(nextStop == 0 || nextStop == 1 || nextStop == 2)
                || nextParity < 0 || nextParity > 4 || nextFlow < 0) {
            sendError("serial_params_invalid", "串口参数不合法（baud/dataBits/stopBits/parity/flowControl）");
            return;
        }
        int prevBaud = baudRate;
        int prevData = dataBits;
        int prevStop = stopBits;
        int prevParity = parity;
        int prevFlow = flowControl;
        baudRate = nextBaud;
        dataBits = nextData;
        stopBits = nextStop;
        parity = nextParity;
        flowControl = nextFlow;
        cancelSerialRetry();
        closeSerial();
        try {
            openSerial();
            sendState("open", null);
            reportSignals();
            sendTextFrame("{\"c\":\"params\",\"baud\":" + baudRate
                    + ",\"dataBits\":" + dataBits + ",\"stopBits\":" + stopBits
                    + ",\"parity\":" + parity + ",\"flowControl\":" + flowControl + "}");
            log.info("[com-agent] 串口参数已更新 device={} baud={} dataBits={} stop={} parity={} flow={}",
                    device, baudRate, dataBits, stopBits, parity, flowControl);
        } catch (Exception e) {
            baudRate = prevBaud;
            dataBits = prevData;
            stopBits = prevStop;
            parity = prevParity;
            flowControl = prevFlow;
            String msg = e.getMessage() != null ? e.getMessage() : e.toString();
            sendState("failed", msg);
            sendError("serial_params_failed", msg);
            log.warn("[com-agent] 更新串口参数失败 device={}: {}", device, msg);
            try {
                openSerial();
                sendState("open", null);
                reportSignals();
            } catch (Exception rollbackFailure) {
                scheduleSerialRetry();
            }
        }
    }

    /**
     * 枚举本机串口并回 ports 清单（name/desc/opened/current）。
     * 枚举失败回空清单 + 错误帧，不伪造端口。</p>
     */
    private void reportPorts() {
        StringBuilder json = new StringBuilder("{\"c\":\"ports\",\"current\":\"")
                .append(ComProxyFrames.escape(device == null ? "" : device))
                .append("\",\"items\":[");
        boolean first = true;
        int count = 0;
        try {
            for (SerialPort candidate : SerialPort.getCommPorts()) {
                if (candidate == null) {
                    continue;
                }
                String name = candidate.getSystemPortName();
                if (name == null || name.isBlank()) {
                    continue;
                }
                if (!first) {
                    json.append(',');
                }
                first = false;
                json.append("{\"name\":\"").append(ComProxyFrames.escape(name)).append("\"")
                        .append(",\"desc\":\"").append(ComProxyFrames.escape(
                                candidate.getDescriptivePortName() == null ? "" : candidate.getDescriptivePortName()))
                        .append("\",\"opened\":").append(candidate.isOpen()).append('}');
                count++;
            }
        } catch (Exception e) {
            log.warn("[com-agent] 枚举串口失败: {}", e.getMessage());
            sendError("serial_list_failed", String.valueOf(e.getMessage()));
        }
        json.append("],\"count\":").append(count).append('}');
        sendTextFrame(json.toString());
    }

    /**
     * 当前口已开时补发 open+信号（switchPort 同口直通）。</p>
     */
    private void sendStateSerialOpen() {
        SerialPort p = port;
        if (p != null && p.isOpen()) {
            sendState("open", null);
            reportSignals();
        } else {
            openSerialAndReport();
        }
    }

    /**
     * 发送任意文本帧。</p>
     *
     * @param payload 已拼好的 JSON 文本
     */
    private void sendTextFrame(String payload) {
        ComProxyFrames.Sink s = sink;
        if (s == null || !s.isOpen()) {
            return;
        }
        try {
            s.sendText(payload);
        } catch (IOException e) {
            log.debug("[com-agent] 文本上报失败: {}", e.getMessage());
        }
    }

    /**
     * 关闭串口（幂等）。
     */
    private void closeSerial() {
        SerialPort p = port;
        port = null;
        if (p != null) {
            try {
                if (p.isOpen()) {
                    p.closePort();
                }
            } catch (RuntimeException ignored) {
                // 关闭 best-effort
            }
        }
        Thread r = serialReader;
        if (r != null && r != Thread.currentThread()) {
            r.interrupt();
        }
        serialReader = null;
    }

    /**
     * 断开收口：上报 disconnected 并调度重连。
     */
    private void onDisconnected() {
        if (!running.get()) {
            return;
        }
        log.warn("[com-agent] 与代理断开，调度重连");
        ComProxyFrames.Sink s = sink;
        sink = null;
        if (s != null) {
            try {
                s.close(1006, "disconnected");
            } catch (Exception ignored) {
                // 已关
            }
        }
        scheduleReconnect();
    }

    /**
     * 调度重连（3s 后）。
     */
    private void scheduleReconnect() {
        if (!running.get() || reconnectScheduler == null) {
            return;
        }
        reconnectFuture = reconnectScheduler.schedule(() -> {
            if (running.get()) {
                connectOnce();
            }
        }, 3, TimeUnit.SECONDS);
    }

    /**
     * 截断长文本（日志用）。
     *
     * @param text 原文本
     * @return 截断后
     */
    private static String prune(String text) {
        return text == null ? "" : (text.length() > 200 ? text.substring(0, 200) + "..." : text);
    }
}
