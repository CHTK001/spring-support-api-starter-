package com.chua.starter.system.configuration;

import com.chua.captcha.verify.CaptchaCodeStore;
import com.chua.captcha.verify.MemoryCaptchaCodeStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

/**
 * 图形验证码答案存储装配（system 宿主）。
 *
 * <p>图形验证码是「一个请求签发、另一个请求校验」的一次性答案，多实例部署时必须落在共享存储上，
 * 否则另一台实例取不到答案会一律判过期。本宿主优先用 Redis，没有 Redis 时回落进程内实现。</p>
 *
 * <p>只依赖 {@link StringRedisTemplate}：键值都是字符串，运维与排障可以直接用 redis-cli 查看；
 * 不用裸 {@code RedisTemplate} 是避免宿主多套序列化器把键写成二进制（同类容器里
 * {@code redisTemplate} 与 {@code stringRedisTemplate} 同时存在，按类型注入还会二义）。</p>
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
     * @param stringRedisTemplateProvider 宿主的字符串 Redis 模板（可能不存在）
     * @return 存储实现
     */
    @Bean
    @Primary
    public CaptchaCodeStore captchaCodeStore(ObjectProvider<StringRedisTemplate> stringRedisTemplateProvider) {
        log.info("[验证码] 图形验证码答案优先使用 Redis 存储（无 Redis 时回落进程内）");
        return new RedisFirstCaptchaCodeStore(stringRedisTemplateProvider);
    }

    /**
     * 先 Redis 后内存的答案存储。
     *
     * <p>模板由其它自动配置创建，创建顺序不保证，因此每次操作时才解析；
     * 运行期确实没有 Redis 时用内存兜底，单实例仍可用。</p>
     */
    static class RedisFirstCaptchaCodeStore implements CaptchaCodeStore {

        /** 键前缀 */
        private static final String PREFIX = "captcha:code:";

        private final ObjectProvider<StringRedisTemplate> provider;

        private final MemoryCaptchaCodeStore fallback = new MemoryCaptchaCodeStore();

        RedisFirstCaptchaCodeStore(ObjectProvider<StringRedisTemplate> provider) {
            this.provider = provider;
        }

        @Override
        public void save(String key, String code, long ttlMillis) {
            if (key == null || key.isEmpty() || code == null) {
                return;
            }
            StringRedisTemplate template = provider == null ? null : provider.getIfAvailable();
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
            StringRedisTemplate template = provider == null ? null : provider.getIfAvailable();
            return template == null ? fallback.get(key) : template.opsForValue().get(PREFIX + key);
        }

        @Override
        public void remove(String key) {
            if (key == null) {
                return;
            }
            StringRedisTemplate template = provider == null ? null : provider.getIfAvailable();
            if (template == null) {
                fallback.remove(key);
            } else {
                template.delete(PREFIX + key);
            }
        }
    }
}
