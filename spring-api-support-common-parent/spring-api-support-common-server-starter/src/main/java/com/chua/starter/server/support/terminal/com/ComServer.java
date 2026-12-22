package com.chua.starter.server.support.terminal.com;

import com.chua.common.support.network.ProtocolType;
import com.chua.common.support.network.com.ComProxyConfig;
import com.chua.common.support.network.com.ComProxyFrames;
import com.chua.common.support.network.server.AbstractServer;
import com.chua.common.support.network.server.ServerSetting;
import com.chua.common.support.network.server.websocket.WsFrames;
import com.chua.common.support.spi.annotations.Spi;
import com.chua.starter.server.support.terminal.SerialConnectionFactory;
import com.fazecast.jSerialComm.SerialPort;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 本机串口服务器（ComServer，拓扑 A）：设备插在 monitor 主机上时，本节点进程直接
 * 用 jSerialComm 打开本机串口，把字节与控制面直供浏览器 ComClient，不经 PC Agent。
 *
 * <p>与 {@code ComProxyServer} 同一帧契约（二进制 = 串口字节、文本 JSON {@code c} 为命令名），
 * 只少一跳：Client 以 {@code /client?nodeId=&ticket=} 接入（票据由管理端签发，同代理口径），
 * 串口在本进程内持有。</p>
 *
 * <ul>
 *   <li>串口在 {@link #doStart()} 打开：打开失败（设备不存在/被占用/参数不支持）直接抛错，
 *       节点进 ERROR 并给出可读原因——不许“RUNNING 但串口没开”；</li>
 *   <li>Client 控制（signals/break/release/reopen/resize）在本进程内执行并回读信号；</li>
 *   <li>未接入 Client 时串口读泵照常丢弃输出（与代理/Agent 侧一致，不攒积压）；</li>
 *   <li>审批：本拓扑无上行 approval 事件源（AI 写数据走 MCP 时由宿主另行登记），
 *       Client 回的 {@code approve} 只回执通知，不阻断数据面。</li>
 * </ul>
 *
 * <p>由 {@code ServerNodeRegistry} 的 {@code COM} 分支直接构造
 * {@code (ServerSetting, device, SerialConnectionFactory)}，不走 SPI 动态协议。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Slf4j
@Spi("com")
public class ComServer extends AbstractServer {

    /**
     * 单帧上限（串口字节流不会超过该量级，留余量即可）。
     */
    private static final int MAX_PAYLOAD = 256 * 1024;

    /**
     * 串口设备（如 COM3 / /dev/ttyUSB0，switchPort 可切换）。
     */
    @Getter
    private volatile String device;

    /**
     * 串口工厂（参数来自节点 config 映射出的 SerialProperties）。
     */
    private final SerialConnectionFactory factory;

    /**
     * 当前生效串口参数（setParams 可改；首次开串口时以工厂默认播种）。
     */
    private volatile int baudRate;
    private volatile int dataBits = 8;
    private volatile int stopBits = 1;
    private volatile int parity;
    private volatile int flowControl;
    private volatile boolean paramsSeeded;

    /**
     * 节点标识（服务管理落库 id，票据签名用；独立构造时 0）。
     */
    @Getter
    private volatile long nodeId = 0;

    /**
     * 票据签名密钥（节点启动时由注册表注入，缺省派生串）。
     */
    @Getter
    private volatile String ticketSecret = "";

    /**
     * RX 历史环形缓冲（Client 接入回放，1 MiB 上限）。
     */
    private final ComProxyFrames.HistoryRing history = new ComProxyFrames.HistoryRing(
            ComProxyFrames.HistoryRing.DEFAULT_MAX_BYTES);

    /**
     * 监听
     */
    private ServerSocket serverSocket;

    /**
     * 连接池（虚拟线程，与 JDK WS 实现同口径）。
     */
    private java.util.concurrent.ExecutorService executor;

    /**
     * 已打开的串口（启动时打开，release 后关闭、reopen 重开）。
     */
    private volatile SerialPort port;

    /**
     * 串口读线程
     */
    private volatile Thread serialReader;

    /**
     * 在线 Client 集合。
     */
    private final java.util.Set<Conn> clients = ConcurrentHashMap.newKeySet();

    /**
     * 当前控制者（首个接入的 Client）；其余 Client 只读观察。
     * 控制者断开后由下一个接入的 Client 接管；{@code approve} 裁决不走此门禁。
     */
    private volatile Conn controllerConn;

    /**
     * 串口打开失败的业务错误（最近一次，供探针/宿主读状态）。
     */
    @Getter
    private volatile String lastSerialError = "";

    /**
     * 是否处于 release 交还状态（最近一次控制为 release 且尚未 reopen 成功）。
     * 新 Client 接入时据此如实回 closed，避免串口已关还显示 open。
     */
    private volatile boolean serialReleased;

    /**
     * 构造本机串口服务器。
     *
     * @param setting 通用服务器配置（host/port 已回填节点值）
     * @param device  串口设备
     * @param factory 串口工厂
     */
    public ComServer(ServerSetting setting, String device, SerialConnectionFactory factory) {
        super(setting == null ? defaultSetting() : setting);
        this.device = device == null ? "" : device.trim();
        this.factory = factory;
    }

    /**
     * 注入节点标识与票据密钥（注册表构建时调用）。
     *
     * @param nodeId       节点标识
     * @param ticketSecret 票据签名密钥
     */
    public void bindTicket(long nodeId, String ticketSecret) {
        this.nodeId = nodeId;
        this.ticketSecret = ticketSecret == null ? "" : ticketSecret;
    }

    /**
     * 默认 Setting（独立构造时用）。
     *
     * @return Setting
     */
    private static ServerSetting defaultSetting() {
        ServerSetting setting = ServerSetting.defaults();
        setting.setHost(ComProxyConfig.DEFAULT_HOST);
        setting.setPort(19090);
        setting.setProtocol("ws");
        return setting;
    }

    /**
     * 协议类型。
     *
     * @return WS
     */
    @Override
    public ProtocolType getProtocolType() {
        return ProtocolType.WS;
    }

    /**
     * 当前串口是否已打开。
     *
     * @return 已打开返回 true
     */
    public boolean isSerialOpen() {
        SerialPort p = port;
        return p != null && p.isOpen();
    }

    /**
     * 启动：先开串口（失败直接抛错进 ERROR），再监听 WS 端口。
     */
    @Override
    protected void doStart() {
        openSerialOrThrow();
        try {
            serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(setting.isSoReuseAddr());
            serverSocket.setReceiveBufferSize(Math.max(setting.getBufferSize(), 16384));
            serverSocket.bind(new InetSocketAddress(setting.getHost(), setting.getPort()),
                    setting.resolveBacklog(2048));
            setting.setPort(serverSocket.getLocalPort());
            executor = Executors.newVirtualThreadPerTaskExecutor();
            executor.submit(this::acceptLoop);
            log.info("[com] started {}:{} device={}", setting.getHost(), setting.getPort(), device);
        } catch (IOException e) {
            closeSerial();
            throw new RuntimeException("本机串口服务监听失败: " + e.getMessage(), e);
        }
    }

    /**
     * 停止：关监听与 Client、关串口。
     */
    @Override
    protected void doStop() {
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            log.debug("[com] 关闭监听失败: {}", e.getMessage());
        }
        for (Conn client : clients) {
            client.close(1001, "server stopping");
        }
        clients.clear();
        closeSerial();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        log.info("[com] stopped");
    }

    /**
     * 打开串口并起读泵；失败抛 {@link IllegalStateException}（节点进 ERROR）。
     */
    private void openSerialOrThrow() {
        if (device.isBlank()) {
            throw new IllegalStateException("本机串口未配置设备 config.device");
        }
        SerialPort opened;
        try {
            if (!paramsSeeded && factory != null) {
                var seeded = factory.currentParams();
                if (seeded != null) {
                    baudRate = seeded.getBaudRate();
                    dataBits = seeded.getDataBits();
                    stopBits = seeded.getStopBits();
                    parity = seeded.getParity();
                    flowControl = seeded.getFlowControl();
                }
                paramsSeeded = true;
            }
            opened = paramsSeeded && baudRate > 0
                    ? factory.openDevice(device, baudRate, dataBits, stopBits, parity, flowControl)
                    : factory.openDevice(device);
        } catch (IllegalStateException e) {
            lastSerialError = e.getMessage();
            throw e;
        } catch (Exception e) {
            lastSerialError = e.getMessage();
            throw new IllegalStateException("打开本机串口失败 " + device + " - " + e.getMessage(), e);
        }
        port = opened;
        lastSerialError = "";
        serialReleased = false;
        startSerialReader();
        broadcastClients("{\"c\":\"state\",\"state\":\"open\"}");
        log.info("[com] 串口已打开 device={}", device);
    }

    /**
     * 起串口读线程（串口 -> 全部 Client 二进制）。
     */
    private void startSerialReader() {
        Thread reader = new Thread(() -> {
            byte[] buffer = new byte[4096];
            while (!Thread.currentThread().isInterrupted()) {
                SerialPort p = port;
                if (p == null || !p.isOpen()) {
                    break;
                }
                int len;
                try {
                    len = p.readBytes(buffer, 0);
                } catch (RuntimeException e) {
                    log.warn("[com] 串口读取异常 device={}: {}", device, e.getMessage());
                    broadcastClients("{\"c\":\"error\",\"code\":\"serial_read_failed\",\"msg\":\""
                            + ComProxyFrames.escape("读取串口失败: " + e.getMessage()) + "\"}");
                    broadcastClients("{\"c\":\"state\",\"state\":\"failed\"}");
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
                byte[] copy = Arrays.copyOf(buffer, len);
                history.append(copy);
                broadcastClientsBinary(copy);
            }
        }, "com-serial-reader");
        reader.setDaemon(true);
        serialReader = reader;
        reader.start();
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
     * 接纳循环。
     */
    private void acceptLoop() {
        while (serverSocket != null && !serverSocket.isClosed()
                && !Thread.currentThread().isInterrupted()) {
            try {
                Socket socket = serverSocket.accept();
                if (!accepting) {
                    socket.close();
                    continue;
                }
                if (!tryAcquireConnection()) {
                    socket.close();
                    continue;
                }
                try {
                    socket.setTcpNoDelay(setting.isTcpNoDelay());
                    applySocketOptions(socket);
                    Conn conn = new Conn(socket);
                    executor.submit(() -> handleClient(conn));
                } catch (Exception e) {
                    socket.close();
                    releaseConnection();
                }
            } catch (IOException e) {
                if (serverSocket != null && serverSocket.isClosed()) {
                    break;
                }
                log.warn("[com] accept failed: {}", e.getMessage());
            }
        }
    }

    /**
     * 处理一条 Client 连接：握手后进读循环，断开只摘自己。
     *
     * @param conn 连接
     */
    private void handleClient(Conn conn) {
        try {
            if (!handshake(conn)) {
                return;
            }
            clients.add(conn);
            boolean controller = claimController(conn);
            conn.controller = controller;
            // 按真实串口状态推送：已 release 交还时如实 closed，不替串口造 open
            if (isSerialOpen()) {
                conn.sendText("{\"c\":\"state\",\"state\":\"open\"}");
                reportSignalsTo(conn);
            } else if (serialReleased) {
                conn.sendText("{\"c\":\"state\",\"state\":\"closed\",\"error\":null}");
            } else if (!lastSerialError.isBlank()) {
                conn.sendText("{\"c\":\"state\",\"state\":\"failed\",\"error\":\""
                        + ComProxyFrames.escape(lastSerialError) + "\"}");
            } else {
                conn.sendText("{\"c\":\"state\",\"state\":\"closed\",\"error\":null}");
            }
            replayHistory(conn);
            conn.sendText("{\"c\":\"control\",\"controller\":" + controller + "}");
            readLoop(conn);
        } catch (IOException e) {
            log.debug("[com] client closed: {}", e.getMessage());
        } finally {
            conn.cleanup();
            releaseConnection();
        }
    }

    /**
     * 完成 WS 握手（只收 /client 路径，其余契约外直接断开）。
     *
     * @param conn 连接
     * @return 成功返回 true
     * @throws IOException IO 失败
     */
    private boolean handshake(Conn conn) throws IOException {
        InputStream in = conn.socket.getInputStream();
        OutputStream out = conn.socket.getOutputStream();

        // 循环读到完整请求头（分片到达时只读一次会丢 Connection 头）；
        // Obscura 可能不发结尾空行，以 Key 行到达为提前退出条件
        byte[] buf = new byte[16384];
        int read = 0;
        long deadline = System.currentTimeMillis() + 5000;
        while (read < buf.length) {
            int n = in.read(buf, read, buf.length - read);
            if (n <= 0) {
                break;
            }
            read += n;
            String probe = new String(buf, 0, read, StandardCharsets.UTF_8);
            String lower = probe.toLowerCase();
            if (probe.indexOf("\r\n\r\n") >= 0 || lower.contains("sec-websocket-key:")) {
                if (probe.indexOf("\r\n\r\n") < 0) {
                    try { Thread.sleep(50); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                    int extra = in.available() > 0 ? in.read(buf, read, buf.length - read) : 0;
                    if (extra > 0) {
                        read += extra;
                    }
                }
                break;
            }
            if (System.currentTimeMillis() > deadline) {
                break;
            }
        }
        if (read <= 0) {
            conn.closed.set(true);
            return false;
        }
        String head = new String(buf, 0, read, StandardCharsets.UTF_8);
        String[] lines = head.split("\r\n");
        String requestLine = lines.length > 0 ? lines[0] : "";
        String key = null;
        for (String line : lines) {
            if (line.toLowerCase().startsWith("sec-websocket-key:")) {
                key = line.substring(line.indexOf(':') + 1).trim();
                break;
            }
        }
        if (key == null) {
            conn.closed.set(true);
            return false;
        }
        String target = requestLine.contains(" ") ? requestLine.split(" ")[1] : requestLine;
        String path = target;
        java.util.Map<String, String> query = new java.util.concurrent.ConcurrentHashMap<>();
        int q = target.indexOf('?');
        if (q >= 0) {
            path = target.substring(0, q);
            for (String pair : target.substring(q + 1).split("&")) {
                int eq = pair.indexOf('=');
                if (eq > 0) {
                    query.put(pair.substring(0, eq), percentDecode(pair.substring(eq + 1)));
                }
            }
        }
        if (!path.endsWith(ComProxyConfig.CLIENT_PATH)) {
            conn.closed.set(true);
            return false;
        }
        // Client 票据：管理端短时票据（nodeId 匹配 + 未过期 + HMAC 一致）
        long expectNodeId = parseLongOr(query.get("nodeId"), nodeId);
        String secret = ticketSecret == null || ticketSecret.isBlank()
                ? "com:" + expectNodeId : ticketSecret;
        if (!ComProxyFrames.validTicket(secret, expectNodeId, query.get("ticket"),
                System.currentTimeMillis())) {
            out.write("HTTP/1.1 401 Unauthorized\r\nContent-Length: 0\r\n\r\n"
                    .getBytes(StandardCharsets.US_ASCII));
            out.flush();
            conn.closed.set(true);
            return false;
        }
        String response = "HTTP/1.1 101 Switching Protocols\r\n"
                + "Upgrade: websocket\r\n"
                + "Connection: Upgrade\r\n"
                + "Sec-WebSocket-Accept: " + computeAccept(key) + "\r\n"
                + "\r\n";
        out.write(response.getBytes(StandardCharsets.US_ASCII));
        out.flush();
        conn.out = out;
        int headEnd = head.indexOf("\r\n\r\n");
        if (headEnd >= 0 && read > headEnd + 4) {
            conn.leftover = Arrays.copyOfRange(buf, headEnd + 4, read);
        }
        return true;
    }

    /**
     * 计算 Sec-WebSocket-Accept。
     *
     * @param key 客户端密钥
     * @return 应答值
     */
    private String computeAccept(String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11")
                    .getBytes(StandardCharsets.US_ASCII));
            return Base64.getEncoder().encodeToString(digest);
        } catch (Exception e) {
            throw new RuntimeException("WebSocket Accept 计算失败: " + e.getMessage(), e);
        }
    }

    /**
     * Client 读循环：二进制写串口、文本控制在本进程执行。
     *
     * @param conn 连接
     * @throws IOException IO 失败
     */
    private void readLoop(Conn conn) throws IOException {
        InputStream in = conn.socket.getInputStream();
        int maxPayload = Math.max(setting.getMaxFrameSize(), MAX_PAYLOAD);
        StringBuilder textBuf = new StringBuilder();
        java.io.ByteArrayOutputStream binBuf = new java.io.ByteArrayOutputStream();
        boolean fragText = false;
        boolean fragBinary = false;

        while (!conn.socket.isClosed() && !Thread.currentThread().isInterrupted()) {
            WsFrames.FrameHeader header;
            try {
                header = readHeaderWithLeftover(conn, in);
            } catch (RuntimeException e) {
                if (e.getCause() instanceof IOException io) {
                    throw io;
                }
                throw e;
            }
            if (header == null) {
                break;
            }
            byte[] payload = WsFrames.readPayload(in, header, maxPayload);
            if (header.opcode == WsFrames.OPCODE_CLOSE) {
                break;
            }
            if (header.opcode == 0x9) {
                conn.offerFrame(ComProxyFrames.frame(0xA, payload), false);
                continue;
            }
            if (header.opcode == 0xA) {
                continue;
            }
            if (header.opcode == WsFrames.OPCODE_TEXT) {
                fragText = true;
                textBuf.append(new String(payload, StandardCharsets.UTF_8));
                if (!header.fin) {
                    continue;
                }
                String text = textBuf.toString();
                textBuf.setLength(0);
                fragText = false;
                onClientText(conn, text);
            } else if (header.opcode == WsFrames.OPCODE_BINARY) {
                fragBinary = true;
                binBuf.write(payload, 0, payload.length);
                if (!header.fin) {
                    continue;
                }
                byte[] data = binBuf.toByteArray();
                binBuf.reset();
                fragBinary = false;
                writeSerial(conn, data);
            } else if (header.opcode == 0x0) {
                if (fragText) {
                    textBuf.append(new String(payload, StandardCharsets.UTF_8));
                    if (header.fin) {
                        String text = textBuf.toString();
                        textBuf.setLength(0);
                        fragText = false;
                        onClientText(conn, text);
                    }
                } else if (fragBinary) {
                    binBuf.write(payload, 0, payload.length);
                    if (header.fin) {
                        byte[] data = binBuf.toByteArray();
                        binBuf.reset();
                        fragBinary = false;
                        writeSerial(conn, data);
                    }
                }
            }
        }
    }

    /**
     * 读帧头：优先消费握手残留字节（首帧可能与请求头同段到达）。
     *
     * @param conn 连接
     * @param in   输入流
     * @return 帧头；对端已关返回 null
     * @throws IOException IO 失败
     */
    private WsFrames.FrameHeader readHeaderWithLeftover(Conn conn, InputStream in) throws IOException {
        if (conn.leftover != null && conn.leftover.length > 0) {
            byte[] left = conn.leftover;
            conn.leftover = null;
            // 残留不足一帧头时拼回流：最简单做法是把残留与后续字节一起喂给解析器
            java.io.ByteArrayInputStream spliced = new java.io.ByteArrayInputStream(
                    concat(left, readAvailable(in)));
            WsFrames.FrameHeader header = WsFrames.readHeader(spliced);
            if (header == null) {
                return null;
            }
            // 残留帧的负载必须已在 spliced 内；若负载未到齐则按 EOF 处理（首帧同段到达为常态）
            byte[] extra = spliced.readAllBytes();
            if (extra.length > 0) {
                conn.leftover = concat(extra, conn.leftover);
            }
            return header;
        }
        try {
            return WsFrames.readHeader(in);
        } catch (RuntimeException e) {
            throw e;
        }
    }

    /**
     * 读当前可用的字节（不阻塞等满）。
     *
     * @param in 输入流
     * @return 字节（可能为空）
     * @throws IOException IO 失败
     */
    private byte[] readAvailable(InputStream in) throws IOException {
        byte[] tmp = new byte[8192];
        int n = in.available() > 0 ? in.read(tmp) : 0;
        return n > 0 ? Arrays.copyOf(tmp, n) : new byte[0];
    }

    /**
     * 拼接字节数组。
     *
     * @param a 左
     * @param b 右（容忍 null）
     * @return 拼接结果
     */
    private static byte[] concat(byte[] a, byte[] b) {
        if (b == null || b.length == 0) {
            return a == null ? new byte[0] : a;
        }
        if (a == null || a.length == 0) {
            return b;
        }
        byte[] out = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }

    /**
     * 是否控制者（无控制者时放行首个写请求接管）。
     *
     * @param conn 连接
     * @return 是控制者返回 true
     */
    private boolean isController(Conn conn) {
        return conn != null && conn == controllerConn;
    }

    /**
     * 申领控制权（首个接入者取得；已有控制者时只读）。
     *
     * @param conn 连接
     * @return 取得控制权返回 true
     */
    private synchronized boolean claimController(Conn conn) {
        if (controllerConn == null || !controllerConn.isOpen()) {
            controllerConn = conn;
            return true;
        }
        return controllerConn == conn;
    }

    /**
     * 只读 Client 的写控制拦截：回明确错误并拒绝执行。
     *
     * @param conn 连接
     * @return 已拦截返回 true
     */
    private boolean rejectReadOnly(Conn conn) {
        if (isController(conn)) {
            return false;
        }
        if (!claimController(conn)) {
            // 错误定向发给只读连接本身，不广播：广播会让控制者也看到一条与其无关的 read_only
            try {
                conn.sendText("{\"c\":\"error\",\"code\":\"read_only\","
                        + "\"msg\":\"当前 Client 为只读观察者，控制权在其他连接\"}");
            } catch (IOException ignored) {
                // 读循环收口
            }
            return true;
        }
        conn.controller = true;
        return false;
    }

    /**
     * Client 文本控制在本进程执行。
     *
     * @param text 控制 JSON
     */
    private void onClientText(Conn conn, String text) {
        String c = ComProxyFrames.readString(text, "c");
        if (c == null) {
            return;
        }
        if (!"approve".equals(c) && !"resize".equals(c) && !"listPorts".equals(c)) {
            if (rejectReadOnly(conn)) {
                return;
            }
        }
        switch (c) {
            case "signals" -> applySignals(text);
            case "break" -> applyBreak(ComProxyFrames.readLong(text, "ms", 250));
            case "reopen" -> {
                closeSerial();
                serialReleased = false;
                try {
                    openSerialOrThrow();
                } catch (Exception e) {
                    broadcastClients("{\"c\":\"state\",\"state\":\"failed\",\"error\":\""
                            + ComProxyFrames.escape(String.valueOf(e.getMessage())) + "\"}");
                    broadcastClients("{\"c\":\"error\",\"code\":\"serial_open_failed\",\"msg\":\""
                            + ComProxyFrames.escape(String.valueOf(e.getMessage())) + "\"}");
                }
            }
            case "release" -> {
                closeSerial();
                serialReleased = true;
                broadcastClients("{\"c\":\"state\",\"state\":\"closed\",\"error\":null}");
                log.info("[com] 串口已交还（release）device={}", device);
            }
            case "switchPort" -> {
                String target = ComProxyFrames.readString(text, "device");
                if (target == null || target.isBlank()) {
                    broadcastClients("{\"c\":\"error\",\"code\":\"serial_switch_failed\","
                            + "\"msg\":\"切换目标设备不能为空\"}");
                    return;
                }
                String trimmed = target.trim();
                // 同步切换：关旧开新，成功广播新 open，失败回 failed 且保留可重试（device 已回滚）
                String previous = device;
                closeSerial();
                device = trimmed;
                serialReleased = false;
                try {
                    openSerialOrThrow();
                    broadcastClients("{\"c\":\"ports\",\"current\":\""
                            + ComProxyFrames.escape(trimmed) + "\"}");
                } catch (Exception e) {
                    device = previous;
                    lastSerialError = e.getMessage();
                    broadcastClients("{\"c\":\"state\",\"state\":\"failed\",\"error\":\""
                            + ComProxyFrames.escape(String.valueOf(e.getMessage())) + "\"}");
                    broadcastClients("{\"c\":\"error\",\"code\":\"serial_switch_failed\",\"msg\":\""
                            + ComProxyFrames.escape(String.valueOf(e.getMessage())) + "\"}");
                }
            }
            case "approve" -> broadcastClients("{\"c\":\"approved\",\"id\":"
                    + ComProxyFrames.readLong(text, "id", -1)
                    + ",\"decision\":\"" + ComProxyFrames.escape(
                            ComProxyFrames.readString(text, "decision") == null ? "deny"
                                    : ComProxyFrames.readString(text, "decision")) + "\"}");
            case "setParams" -> applyParams(text);
            case "listPorts" -> reportPorts(conn);
            case "resize" -> log.debug("[com] resize 记录 {}x{}",
                    ComProxyFrames.readLong(text, "cols", 0), ComProxyFrames.readLong(text, "rows", 0));
            default -> log.debug("[com] 未知控制 c={}", c);
        }
    }

    /**
     * 应用串口参数（关口重开 + 回读 params）。校验口径：baud&gt;0、dataBits 5..8、
     * stopBits 0..2、parity 0..4、flowControl&gt;=0；缺省字段保持现值。</p>
     *
     * @param text setParams JSON
     */
    private void applyParams(String text) {
        int nextBaud = (int) ComProxyFrames.readLong(text, "baud", baudRate);
        int nextData = (int) ComProxyFrames.readLong(text, "dataBits", dataBits);
        int nextStop = (int) ComProxyFrames.readLong(text, "stopBits", stopBits);
        int nextParity = (int) ComProxyFrames.readLong(text, "parity", parity);
        int nextFlow = (int) ComProxyFrames.readLong(text, "flowControl", flowControl);
        boolean invalid = nextBaud == 0 || Integer.signum(nextBaud) == -1;
        invalid = invalid || nextData == 0 || nextData == 1 || nextData == 2 || nextData == 3 || nextData == 4 || nextData == 9 || nextData == 10;
        boolean stopInvalid = nextStop != 0;
        if (stopInvalid) { stopInvalid = nextStop != 1; }
        if (stopInvalid) { stopInvalid = nextStop != 2; }
        invalid = invalid || stopInvalid;
        invalid = invalid || Integer.signum(nextParity) == -1 || nextParity == 5 || nextParity == 6;
        invalid = invalid || Integer.signum(nextFlow) == -1;
        if (invalid) {
            broadcastClients("{\"c\":\"error\",\"code\":\"serial_params_invalid\","
                    + "\"msg\":\"串口参数不合法（baud/dataBits/stopBits/parity/flowControl）\"}");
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
        paramsSeeded = true;
        closeSerial();
        serialReleased = false;
        try {
            openSerialOrThrow();
            broadcastClients("{\"c\":\"params\",\"baud\":" + baudRate
                    + ",\"dataBits\":" + dataBits + ",\"stopBits\":" + stopBits
                    + ",\"parity\":" + parity + ",\"flowControl\":" + flowControl + "}");
            log.info("[com] 串口参数已更新 device={} baud={}", device, baudRate);
        } catch (Exception e) {
            baudRate = prevBaud;
            dataBits = prevData;
            stopBits = prevStop;
            parity = prevParity;
            flowControl = prevFlow;
            broadcastClients("{\"c\":\"state\",\"state\":\"failed\",\"error\":\""
                    + ComProxyFrames.escape(String.valueOf(e.getMessage())) + "\"}");
            broadcastClients("{\"c\":\"error\",\"code\":\"serial_params_failed\",\"msg\":\""
                    + ComProxyFrames.escape(String.valueOf(e.getMessage())) + "\"}");
            try {
                openSerialOrThrow();
            } catch (Exception rollbackFailure) {
                lastSerialError = rollbackFailure.getMessage();
            }
        }
    }

    /**
     * 枚举本机串口并回 ports 清单给请求方（只读请求定向回，不广播）。</p>
     *
     * @param conn 请求方连接
     */
    private void reportPorts(Conn conn) {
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
            log.warn("[com] 枚举串口失败: {}", e.getMessage());
            try {
                conn.sendText("{\"c\":\"error\",\"code\":\"serial_list_failed\",\"msg\":\""
                        + ComProxyFrames.escape(String.valueOf(e.getMessage())) + "\"}");
            } catch (IOException ignored) {
                // 读循环收口
            }
            return;
        }
        json.append("],\"count\":").append(count).append('}');
        try {
            conn.sendText(json.toString());
        } catch (IOException ignored) {
            // 读循环收口
        }
    }

    /**
     * 应用信号线（DTR/RTS），缺省字段不动，随后回读广播。
     *
     * @param text signals JSON
     */
    private void applySignals(String text) {
        SerialPort p = port;
        if (p == null || !p.isOpen()) {
            broadcastClients("{\"c\":\"error\",\"code\":\"serial_not_open\",\"msg\":\"串口未打开\"}");
            return;
        }
        String dtrRaw = ComProxyFrames.readRawPublic(text, "dtr");
        String rtsRaw = ComProxyFrames.readRawPublic(text, "rts");
        if (dtrRaw != null) {
            if ("true".equals(dtrRaw) || "1".equals(dtrRaw)) {
                p.setDTR();
            } else {
                p.clearDTR();
            }
        }
        if (rtsRaw != null) {
            if ("true".equals(rtsRaw) || "1".equals(rtsRaw)) {
                p.setRTS();
            } else {
                p.clearRTS();
            }
        }
        broadcastSignals();
    }

    /**
     * 执行 BREAK（保持指定毫秒后清除）。
     *
     * @param ms 毫秒
     */
    private void applyBreak(long ms) {
        SerialPort p = port;
        if (p == null || !p.isOpen()) {
            broadcastClients("{\"c\":\"error\",\"code\":\"serial_not_open\",\"msg\":\"串口未打开\"}");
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
        }, "com-break");
        t.setDaemon(true);
        t.start();
    }

    /**
     * 写串口。
     *
     * @param data 字节
     */
    private void writeSerial(Conn conn, byte[] data) {
        if (rejectReadOnly(conn)) {
            return;
        }
        SerialPort p = port;
        if (p == null || !p.isOpen()) {
            broadcastClients("{\"c\":\"error\",\"code\":\"serial_not_open\",\"msg\":\"串口未打开\"}");
            return;
        }
        try {
            synchronized (this) {
                p.writeBytes(data, data.length);
            }
        } catch (RuntimeException e) {
            broadcastClients("{\"c\":\"error\",\"code\":\"serial_write_failed\",\"msg\":\""
                    + ComProxyFrames.escape("写入串口失败: " + e.getMessage()) + "\"}");
        }
    }

    /**
     * 信号回读文本（当前串口状态）。
     *
     * @return signals JSON；串口未开返回 null
     */
    private String signalsPayload() {
        SerialPort p = port;
        if (p == null || !p.isOpen()) {
            return null;
        }
        return "{\"c\":\"signals\",\"dtr\":" + (p.getDTR() ? 1 : 0)
                + ",\"rts\":" + (p.getRTS() ? 1 : 0)
                + ",\"cts\":" + (p.getCTS() ? 1 : 0)
                + ",\"dsr\":" + (p.getDSR() ? 1 : 0)
                + ",\"ri\":" + (p.getRI() ? 1 : 0)
                + ",\"cd\":" + (p.getDCD() ? 1 : 0)
                + ",\"rtsManual\":true}";
    }

    /**
     * 向全部 Client 广播信号回读。
     */
    private void broadcastSignals() {
        String payload = signalsPayload();
        if (payload != null) {
            broadcastClients(payload);
        }
    }

    /**
     * 向单个 Client 推信号回读（best-effort）。
     *
     * @param conn Client 连接
     */
    private void reportSignalsTo(Conn conn) {
        String payload = signalsPayload();
        if (payload == null) {
            return;
        }
        try {
            conn.sendText(payload);
        } catch (IOException ignored) {
            // 读循环收口
        }
    }

    /**
     * 回放 RX 历史给刚接入的 Client（best-effort，失败不阻断接入）。
     *
     * @param conn Client 连接
     */
    private void replayHistory(Conn conn) {
        try {
            List<ComProxyFrames.HistoryRing.Entry> snapshot = history.snapshot();
            for (ComProxyFrames.HistoryRing.Entry entry : snapshot) {
                conn.sendBinary(entry.bytes());
            }
            long dropped = history.dropped();
            if (dropped > 0) {
                conn.sendText("{\"c\":\"log\",\"missed\":" + dropped + "}");
            }
        } catch (IOException ignored) {
            log.debug("[com] 历史回放失败已忽略");
        }
    }

    /**
     * 解析长整型查询值，失败回落缺省。
     *
     * @param value 原值
     * @param def   缺省值
     * @return 解析结果
     */
    private static long parseLongOr(String value, long def) {
        if (value == null || value.isBlank()) {
            return def;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /**
     * 百分号解码（查询值）。
     *
     * @param value 原值
     * @return 解码值
     */
    private static String percentDecode(String value) {
        if (value == null || !value.contains("%")) {
            return value == null ? "" : value;
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '%' && i + 2 < value.length()) {
                sb.append((char) Integer.parseInt(value.substring(i + 1, i + 3), 16));
                i += 2;
            } else if (ch == '+') {
                sb.append(' ');
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    /**
     * 向全部 Client 广播文本帧。
     *
     * @param text 文本
     */
    private void broadcastClients(String text) {
        for (Conn client : clients) {
            try {
                client.sendText(text);
            } catch (IOException e) {
                log.debug("[com] 广播 Client 失败已摘除: {}", e.getMessage());
                clients.remove(client);
                client.close(1006, "write failed");
            }
        }
    }

    /**
     * 向全部 Client 广播二进制帧。
     *
     * @param data 字节
     */
    private void broadcastClientsBinary(byte[] data) {
        byte[] frame = ComProxyFrames.binaryFrame(data);
        for (Conn client : clients) {
            // 二进制走有界队列：慢客户端只丢最旧帧并在排空后补 missed，不摘除、不拖读泵
            if (!client.offerFrame(frame, true) && !client.isOpen()) {
                log.debug("[com] 广播字节 Client 已关，摘除");
                clients.remove(client);
            }
        }
    }

    /**
     * 当前在线 Client 数（探针/宿主用）。
     *
     * @return 数量
     */
    public int clientCount() {
        return clients.size();
    }

    /**
     * 连接（服务端侧 Sink + 握手残留字节）。
     */
    private class Conn implements ComProxyFrames.Sink {

        /**
         * 底层 Socket
         */
        final Socket socket;

        /**
         * 输出流（握手后赋值）
         */
        volatile OutputStream out;

        /**
         * 关闭标志（幂等）
         */
        final AtomicBoolean closed = new AtomicBoolean(false);

        /**
         * 是否持有控制权（接入时由服务器授予）。
         */
        volatile boolean controller;

        /**
         * 握手同段到达的残留字节（首帧可能与请求头同读到）。
         */
        byte[] leftover;

        /**
         * 出站队列（仅二进制帧；控制帧直写，缺省上限走 ComProxyConfig 默认）。
         */
        final ComProxyFrames.OutboundQueue outbound = new ComProxyFrames.OutboundQueue(
                ComProxyConfig.DEFAULT_CLIENT_QUEUE_FRAMES, ComProxyConfig.DEFAULT_CLIENT_QUEUE_BYTES);

        /**
         * 写线程（握手完成后懒启动）。
         */
        volatile Thread writer;

        /**
         * 控制帧与队列帧共用的写锁（保证帧不交错）。
         */
        final Object writeLock = new Object();

        /**
         * 构造连接。
         *
         * @param socket 底层 Socket
         */
        Conn(Socket socket) {
            this.socket = socket;
        }

        /**
         * 写出一整帧（二进制广播走队列；控制帧直写）。
         *
         * @param frame 帧字节
         * @param queued 是否走出站队列（true=二进制帧）
         * @return 接受返回 true
         */
        boolean offerFrame(byte[] frame, boolean queued) {
            if (closed.get() || out == null) {
                return false;
            }
            if (!queued) {
                synchronized (writeLock) {
                    try {
                        out.write(frame);
                        out.flush();
                        return true;
                    } catch (IOException e) {
                        return false;
                    }
                }
            }
            ensureWriter();
            return outbound.offer(frame);
        }

        /**
         * 确保写线程已起（懒启动，握手后第一次入队时）。
         */
        private void ensureWriter() {
            if (writer != null) {
                return;
            }
            synchronized (this) {
                if (writer != null) {
                    return;
                }
                Thread t = new Thread(() -> {
                    try {
                        byte[] frame;
                        while ((frame = outbound.take()) != null) {
                            OutputStream os = out;
                            if (os == null) {
                                break;
                            }
                            synchronized (writeLock) {
                                os.write(frame);
                                os.flush();
                            }
                            long missed = outbound.takeDropped();
                            if (missed > 0) {
                                synchronized (writeLock) {
                                    os.write(ComProxyFrames.textFrame(
                                            "{\"c\":\"log\",\"missed\":" + missed + "}"));
                                    os.flush();
                                }
                            }
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } catch (IOException e) {
                        // 写失败由 close 收口
                    }
                }, "com-writer");
                t.setDaemon(true);
                writer = t;
                t.start();
            }
        }

        /**
         * 发送文本帧。
         *
         * @param text 文本
         * @throws IOException 写失败
         */
        @Override
        public void sendText(String text) throws IOException {
            if (!offerFrame(ComProxyFrames.textFrame(text), false)) {
                throw new IOException("websocket closed");
            }
        }

        /**
         * 发送二进制帧（入有界队列，慢客户端只丢最旧帧）。
         *
         * @param data 字节
         * @throws IOException 连接已关时抛出
         */
        @Override
        public void sendBinary(byte[] data) throws IOException {
            if (!offerFrame(ComProxyFrames.binaryFrame(data), true)) {
                throw new IOException("websocket closed");
            }
        }

        /**
         * 关闭连接。
         *
         * @param code   关闭码
         * @param reason 原因
         */
        @Override
        public void close(int code, String reason) {
            if (!closed.compareAndSet(false, true)) {
                return;
            }
            try {
                OutputStream os = out;
                if (os != null) {
                    synchronized (writeLock) {
                        os.write(ComProxyFrames.closeFrame(code, reason));
                        os.flush();
                    }
                }
            } catch (Exception ignored) {
                // 关闭 best-effort
            }
            outbound.close();
            try {
                socket.close();
            } catch (IOException ignored) {
                // 已关
            }
        }

        /**
         * 是否打开。
         *
         * @return 打开返回 true
         */
        @Override
        public boolean isOpen() {
            return !closed.get() && !socket.isClosed();
        }

        /**
         * 收口：摘 Client 集合并关连接。
         */
        void cleanup() {
            closed.set(true);
            outbound.close();
            if (controllerConn == this) {
                controllerConn = null;
                controller = false;
            }
            try {
                socket.close();
            } catch (IOException ignored) {
                // 已关
            }
            clients.remove(this);
        }
    }

    /**
     * 连接监听器占位（保持与代理侧同构的字段口径，便于宿主统一读状态）。
     */
    private final List<Runnable> clientCloseListeners = new CopyOnWriteArrayList<>();
}
