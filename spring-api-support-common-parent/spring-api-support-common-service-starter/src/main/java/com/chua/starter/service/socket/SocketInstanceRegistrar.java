package com.chua.starter.service.socket;

import com.chua.common.support.network.discovery.Discovery;
import com.chua.common.support.utils.StringUtils;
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

    public SocketInstanceRegistrar(DiscoveryService discoveryService) {
        this.discoveryService = discoveryService;
    }

    /**
     * 应用就绪后把本实例的 Socket 服务地址注册进服务发现。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void registerSelf() {
        if (!socketEnable) {
            return;
        }
        try {
            String svcHost = SocketAddressUtils.resolvePublishHost(socketPublishHost, socketHost);
            int svcPort = SocketAddressUtils.resolvePublishPort(socketPublishPort, socketPort);
            String svcUrl = SocketAddressUtils.resolvePublishUrl(socketPublicUrl, socketPublishHost,
                    socketHost, socketPublishPort, socketPort);
            Discovery discovery = Discovery.builder()
                    .host(svcHost)
                    .port(svcPort)
                    .metadata(Map.of(
                            METADATA_SVC_HOST, svcHost,
                            METADATA_SVC_PORT, String.valueOf(svcPort),
                            METADATA_SVC_URL, svcUrl))
                    .build();
            discoveryService.registerService(SOCKET_SERVICE_PATH, discovery);
            registered = true;
            log.info("[Socket注册] Socket实例已注册到服务发现: path={}, url={}", SOCKET_SERVICE_PATH, svcUrl);
        } catch (Exception e) {
            log.warn("[Socket注册] Socket实例注册失败（存活聚合将回落数据库配置）: {}", e.getMessage());
        }
    }

    /**
     * 停机时把本实例的 Socket 服务地址从服务发现摘除。
     *
     * <p>按注册元数据里的 {@code svcUrl} 匹配自身条目后反注册，避免误删其它实例；
     * 多实例集群下远端节点由心跳超时自行剔除。</p>
     */
    @EventListener(ContextClosedEvent.class)
    public void unregisterSelf() {
        if (!registered) {
            return;
        }
        try {
            String svcUrl = SocketAddressUtils.resolvePublishUrl(socketPublicUrl, socketPublishHost,
                    socketHost, socketPublishPort, socketPort);
            Set<Discovery> all = discoveryService.getDiscoveryAll(SOCKET_SERVICE_PATH);
            Discovery target = null;
            if (all != null) {
                for (Discovery item : all) {
                    Map<String, String> metadata = item == null ? null : item.getMetadata();
                    if (metadata != null && svcUrl.equals(metadata.get(METADATA_SVC_URL))) {
                        target = item;
                        break;
                    }
                }
            }
            if (target != null) {
                discoveryService.unregisterService(SOCKET_SERVICE_PATH, target);
                log.info("[Socket注册] Socket实例已从服务发现摘除: url={}", svcUrl);
            }
        } catch (Exception e) {
            log.warn("[Socket注册] Socket实例反注册失败（节点下线后由心跳剔除）: {}", e.getMessage());
        } finally {
            registered = false;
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
