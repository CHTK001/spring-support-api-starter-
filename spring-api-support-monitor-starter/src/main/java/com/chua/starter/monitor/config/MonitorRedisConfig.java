// [P3C A20 豁免] A20/A30/A31: 含日志/界面/SQL 字符串字面量等非业务魔法值场景，豁免。
package com.chua.starter.monitor.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisSentinelConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;

/**
 * 监控 H2 模式下的 Mock Redis 配置
 *
 * <p>仅在 h2 profile（本地内存库开发模式，无真实 Redis 可用）下生效，
 * 用一个永远返回 null 连接的假工厂满足 RedisTemplate 的装配。
 * 真实部署模式（mysql 等）必须走 Spring Boot 按 spring.data.redis.* 自动装配的
 * 真连接工厂，否则健康检查与缓存层拿到 null 连接会统一 NPE（health DOWN）。
 *
 * @author CH
 * @since 4.0.0
 */
@Profile("h2")
@Configuration
public class MonitorRedisConfig {

    /**
     * 创建 Mock redisconnection工厂
     *
     * @return RedisConnectionFactory 实例
     */
    @Bean
    public RedisConnectionFactory redisConnectionFactory() {
        return new LettuceConnectionFactory("127.0.0.1", 16380) {
            @Override
            public RedisConnection getConnection() {
                return null;
            }
        };
    }

    /**
     * 创建 Mock redistemplate
     *
     * @param connectionFactory Redis 连接工厂
     * @return RedisTemplate 实例
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        return template;
    }}