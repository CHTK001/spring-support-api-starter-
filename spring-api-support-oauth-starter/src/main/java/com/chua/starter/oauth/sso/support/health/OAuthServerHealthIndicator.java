package com.chua.starter.oauth.sso.support.health;

import com.chua.starter.oauth.sso.support.properties.AuthServerProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * OAuth服务端健康检查指示器
 * <p>
 * 基于springboot Actuator实现，检查OAuth服务的核心依赖状态：
 * - Redis连接状态（令牌存储）
 * - 数据库连接状态（用户数据）
 * - 服务配置状态
 * </p>
 * <p>
 * 访问路径: /actuator/健康/OAuth
 * </p>
 *
 * @since 2024/12/07
 * @author CH
 */
@Slf4j
@Component("oauthServerHealth")
public class OAuthServerHealthIndicator extends AbstractHealthIndicator {

    /**
     * 字符串Redis模板
    */
    private final StringRedisTemplate stringRedisTemplate;
    /**
     * 数据来源
    */
    private final DataSource dataSource;
    /**
     * 认证服务器属性
    */
    private final AuthServerProperties authServerProperties;

    /**
     * Redis健康检查键
     */
    private static final String HEALTH_CHECK_KEY = "oauth:health:check";

    /**
     * 构造 OAuth 服务健康检查指示器。
     *
     * @param stringRedisTemplate Redis 模板
     * @param dataSource 数据源
     * @param authServerProperties 认证服务端属性
     */
    public OAuthServerHealthIndicator(StringRedisTemplate stringRedisTemplate,
                                      DataSource dataSource,
                                      AuthServerProperties authServerProperties) {
        super("OAuth服务健康检查失败");
        this.stringRedisTemplate = stringRedisTemplate;
        this.dataSource = dataSource;
        this.authServerProperties = authServerProperties;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) throws Exception {
        Map<String, Object> details = new LinkedHashMap<>();
        boolean isHealthy = true;

        // 1. 检查Redis连接
        try {
            checkRedisConnection(details);
        } catch (Exception e) {
            isHealthy = false;
            details.put("redis", "DOWN - " + e.getMessage());
            log.error("【健康检查】Redis连接异常: {}", e.getMessage());
        }

        // 2. 检查数据库连接
        try {
            checkDatabaseConnection(details);
        } catch (Exception e) {
            isHealthy = false;
            details.put("database", "DOWN - " + e.getMessage());
            log.error("【健康检查】数据库连接异常: {}", e.getMessage());
        }

        // 3. 添加服务配置信息
        addServiceInfo(details);

        // 返回健康状态
        if (isHealthy) {
            builder.up().withDetails(details);
        } else {
            builder.down().withDetails(details);
        }
    }

    /**
     * 检查Redis连接
     * @param details details
     */
    private void checkRedisConnection(Map<String, Object> details) {
        long startTime = System.currentTimeMillis();

        // 执行简单的读写测试
        String testValue = String.valueOf(System.currentTimeMillis());
        stringRedisTemplate.opsForValue().set(HEALTH_CHECK_KEY, testValue);
        String readValue = stringRedisTemplate.opsForValue().get(HEALTH_CHECK_KEY);

        long latency = System.currentTimeMillis() - startTime;

        if (testValue.equals(readValue)) {
            Map<String, Object> redisInfo = new LinkedHashMap<>();
            redisInfo.put("status", "UP");
            redisInfo.put("latency", latency + "ms");

            // 获取Redis连接信息
            RedisConnectionFactory factory = stringRedisTemplate.getConnectionFactory();
            if (factory != null) {
                redisInfo.put("connection", factory.getClass().getSimpleName());
            }

            details.put("redis", redisInfo);
        } else {
            throw new RuntimeException("Redis读写测试失败");
        }
    }

    /**
     * 检查数据库连接
     * @param details details
     */
    private void checkDatabaseConnection(Map<String, Object> details) {
        long startTime = System.currentTimeMillis();

        try (Connection connection = dataSource.getConnection()) {
            boolean isValid = connection.isValid(5);
            long latency = System.currentTimeMillis() - startTime;

            if (isValid) {
                Map<String, Object> dbInfo = new LinkedHashMap<>();
                dbInfo.put("status", "UP");
                dbInfo.put("latency", latency + "ms");
                dbInfo.put("database", connection.getMetaData().getDatabaseProductName());
                dbInfo.put("version", connection.getMetaData().getDatabaseProductVersion());
                details.put("database", dbInfo);
            } else {
                throw new RuntimeException("数据库连接无效");
            }
        } catch (Exception e) {
            throw new RuntimeException("数据库连接失败: " + e.getMessage());
        }
    }

    /**
     * 添加服务配置信息
     * @param details details
     */
    private void addServiceInfo(Map<String, Object> details) {
        Map<String, Object> serviceInfo = new LinkedHashMap<>();
        serviceInfo.put("protocols", authServerProperties.resolveEnabledProtocols());
        serviceInfo.put("tokenExpire", authServerProperties.getExpire() + "s");
        serviceInfo.put("refreshTokenExpire", authServerProperties.getRefreshExpire() + "s");
        serviceInfo.put("tokenManagement", authServerProperties.getTokenManagement());
        serviceInfo.put("onlineMode", authServerProperties.getOnline().name());
        serviceInfo.put("encryptionEnabled", authServerProperties.getEncryption() != null);
        serviceInfo.put("akskCheckEnabled", authServerProperties.isOpenCheckAkSk());
        details.put("service", serviceInfo);
    }
}