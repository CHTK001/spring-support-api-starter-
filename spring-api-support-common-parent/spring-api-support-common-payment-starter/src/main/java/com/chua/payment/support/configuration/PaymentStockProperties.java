package com.chua.payment.support.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 库存业务配置（并发锁与幂等）。
 *
 * <pre>{@code
 * plugin:
 *   payment:
 *     stock:
 *       lock:
 *         type: object        # LockProvider SPI：object / redis ...
 *         wait-millis: 3000
 *       idempotent:
 *         enabled: true
 *         type: kv            # kv（KvEngine CAS + TTL）/ lock（LockProvider + KV 状态）/ memory
 *         ttl-seconds: 600
 *         key-prefix: payment:stock:idempotent
 * }</pre>
 *
 * @author CH
 * @since 4.0.0.51
 */
@ConfigurationProperties(prefix = "plugin.payment.stock")
public class PaymentStockProperties {

    /**
     * 锁配置
     */
    private Lock lock = new Lock();

    /**
     * 幂等配置
     */
    private Idempotent idempotent = new Idempotent();

    public Lock getLock() {
        return lock;
    }

    public void setLock(Lock lock) {
        this.lock = lock == null ? new Lock() : lock;
    }

    public Idempotent getIdempotent() {
        return idempotent;
    }

    public void setIdempotent(Idempotent idempotent) {
        this.idempotent = idempotent == null ? new Idempotent() : idempotent;
    }

    /**
     * 锁配置项。
     */
    public static class Lock {

        /**
         * 锁类型，对应 LockProvider SPI 名称；默认单机 object 锁
         */
        private String type = "object";

        /**
         * 获取锁的最长等待时间（毫秒）
         */
        private int waitMillis = 3000;

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public int getWaitMillis() {
            return waitMillis;
        }

        public void setWaitMillis(int waitMillis) {
            this.waitMillis = waitMillis;
        }
    }

    /**
     * 幂等配置项。
     */
    public static class Idempotent {

        /**
         * 是否启用幂等
         */
        private boolean enabled = true;

        /**
         * 提供者类型：kv（复用 KvEngine）/ memory
         */
        private String type = "kv";

        /**
         * 幂等记录有效期（秒）
         */
        private long ttlSeconds = 600;

        /**
         * 幂等键前缀
         */
        private String keyPrefix = "payment:stock:idempotent";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public long getTtlSeconds() {
            return ttlSeconds;
        }

        public void setTtlSeconds(long ttlSeconds) {
            this.ttlSeconds = ttlSeconds;
        }

        public String getKeyPrefix() {
            return keyPrefix;
        }

        public void setKeyPrefix(String keyPrefix) {
            this.keyPrefix = keyPrefix;
        }
    }
}
