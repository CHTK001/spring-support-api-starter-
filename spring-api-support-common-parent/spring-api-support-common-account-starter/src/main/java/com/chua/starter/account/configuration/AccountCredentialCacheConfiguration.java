package com.chua.starter.account.configuration;

import com.chua.starter.account.manage.cache.AccountAkSkCache;
import com.chua.starter.account.manage.cache.AccountAppKeyCache;
import com.chua.starter.account.manage.security.AkSkNonceStore;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheResolver;
import org.springframework.context.annotation.Bean;

/**
 * 账号凭据读缓存与 AK/SK 防重放存储的自足装配。
 *
 * <p>只提供具名缓存解析器，不额外注册宿主的缓存管理器。</p>
 *
 * @author CH
 */
@AutoConfiguration
@EnableCaching
@ConditionalOnClass(CacheResolver.class)
public class AccountCredentialCacheConfiguration {

    /**
     * 创建 AppKey 读缓存。
     *
     * @return AppKey 缓存
     */
    @Bean(AccountAppKeyCache.RESOLVER)
    public AccountAppKeyCache accountAppKeyCache() {
        return new AccountAppKeyCache();
    }

    /**
     * 创建 AK/SK 读缓存。
     *
     * @return AK/SK 缓存
     */
    @Bean(AccountAkSkCache.RESOLVER)
    public AccountAkSkCache accountAkSkCache() {
        return new AccountAkSkCache();
    }

    /**
     * 创建默认进程内 nonce 防重放存储。
     *
     * @return nonce 存储
     */
    @Bean
    public AkSkNonceStore akSkNonceStore() {
        return new AkSkNonceStore();
    }
}
