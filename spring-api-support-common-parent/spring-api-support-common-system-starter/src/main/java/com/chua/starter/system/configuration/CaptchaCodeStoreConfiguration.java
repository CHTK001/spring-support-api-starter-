package com.chua.starter.system.configuration;

import com.chua.captcha.verify.CaptchaCodeStore;
import com.chua.captcha.verify.MemoryCaptchaCodeStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

/**
 * 图形验证码答案存储装配（system 宿主）。
 *
 * <p>图形验证码是「签发在 A 请求、校验在 B 请求」的一次性答案，多实例部署时必须落在共享存储上，
 * 否则另一台实例取不到答案会一律判过期。本宿主优先用 Redis（键前缀 {@code captcha:code:}），
 * 没有 Redis 时回落进程内实现。</p>
 *
 * <p>作为自动配置注册（而不是靠宿主扫描本包），保证换宿主后答案存储不会悄悄退回内存。</p>
 *
 * @author CH
 * @since 4.0.0
 */
@Configuration(proxyBeanMethods = false)
@AutoConfigureBefore(name = "com.chua.starter.common.support.configuration.LoginVerificationConfiguration")
public class CaptchaCodeStoreConfiguration {

    private static final Logger log = LoggerFactory.getLogger(CaptchaCodeStoreConfiguration.class);

    /**
     * 图形验证码答案存储。
     *
     * @param redisTemplateProvider 宿主 RedisTemplate（可能尚未创建或不存在）
     * @return 存储实现
     */
    @Bean
    @ConditionalOnMissingBean(CaptchaCodeStore.class)
    public CaptchaCodeStore captchaCodeStore(ObjectProvider<RedisTemplate> redisTemplateProvider,
                                             ObjectProvider<StringRedisTemplate> stringRedisTemplateProvider,
                                             ObjectProvider<RedisConnectionFactory> connectionFactoryProvider) {
        log.info("[验证码] 图形验证码答案优先使用 Redis 存储（无 Redis 时回落进程内）");
        return new RedisFirstCaptchaCodeStore(redisTemplateProvider, stringRedisTemplateProvider, connectionFactoryProvider);
    }

    /**
     * 先 Redis 后内存的答案存储。
     *
     * <p>优先用 {@link StringRedisTemplate}（键与值都是字符串，运维与排障可直接用 redis-cli 查看）；
     * 只有裸 {@link RedisTemplate} 时退回它。RedisTemplate 由其它自动配置创建，创建顺序不保证，
     * 因此每次操作时才解析；运行期确实没有 Redis 时用内存兜底，单实例仍可用。</p>
     */
    static class RedisFirstCaptchaCodeStore implements CaptchaCodeStore {

        /** 键前缀 */
        private static final String PREFIX = "captcha:code:";

        private final ObjectProvider<RedisTemplate> provider;

        private final ObjectProvider<StringRedisTemplate> stringProvider;

        private final ObjectProvider<RedisConnectionFactory> connectionFactoryProvider;

        private final MemoryCaptchaCodeStore fallback = new MemoryCaptchaCodeStore();

        /** 由连接工厂自建的字符串模板（宿主没有 StringRedisTemplate 时使用） */
        private volatile StringRedisTemplate derived;

        RedisFirstCaptchaCodeStore(ObjectProvider<RedisTemplate> provider,
                                   ObjectProvider<StringRedisTemplate> stringProvider,
                                   ObjectProvider<RedisConnectionFactory> connectionFactoryProvider) {
            this.provider = provider;
            this.stringProvider = stringProvider;
            this.connectionFactoryProvider = connectionFactoryProvider;
        }

        /**
         * 取字符串模板：宿主 Bean 优先，否则用连接工厂自建（保证键值是可读字符串）。
         *
         * @return 模板，拿不到 Redis 连接返回 null
         */
        private StringRedisTemplate strings() {
            StringRedisTemplate bean = stringProvider == null ? null : stringProvider.getIfAvailable();
            if (bean != null) {
                return bean;
            }
            StringRedisTemplate current = derived;
            if (current != null) {
                return current;
            }
            RedisConnectionFactory factory = connectionFactoryProvider == null
                    ? null : connectionFactoryProvider.getIfAvailable();
            if (factory == null) {
                return null;
            }
            synchronized (this) {
                if (derived == null) {
                    derived = new StringRedisTemplate(factory);
                    derived.afterPropertiesSet();
                }
                return derived;
            }
        }

        @Override
        public void save(String key, String code, long ttlMillis) {
            if (key == null || key.isEmpty() || code == null) {
                return;
            }
            StringRedisTemplate strings = strings();
            if (strings != null) {
                if (ttlMillis > 0) {
                    strings.opsForValue().set(PREFIX + key, code, Duration.ofMillis(ttlMillis));
                } else {
                    strings.opsForValue().set(PREFIX + key, code);
                }
                return;
            }
            RedisTemplate template = provider == null ? null : provider.getIfAvailable();
            if (template == null) {
                fallback.save(key, code, ttlMillis);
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
            StringRedisTemplate strings = strings();
            if (strings != null) {
                return strings.opsForValue().get(PREFIX + key);
            }
            RedisTemplate template = provider == null ? null : provider.getIfAvailable();
            if (template == null) {
                return fallback.get(key);
            }
            Object value = template.opsForValue().get(PREFIX + key);
            return value == null ? null : value.toString();
        }

        @Override
        public void remove(String key) {
            if (key == null) {
                return;
            }
            StringRedisTemplate strings = strings();
            if (strings != null) {
                strings.delete(PREFIX + key);
                return;
            }
            RedisTemplate template = provider == null ? null : provider.getIfAvailable();
            if (template == null) {
                fallback.remove(key);
                return;
            }
            template.delete(PREFIX + key);
        }
    }
}
