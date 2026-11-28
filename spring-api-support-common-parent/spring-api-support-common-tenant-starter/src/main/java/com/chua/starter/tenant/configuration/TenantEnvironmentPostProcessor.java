package com.chua.starter.tenant.configuration;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;

import java.util.HashMap;
import java.util.Map;

/**
 * 租户环境配置后处理器
 * <p>
 * 根据租户模块的配置自动设置 同步 模块的配置，实现配置串联。
 * </p>
 *
 * @since 2024/12/06
 * @author CH
 */
public class TenantEnvironmentPostProcessor implements EnvironmentPostProcessor {

    /**
     * Tenant_前缀
    */
    private static final String TENANT_PREFIX = "plugin.mybatis-plus.tenant.";
    /**
     * 同步_前缀
    */
    private static final String SYNC_PREFIX = "plugin.sync.";

    @Override
    /**
     * Post处理环境
    */
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        // 检查服务端同步是否启用
        boolean serverEnabled = "true".equalsIgnoreCase(environment.getProperty(TENANT_PREFIX + "server.enable", "false"));
        boolean serverSyncEnabled = "true".equalsIgnoreCase(environment.getProperty(TENANT_PREFIX + "server.sync-enable", "false"));

        // 检查客户端同步是否启用
        boolean clientEnabled = "true".equalsIgnoreCase(environment.getProperty(TENANT_PREFIX + "client.enable", "false"));
        boolean clientSyncEnabled = "true".equalsIgnoreCase(environment.getProperty(TENANT_PREFIX + "client.sync-enable", "false"));

 // 准备要设置的 同步 配置
        Map<String, Object> syncProperties = new HashMap<>();

        // 服务端模式
        if (serverEnabled && serverSyncEnabled) {
            if (environment.getProperty(SYNC_PREFIX + "server.enable") == null) {
                syncProperties.put(SYNC_PREFIX + "server.enable", "true");
            }
            if (environment.getProperty(SYNC_PREFIX + "type") == null) {
                syncProperties.put(SYNC_PREFIX + "type", "server");
            }
            linkServerConfig(environment, syncProperties);
        }

        // 客户端模式
        if (clientEnabled && clientSyncEnabled) {
            if (environment.getProperty(SYNC_PREFIX + "client.enable") == null) {
                syncProperties.put(SYNC_PREFIX + "client.enable", "true");
            }
            if (environment.getProperty(SYNC_PREFIX + "type") == null) {
                syncProperties.put(SYNC_PREFIX + "type", "client");
            }
            linkClientConfig(environment, syncProperties);
        }

        // 添加配置源
        if (!syncProperties.isEmpty()) {
            MutablePropertySources propertySources = environment.getPropertySources();
            propertySources.addLast(new MapPropertySource("tenantSyncProperties", syncProperties));
        }
    }

    /**
     * 串联服务端配置
     * @param environment 环境
     * @param syncProperties 同步属性
     */
    private void linkServerConfig(ConfigurableEnvironment environment, Map<String, Object> syncProperties) {
        String host = environment.getProperty(TENANT_PREFIX + "server.host", "0.0.0.0");
        String port = environment.getProperty(TENANT_PREFIX + "server.port", "19380");
        String protocol = environment.getProperty(TENANT_PREFIX + "server.protocol", "rsocket");

        if (environment.getProperty(SYNC_PREFIX + "server.host") == null) {
            syncProperties.put(SYNC_PREFIX + "server.host", host);
        }
        if (environment.getProperty(SYNC_PREFIX + "server.port") == null) {
            syncProperties.put(SYNC_PREFIX + "server.port", port);
        }
        if (environment.getProperty(SYNC_PREFIX + "server.protocol") == null) {
            syncProperties.put(SYNC_PREFIX + "server.protocol", protocol);
        }
    }

    /**
     * 串联客户端配置
     *
     * <p>服务发现优先：{@code client.discovery-name} 非空时串联到
     * {@code plugin.sync.client.discovery-name}，同步客户端按发现中心寻址，
     * {@code server-host} / {@code server-port} 只作兜底。{@code server-host}
     * 也可写成 {@code discovery://<服务名>} 或裸服务名（同步客户端同样按发现解析）。</p>
     *
     * @param environment 环境
     * @param syncProperties 同步属性
     */
    private void linkClientConfig(ConfigurableEnvironment environment, Map<String, Object> syncProperties) {
        String serverHost = environment.getProperty(TENANT_PREFIX + "client.server-host", "localhost");
        String serverPort = environment.getProperty(TENANT_PREFIX + "client.server-port", "19380");
        String protocol = environment.getProperty(TENANT_PREFIX + "client.protocol", "rsocket");
        String discoveryName = environment.getProperty(TENANT_PREFIX + "client.discovery-name");
        String scatterId = environment.getProperty(TENANT_PREFIX + "client.scatter-id");

        if (environment.getProperty(SYNC_PREFIX + "client.server-host") == null) {
            syncProperties.put(SYNC_PREFIX + "client.server-host", serverHost);
        }
        if (environment.getProperty(SYNC_PREFIX + "client.server-port") == null) {
            syncProperties.put(SYNC_PREFIX + "client.server-port", serverPort);
        }
        if (environment.getProperty(SYNC_PREFIX + "client.protocol") == null) {
            syncProperties.put(SYNC_PREFIX + "client.protocol", protocol);
        }
        // 发现服务优先：配置了服务名就走注册中心，不再依赖写死的平台地址
        if (discoveryName != null && !discoveryName.isBlank()
                && environment.getProperty(SYNC_PREFIX + "client.discovery-name") == null) {
            syncProperties.put(SYNC_PREFIX + "client.discovery-name", discoveryName);
        }
        if (scatterId != null && !scatterId.isBlank()
                && environment.getProperty(SYNC_PREFIX + "client.scatter-id") == null) {
            syncProperties.put(SYNC_PREFIX + "client.scatter-id", scatterId);
        }
    }
}
