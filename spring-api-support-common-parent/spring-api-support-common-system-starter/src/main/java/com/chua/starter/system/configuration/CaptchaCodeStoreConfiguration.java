package com.chua.starter.system.configuration;

import com.chua.captcha.verify.CaptchaCodeStore;
import com.chua.captcha.verify.MemoryCaptchaCodeStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Duration;

/**
 * 图形验证码答案存储装配。
 *
 * <p>有 Redis 就用 Redis（多实例部署下签发与校验必须落在同一份存储上），
 * 没有就回落进程内实现（单实例仍可用）。键前缀 {@code captcha:code:}，
 * 值沿用宿主 Redis 序列化器（与既有登录态一致的写法）。</p>
 *
 * @author CH
 * @since 4.0.0
 */
@Configuration(proxyBeanMethods = false)
public class CaptchaCodeStoreConfiguration {

    private static final Logger log = LoggerFactory.getLogger(CaptchaCodeStoreConfiguration.class);

    /**
     * 图形验证码答案存储。
     *
     * @param redisTemplateProvider 宿主的 RedisTemplate（可能不存在）
     * @return 存储实现
     */
    @Bean
    @ConditionalOnMissingBean(CaptchaCodeStore.class)
    public CaptchaCodeStore captchaCodeStore(ObjectProvider<RedisTemplate> redisTemplateProvider) {
        RedisTemplate<?, ?> template = redisTemplateProvider.getIfAvailable();
        if (template == null) {
            log.info("[验证码] 无 RedisTemplate，图形验证码答案使用进程内存储（仅适合单实例）");
            return new MemoryCaptchaCodeStore();
        }
        log.info("[验证码] 图形验证码答案使用 Redis 存储");
        return new RedisCaptchaCodeStore(template);
    }

    /**
     * 基于 Redis 的答案存储。
     */
    static class RedisCaptchaCodeStore implements CaptchaCodeStore {

        /** 键前缀 */
        private static final String PREFIX = "captcha:code:";

        private final RedisTemplate template;

        RedisCaptchaCodeStore(RedisTemplate<?, ?> template) {
            this.template = template;
        }

        @Override
        @SuppressWarnings("unchecked")
        public void save(String key, String code, long ttlMillis) {
            if (key == null || key.isEmpty() || code == null) {
                return;
            }
            if (ttlMillis > 0) {
                template.opsForValue().set(PREFIX + key, code, Duration.ofMillis(ttlMillis));
            } else {
                template.opsForValue().set(PREFIX + key, code);
            }
        }

        @Override
        public String get(String key) {
            if (key == null) {
                return null;
            }
            Object value = template.opsForValue().get(PREFIX + key);
            return value == null ? null : value.toString();
        }

        @Override
        public void remove(String key) {
            if (key != null) {
                template.delete(PREFIX + key);
            }
        }
    }
}
