package com.chua.starter.service.socket;

import com.chua.common.support.network.discovery.Discovery;
import com.chua.common.support.utils.DigestUtils;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.project.Project;
import com.chua.starter.discovery.support.service.DiscoveryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Socket 服务实例自注册。
 *
 * <p>每个开启 Socket 的实例启动时把自身对外地址注册进服务发现（挂在 self 节点），
 * 停机时反注册。设置接口聚合 {@code SocketUrl} 时按存活实例生成地址列表，
 * 多实例部署不再依赖数据库里的单个固定值，实例滚动发布后前端自动切到存活地址。</p>
 *
 * <p>注册地址与设置同步（写库兜底值）共用 {@link SocketAddressUtils} 的解析口径，
 * 保证两边算出的对外地址一致。注册元数据带 {@code svcUrl}（完整 origin，保留显式
 * https / 域名发布地址）、{@code svcHost}、{@code svcPort}，供聚合端解析。</p>
 *
 * <p>注册实例带稳定身份：{@code id}=应用 UUID、{@code serverId}={@code md5(host+port)}
 * 地址指纹——服务发现的读取路径按 serverId 幂等去重、反注册按 serverId 匹配，
 * 缺少身份的注册会被读取路径丢弃。带 TTL 的服务发现后端（如 Redis，注册记录
 * 90 秒过期）由 {@link #HEARTBEAT_INTERVAL_SECONDS} 心跳重写续期，进程崩溃后
 * 记录自然过期、不残留死实例。</p>
 */
@Slf4j
@Component
public class SocketInstanceRegistrar {

    /**
     * Socket 实例在服务发现中的服务路径，注册与存活查询共用。
     */
    public static final String SOCKET_SERVICE_PATH = "/socket/instance";

    /**
     * 注册元数据：服务发布主机。
     */
    public static final String METADATA_SVC_HOST = "svcHost";

    /**
     * 注册元数据：服务发布端口。
     */
    public static final String METADATA_SVC_PORT = "svcPort";

    /**
     * 注册元数据：服务发布地址（完整 origin）。
     */
    public static final String METADATA_SVC_URL = "svcUrl";

    /**
     * 心跳续期间隔（秒）。
     *
     * <p>带 TTL 的服务发现后端（如 Redis，注册记录 90 秒过期）要求调用方按固定间隔
     * 重写注册记录续期；30 秒间隔保证记录在 TTL 到期前至少续期两次。</p>
     */
    public static final long HEARTBEAT_INTERVAL_SECONDS = 30L;

    private final DiscoveryService discoveryService;

    /**
     * 套接字服务是否启用（yaml 服务端握手开关）。
     */
    @Value("${plugin.socket.enable:false}")
    private boolean socketEnable;

    @Value("${plugin.socket.host:localhost}")
    private String socketHost;

    @Value("${plugin.socket.publish-host:}")
    private String socketPublishHost;

    @Value("${plugin.socket.publish-port:-1}")
    private int socketPublishPort;

    @Value("${plugin.socket.public-url:}")
    private String socketPublicUrl;

    @Value("${plugin.socket.room[0].port:29181}")
    private int socketPort;

    private volatile boolean registered;

    /**
     * 注册实例身份（应用 UUID，实例生命周期内稳定），与框架自节点注册口径一致。
     */
    private volatile String instanceId;

    /**
     * 当前注册进服务发现的实例信息，心跳续期与停机摘除共用同一身份。
     */
    private volatile Discovery registeredDiscovery;

    /**
     * 心跳续期调度器（带 TTL 的服务发现后端需要周期性重写注册记录）。
     */
    private volatile ScheduledExecutorService heartbeatExecutor;

    public SocketInstanceRegistrar(DiscoveryService discoveryService) {
        this.discoveryService = discoveryService;
    }

    /**
     * 应用就绪后把本实例的 Socket 服务地址注册进服务发现。
     *
     * <p>注册实例带稳定身份：{@code id}=应用 UUID、{@code serverId}={@code md5(host+port)}；
     * 注册成功后启动 30 秒心跳，为带 TTL 的服务发现后端（如 Redis，记录 90 秒过期）
     * 周期性续期。</p>
     */
    @EventListener(ApplicationReadyEvent.class)
    public void registerSelf() {
        if (!socketEnable) {
            return;
        }
        try {
            instanceId = resolveInstanceId();
            Discovery discovery = buildRegistration();
            discoveryService.registerService(SOCKET_SERVICE_PATH, discovery);
            registeredDiscovery = discovery;
            registered = true;
            startHeartbeat();
            log.info("[Socket注册] Socket实例已注册到服务发现: path={}, id={}, serverId={}, url={}",
                    SOCKET_SERVICE_PATH, discovery.getId(), discovery.getServerId(),
                    discovery.getMetadata().get(METADATA_SVC_URL));
        } catch (Exception e) {
            log.warn("[Socket注册] Socket实例注册失败（存活聚合将回落数据库配置）: {}", e.getMessage());
        }
    }

    /**
     * 停机时把本实例的 Socket 服务地址从服务发现摘除。
     *
     * <p>先停心跳再摘除，避免摘除后又被心跳重新注册；按注册时的同一实例身份
     * （serverId = md5(host+port)）反注册，不会误删其它实例。反注册失败的残留
     * 由服务发现后端的 TTL/心跳超时自行剔除。</p>
     */
    @EventListener(ContextClosedEvent.class)
    public void unregisterSelf() {
        if (!registered) {
            return;
        }
        stopHeartbeat();
        try {
            Discovery target = registeredDiscovery;
            if (target != null) {
                discoveryService.unregisterService(SOCKET_SERVICE_PATH, target);
                log.info("[Socket注册] Socket实例已从服务发现摘除: url={}",
                        target.getMetadata().get(METADATA_SVC_URL));
            }
        } catch (Exception e) {
            log.warn("[Socket注册] Socket实例反注册失败（节点下线后由心跳剔除）: {}", e.getMessage());
        } finally {
            registered = false;
            registeredDiscovery = null;
        }
    }

    /**
     * 构建本实例的注册信息。
     *
     * <p>地址解析与设置同步（写库兜底值）共用 {@link SocketAddressUtils} 口径；
     * serverId 取 {@code md5(svcHost + svcPort)} 地址指纹，是聚合去重与摘除匹配的键。</p>
     *
     * @return 注册信息
     */
    private Discovery buildRegistration() {
        String svcHost = SocketAddressUtils.resolvePublishHost(socketPublishHost, socketHost);
        int svcPort = SocketAddressUtils.resolvePublishPort(socketPublishPort, socketPort);
        String svcUrl = SocketAddressUtils.resolvePublishUrl(socketPublicUrl, socketPublishHost,
                socketHost, socketPublishPort, socketPort);
        return Discovery.builder()
                .id(instanceId)
                .serverId(DigestUtils.md5(svcHost + svcPort))
                .host(svcHost)
                .port(svcPort)
                .metadata(Map.of(
                        METADATA_SVC_HOST, svcHost,
                        METADATA_SVC_PORT, String.valueOf(svcPort),
                        METADATA_SVC_URL, svcUrl))
                .build();
    }

    /**
     * 解析注册实例身份：优先应用 UUID（与框架自节点注册一致），失败时退回随机 UUID。
     *
     * @return 实例身份
     */
    private String resolveInstanceId() {
        try {
            String applicationUuid = Project.getInstance().calcApplicationUuid();
            if (StringUtils.isNotBlank(applicationUuid)) {
                return applicationUuid;
            }
        } catch (Exception e) {
            log.debug("[Socket注册] 获取应用UUID失败，改用随机实例ID: {}", e.getMessage());
        }
        return UUID.randomUUID().toString();
    }

    /**
     * 启动心跳续期：带 TTL 的服务发现后端（如 Redis，注册记录 90 秒过期）要求调用方
     * 按固定间隔重写注册记录，停止心跳后记录自然过期，进程崩溃时也不会残留死实例。
     */
    private void startHeartbeat() {
        if (heartbeatExecutor != null) {
            return;
        }
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "socket-instance-heartbeat");
            thread.setDaemon(true);
            return thread;
        });
        heartbeatExecutor = executor;
        executor.scheduleWithFixedDelay(this::renewRegistration,
                HEARTBEAT_INTERVAL_SECONDS, HEARTBEAT_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * 心跳续期：先摘除旧记录再重注册。
     *
     * <p>对 Redis 等带 TTL 的后端等于重置存活时间；对本地缓存实现先删后加，
     * 避免同一实例在缓存列表里反复追加。摘除与重注册之间的空窗极短（微秒级），
     * 期间聚合端按设计回落数据库兜底值。</p>
     */
    private void renewRegistration() {
        if (!registered) {
            return;
        }
        try {
            Discovery discovery = buildRegistration();
            discoveryService.unregisterService(SOCKET_SERVICE_PATH, discovery);
            discoveryService.registerService(SOCKET_SERVICE_PATH, discovery);
            registeredDiscovery = discovery;
        } catch (Exception e) {
            log.debug("[Socket注册] Socket实例心跳续期失败: {}", e.getMessage());
        }
    }

    /**
     * 停止心跳续期。
     */
    private void stopHeartbeat() {
        ScheduledExecutorService executor = heartbeatExecutor;
        heartbeatExecutor = null;
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    /**
     * 解析当前存活的 Socket 实例对外地址列表。
     *
     * @return 存活实例地址集合；无存活实例或查询失败返回空集合
     */
    public Set<String> resolveAliveSocketUrls() {
        try {
            Set<Discovery> all = discoveryService.getDiscoveryAll(SOCKET_SERVICE_PATH);
            if (all == null || all.isEmpty()) {
                return Collections.emptySet();
            }
            Set<String> urls = new LinkedHashSet<>();
            for (Discovery item : all) {
                String url = resolveInstanceUrl(item);
                if (StringUtils.isNotBlank(url)) {
                    urls.add(url);
                }
            }
            return urls;
        } catch (Exception e) {
            log.debug("[Socket注册] 查询存活Socket实例失败: {}", e.getMessage());
            return Collections.emptySet();
        }
    }

    /**
     * 解析单个注册实例的对外地址。
     *
     * <p>优先取注册元数据里的 {@code svcUrl}（保留显式 https / 域名发布地址），
     * 回退按 {@code svcHost:svcPort} 拼 {@code http://} 地址。</p>
     *
     * @param discovery 注册实例
     * @return 对外地址；无法解析返回 null
     */
    private String resolveInstanceUrl(Discovery discovery) {
        if (discovery == null) {
            return null;
        }
        Map<String, String> metadata = discovery.getMetadata();
        if (metadata != null && StringUtils.isNotBlank(metadata.get(METADATA_SVC_URL))) {
            return metadata.get(METADATA_SVC_URL).trim();
        }
        String host = metadata != null ? metadata.get(METADATA_SVC_HOST) : null;
        int port = parsePort(metadata != null ? metadata.get(METADATA_SVC_PORT) : null);
        if (StringUtils.isBlank(host)) {
            host = discovery.getHost();
        }
        if (port <= 0) {
            port = discovery.getPort();
        }
        if (StringUtils.isBlank(host) || port <= 0) {
            return null;
        }
        return String.format("http://%s:%d", host, port);
    }

    /**
     * 解析端口号。
     *
     * @param value 端口字符串
     * @return 端口；无效返回 -1
     */
    private int parsePort(String value) {
        if (StringUtils.isBlank(value)) {
            return -1;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
