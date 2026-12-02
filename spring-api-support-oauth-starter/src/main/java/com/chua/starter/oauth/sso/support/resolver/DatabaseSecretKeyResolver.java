package com.chua.starter.oauth.sso.support.resolver;

import com.chua.common.support.spi.annotations.Extension;
import com.chua.common.support.spi.annotations.SpiDefault;
import com.chua.common.support.objects.annotation.AutoInject;
import com.chua.starter.account.manage.service.SysAccountAppKeyService;
import com.chua.starter.account.manage.store.SysAccountAppKey;
import com.chua.starter.oauth.sso.support.token.TokenBlacklistService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import com.chua.common.support.utils.StringUtils;

/**
 * 基于数据库的 密钥 解析器
 * <p>
 * 从 sys_app_键 表查询 SK，带缓存
 * </p>
 *
 * @since 2024/12/17
 * @author CH
 */
@Slf4j
@Extension("database")
@SpiDefault
public class DatabaseSecretKeyResolver implements SecretKeyResolver {

    /**
     * 状态_已启用
    */
    private static final int STATUS_ENABLED = 1;

    @AutoInject
    /**
     * SYSAPP密钥服务
    */
    private SysAccountAppKeyService sysAccountAppKeyService;

    @AutoInject
    /**
     * 令牌blacklist服务
    */
    private TokenBlacklistService tokenBlacklistService;

    @Override
    @Cacheable(value = "aksk:secret", key = "#accessKey", unless = "#result == null")
    /**
     * 获取密钥
     *
     * @param accessKey access键
     * @return 获取secret键的结果
     */
    public String getSecretKey(String accessKey) {
        if (StringUtils.isEmpty(accessKey)) {
            return null;
        }
        
        try {
 // 先尝试通过 app键 查询
            SysAccountAppKey appKey = sysAccountAppKeyService.getByAppKey(accessKey);
            if (appKey == null) {
                log.warn("AK不存在: ak={}", maskKey(accessKey));
                return null;
            }
            
            // 检查状态
            if (!Integer.valueOf(STATUS_ENABLED).equals(appKey.getStatus())) {
                log.warn("AK已禁用: ak={}", maskKey(accessKey));
                return null;
            }
            
            // 检查过期时间
            long now = System.currentTimeMillis();
            if (appKey.getExpireAt() != null && appKey.getExpireAt() > 0 && appKey.getExpireAt() <= now) {
                log.warn("AK已过期: ak={}, expireAt={}", maskKey(accessKey), appKey.getExpireAt());
                return null;
            }

            String userId = appKey.getOwner();
            if (StringUtils.isBlank(userId)
                    || tokenBlacklistService == null || tokenBlacklistService.isUserBlacklisted(userId)) {
                log.warn("AK关联用户在黑名单中或未绑定账号: ak={}, userId={}",
                        maskKey(accessKey), userId);
                return null;
            }
            
            return sysAccountAppKeyService.revealSecret(appKey);
        } catch (Exception e) {
            log.error("查询SK失败: ak={}", maskKey(accessKey), e);
            return null;
        }
    }
    
    /**
     * 脱敏密钥
     * @param key 键
     * @return mask键的结果
     */
    private String maskKey(String key) {
        if (key == null || key.length() < 8) {
            return "***";
        }
        return key.substring(0, 4) + "..." + key.substring(key.length() - 4);
    }
}
