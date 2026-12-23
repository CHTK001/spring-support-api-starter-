package com.chua.starter.account.manage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.account.common.ApiErrorCode;
import com.chua.starter.account.common.ApiException;
import com.chua.starter.account.manage.mapper.SysAccountAppKeyMapper;
import com.chua.starter.account.manage.cache.AccountAppKeyCache;
import com.chua.starter.account.manage.event.CredentialRealtimeService;
import com.chua.starter.account.manage.security.AccountSecretCodec;
import com.chua.starter.account.manage.service.SysAccountAppKeyService;
import com.chua.starter.account.manage.store.SysAccountAppKey;
import com.chua.starter.account.support.AccountUserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 账号模块外部访问密钥服务实现。
 *
 * @author CH
 * @since 4.0.0.52
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysAccountAppKeyServiceImpl implements SysAccountAppKeyService {

    /**
     * 访问 Key 前缀
     */
    private static final String APP_KEY_PREFIX = "ak_";

    /**
     * 访问 Secret 前缀
     */
    private static final String SECRET_PREFIX = "sk_";

    /**
     * 凭据用途：项目 key（调业务接口）
     */
    private static final String PURPOSE_PROJECT = "PROJECT";

    /**
     * 凭据用途：AI key（调模型网关）
     */
    private static final String PURPOSE_AI = "AI";

    /**
     * 随机源
     */
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * 访问 Secret 随机长度（Base64URL 无填充）
     */
    private static final int SECRET_TOKEN_LENGTH = 24;

    /**
     * 访问 Key 随机长度（Base64URL 无填充）
     */
    private static final int APP_KEY_LENGTH = 12;

    /**
     * 密钥映射器
     */
    private final SysAccountAppKeyMapper appKeyMapper;

    /**
     * 敏感值编解码器
     */
    private final AccountSecretCodec secretCodec;

    /**
     * 读缓存（认证行 + 管理面列表）
     */
    private final AccountAppKeyCache appKeyCache;

    /**
     * 凭据实时推送（变更广播 + 统计，事务提交后触发）
     */
    private final CredentialRealtimeService credentialRealtime;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<SysAccountAppKey> list(String keyword) {
        String owner = AccountUserContext.currentUserId();
        return appKeyCache.getList(owner, keyword, () -> loadList(keyword));
    }

    /**
     * 回表加载列表（已掩码），仅供缓存未命中时调用。
     *
     * @param keyword 关键词
     * @return 已掩码的密钥列表
     */
    private List<SysAccountAppKey> loadList(String keyword) {
        LambdaQueryWrapper<SysAccountAppKey> wrapper = Wrappers.lambdaQuery();
        if (StringUtils.isNotBlank(keyword)) {
            String like = keyword.trim();
            wrapper.and(w -> w.like(SysAccountAppKey::getName, like)
                    .or().like(SysAccountAppKey::getAppKey, like));
        }
        applyOwnership(wrapper);
        wrapper.orderByDesc(SysAccountAppKey::getUpdatedAt).orderByDesc(SysAccountAppKey::getCreatedAt);
        List<SysAccountAppKey> keys = appKeyMapper.selectList(wrapper);
        keys.forEach(this::mask);
        return keys;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysAccountAppKey create(SysAccountAppKey input) {
        if (input == null) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, "密钥内容不能为空");
        }
        String name = requireMaxLength(requireText(input.getName(), "密钥名称"), 128, "密钥名称");
        String plainSecret = randomToken(SECRET_PREFIX, SECRET_TOKEN_LENGTH);
        long now = System.currentTimeMillis();
        SysAccountAppKey key = new SysAccountAppKey();
        key.setAppKeyId(UUID.randomUUID().toString().replace("-", ""));
        key.setName(name);
        key.setAppKey(nextAppKey());
        key.setSecret(secretCodec.encrypt(plainSecret));
        key.setOwner(resolveOwner(input.getOwner()));
        key.setStatus(input.getStatus() == null ? 1 : input.getStatus());
        key.setExpireAt(input.getExpireAt());
        key.setIpWhitelist(requireMaxLength(trimToNull(input.getIpWhitelist()), 512, "IP 白名单"));
        key.setRemark(requireMaxLength(trimToNull(input.getRemark()), 512, "备注"));
        // OAuth 客户端三字段：AppKey 作为 OAuth 客户端时使用，创建时必须落库，
        // 否则前端表单填了也会被静默丢弃（与 update 同口径）。
        key.setScope(requireMaxLength(trimToNull(input.getScope()), 512, "OAuth 授权范围"));
        key.setGrantTypes(requireMaxLength(trimToNull(input.getGrantTypes()), 512, "OAuth 授权类型"));
        key.setRedirectUris(requireMaxLength(trimToNull(input.getRedirectUris()), 512, "OAuth 回调地址"));
        // 凭据用途：PROJECT（默认）/ AI；AI 必须带模型网关 baseUrl。这里只保存凭据本身，
        // 不探测上游模型 / 余额 / 价格。
        String purpose = normalizePurpose(input.getPurpose());
        key.setPurpose(purpose);
        key.setBaseUrl(normalizeBaseUrl(input.getBaseUrl(), purpose));
        // 调用上限：0 或未填表示不限制；已用次数从 0 开始
        key.setCallLimit(normalizeCallLimit(input.getCallLimit()));
        key.setCallCount(0L);
        key.setDeleted(0);
        key.setCreatedAt(now);
        key.setUpdatedAt(now);
        appKeyMapper.insert(key);
        appKeyCache.clear();
        log.info("[account] 新增访问密钥: id={}, appKey={}, owner={}",
                key.getAppKeyId(), key.getAppKey(), key.getOwner());
        mask(key);
        key.setPlainSecret(plainSecret);
        credentialRealtime.publishChangedAfterCommit("create");
        return key;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysAccountAppKey update(SysAccountAppKey input) {
        if (input == null || StringUtils.isBlank(input.getAppKeyId())) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, "密钥标识不能为空");
        }
        SysAccountAppKey existing = requireKey(input.getAppKeyId());
        assertWritable(existing);
        existing.setName(requireMaxLength(requireText(input.getName(), "密钥名称"), 128, "密钥名称"));
        existing.setStatus(input.getStatus() == null ? existing.getStatus() : input.getStatus());
        existing.setExpireAt(input.getExpireAt());
        existing.setIpWhitelist(requireMaxLength(trimToNull(input.getIpWhitelist()), 512, "IP 白名单"));
        existing.setRemark(requireMaxLength(trimToNull(input.getRemark()), 512, "备注"));
        // OAuth 客户端三字段与 create 同口径：显式传值才覆盖（null 表示本次不改）
        if (input.getScope() != null) {
            existing.setScope(requireMaxLength(trimToNull(input.getScope()), 512, "OAuth 授权范围"));
        }
        if (input.getGrantTypes() != null) {
            existing.setGrantTypes(requireMaxLength(trimToNull(input.getGrantTypes()), 512, "OAuth 授权类型"));
        }
        if (input.getRedirectUris() != null) {
            existing.setRedirectUris(requireMaxLength(trimToNull(input.getRedirectUris()), 512, "OAuth 回调地址"));
        }
        // 凭据用途与 AI baseUrl：null = 本次不改；显式传值才覆盖（空串清空 baseUrl，用途不能清空）
        if (input.getPurpose() != null) {
            existing.setPurpose(normalizePurpose(input.getPurpose()));
        }
        if (input.getBaseUrl() != null) {
            existing.setBaseUrl(normalizeBaseUrl(input.getBaseUrl(), existing.getPurpose()));
        }
        if (PURPOSE_AI.equals(normalizePurpose(existing.getPurpose()))) {
            // 切到 / 保持 AI 用途时必须已有 baseUrl，否则凭据落不出一条可用的 AI key
            normalizeBaseUrl(existing.getBaseUrl(), PURPOSE_AI);
        }
        // 调用上限：null 表示本次不改；显式传值才覆盖
        if (input.getCallLimit() != null) {
            existing.setCallLimit(normalizeCallLimit(input.getCallLimit()));
        }
        existing.setUpdatedAt(System.currentTimeMillis());
        appKeyMapper.updateById(existing);
        appKeyCache.clear();
        log.info("[account] 更新访问密钥: id={}", existing.getAppKeyId());
        credentialRealtime.publishChangedAfterCommit("update");
        return mask(existing);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysAccountAppKey rotate(String appKeyId) {
        SysAccountAppKey existing = requireKey(appKeyId);
        assertWritable(existing);
        String plainSecret = randomToken(SECRET_PREFIX, SECRET_TOKEN_LENGTH);
        existing.setSecret(secretCodec.encrypt(plainSecret));
        existing.setUpdatedAt(System.currentTimeMillis());
        appKeyMapper.updateById(existing);
        appKeyCache.clear();
        log.info("[account] 轮换访问密钥: id={}", existing.getAppKeyId());
        mask(existing);
        existing.setPlainSecret(plainSecret);
        credentialRealtime.publishChangedAfterCommit("rotate");
        return existing;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String appKeyId) {
        SysAccountAppKey existing = requireKey(appKeyId);
        assertWritable(existing);
        int rows = appKeyMapper.deleteById(appKeyId);
        appKeyCache.clear();
        log.info("[account] 删除访问密钥: id={}, rows={}", appKeyId, rows);
        if (rows > 0) {
            credentialRealtime.publishChangedAfterCommit("delete");
        }
        return rows > 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean authenticate(String appKey, String secret, String remoteIp) {
        if (StringUtils.isBlank(appKey) || StringUtils.isBlank(secret)) {
            return false;
        }
        SysAccountAppKey key = getByAppKey(appKey);
        if (!isUsable(key, remoteIp)) {
            return false;
        }
        String expected = revealSecret(key);
        if (expected == null || !MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), secret.getBytes(StandardCharsets.UTF_8))) {
            return false;
        }
        // 调用上限：计数以库内真实值为准（缓存里的 callCount 可能是旧的），
        // 判定通过后再原子累加；上限 0 表示不限制。
        long now = System.currentTimeMillis();
        SysAccountAppKey fresh = appKeyMapper.selectById(key.getAppKeyId());
        long used = fresh == null || fresh.getCallCount() == null ? 0L : fresh.getCallCount();
        long limit = (fresh != null && fresh.getCallLimit() != null)
                ? fresh.getCallLimit()
                : (key.getCallLimit() == null ? 0L : key.getCallLimit());
        if (limit > 0L && used >= limit) {
            log.warn("[account] 访问密钥已达调用上限: appKey={}, used={}, limit={}",
                    key.getAppKey(), used, limit);
            return false;
        }
        long after = bumpCallCount(key.getAppKeyId(), now);
        if (limit > 0L && after > limit) {
            // 并发下可能多个请求同时通过上面的判定，这里用累加后的真实值兜底
            log.warn("[account] 访问密钥超出调用上限: appKey={}, used={}, limit={}",
                    key.getAppKey(), after, limit);
            return false;
        }
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SysAccountAppKey getByAppKey(String appKey) {
        if (StringUtils.isBlank(appKey)) {
            return null;
        }
        return appKeyCache.get(appKey.trim(), this::findByAppKey);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SysAccountAppKey getById(String appKeyId) {
        if (StringUtils.isBlank(appKeyId)) {
            return null;
        }
        return appKeyMapper.selectById(appKeyId.trim());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean consume(String appKey, String remoteIp) {
        if (StringUtils.isBlank(appKey)) {
            return false;
        }
        SysAccountAppKey key = getByAppKey(appKey);
        if (!isUsable(key, remoteIp)) {
            return false;
        }
        long now = System.currentTimeMillis();
        SysAccountAppKey fresh = appKeyMapper.selectById(key.getAppKeyId());
        long used = fresh == null || fresh.getCallCount() == null ? 0L : fresh.getCallCount();
        long limit = (fresh != null && fresh.getCallLimit() != null)
                ? fresh.getCallLimit()
                : (key.getCallLimit() == null ? 0L : key.getCallLimit());
        if (limit > 0L && used >= limit) {
            log.warn("[account] 访问密钥已达调用上限: appKey={}, used={}, limit={}",
                    key.getAppKey(), used, limit);
            return false;
        }
        long after = bumpCallCount(key.getAppKeyId(), now);
        if (limit > 0L && after > limit) {
            log.warn("[account] 访问密钥超出调用上限: appKey={}, used={}, limit={}",
                    key.getAppKey(), after, limit);
            return false;
        }
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isUsable(SysAccountAppKey key, String remoteIp) {
        if (key == null || !Integer.valueOf(1).equals(key.getStatus())) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (key.getExpireAt() != null && key.getExpireAt() > 0 && key.getExpireAt() <= now) {
            log.warn("[account] 访问密钥已过期: appKey={}", key.getAppKey());
            return false;
        }
        if (!ipAllowed(key.getIpWhitelist(), remoteIp)) {
            log.warn("[account] 访问密钥 IP 不在白名单: appKey={}, ip={}", key.getAppKey(), remoteIp);
            return false;
        }
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String revealSecret(SysAccountAppKey key) {
        return key == null ? null : secretCodec.decrypt(key.getSecret());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void touch(String appKey) {
        if (StringUtils.isBlank(appKey)) {
            return;
        }
        SysAccountAppKey touch = new SysAccountAppKey();
        touch.setLastUsedAt(System.currentTimeMillis());
        appKeyMapper.update(touch, Wrappers.<SysAccountAppKey>lambdaUpdate()
                .eq(SysAccountAppKey::getAppKey, appKey.trim()));
    }

    /**
     * 原子累加已用调用次数。
     *
     * <p>用 {@code call_count = call_count + 1} 的条件更新，避免「先读后写」在并发下丢计；
     * 同时回写最近使用时间（合并成一条 UPDATE，少一次往返）。</p>
     *
     * @param appKeyId 密钥标识
     * @param now      当前时间（毫秒）
     * @return 累加后的已用次数（按库内真实值重读）
     */
    private long bumpCallCount(String appKeyId, long now) {
        appKeyMapper.update(null, Wrappers.<SysAccountAppKey>lambdaUpdate()
                .setSql("sys_account_app_key_call_count = sys_account_app_key_call_count + 1")
                .set(SysAccountAppKey::getLastUsedAt, now)
                .eq(SysAccountAppKey::getAppKeyId, appKeyId));
        SysAccountAppKey fresh = appKeyMapper.selectById(appKeyId);
        long used = fresh == null || fresh.getCallCount() == null ? 0L : fresh.getCallCount();
        appKeyCache.clear();
        return used;
    }

    /**
     * 调用上限归一：null / 负数一律按 0（不限制）处理。
     *
     * @param value 入参上限
     * @return 归一后的上限
     */
    private static Long normalizeCallLimit(Long value) {
        if (value == null || value < 0L) {
            return 0L;
        }
        return value;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysAccountAppKey resetCallCount(String appKeyId) {
        SysAccountAppKey existing = requireKey(appKeyId);
        assertWritable(existing);
        SysAccountAppKey patch = new SysAccountAppKey();
        patch.setAppKeyId(appKeyId);
        patch.setCallCount(0L);
        patch.setUpdatedAt(System.currentTimeMillis());
        appKeyMapper.updateById(patch);
        appKeyCache.clear();
        log.info("[account] 重置访问密钥调用次数: id={}, 原已用={}", appKeyId, existing.getCallCount());
        credentialRealtime.publishChangedAfterCommit("reset");
        return mask(requireKey(appKeyId));
    }

    /**
     * 按 appKey 取认证行（仅回表用；缓存命中在 {@code authenticate} 内完成）。
     *
     * @param appKey 访问 Key
     * @return 认证行；不存在返回 {@code null}
     */
    private SysAccountAppKey findByAppKey(String appKey) {
        return appKeyMapper.selectOne(Wrappers.<SysAccountAppKey>lambdaQuery()
                .eq(SysAccountAppKey::getAppKey, appKey)
                .last("limit 1"));
    }

    /**
     * 按标识取密钥，不存在时抛 404。
     *
     * @param appKeyId 密钥标识
     * @return 密钥（敏感字段未清空）
     */
    private SysAccountAppKey requireKey(String appKeyId) {
        if (StringUtils.isBlank(appKeyId)) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, "密钥标识不能为空");
        }
        SysAccountAppKey key = appKeyMapper.selectById(appKeyId);
        if (key == null) {
            throw new ApiException(ApiErrorCode.NOT_FOUND, "密钥不存在: " + appKeyId);
        }
        return key;
    }

    /**
     * 限制当前用户只能改自己创建的密钥；部署级密钥所有人可改。
     *
     * @param key 密钥
     */
    private void assertWritable(SysAccountAppKey key) {
        String owner = key.getOwner();
        if (StringUtils.isBlank(owner)) {
            return;
        }
        if (!owner.equals(AccountUserContext.currentUserId())) {
            throw new ApiException(ApiErrorCode.FORBIDDEN, "无权操作该密钥");
        }
    }

    /**
     * 归属隔离：个人密钥只对本人可见，部署级密钥所有人可见。
     *
     * @param wrapper 查询条件
     */
    private void applyOwnership(LambdaQueryWrapper<SysAccountAppKey> wrapper) {
        String currentUserId = AccountUserContext.currentUserId();
        if (StringUtils.isBlank(currentUserId)) {
            wrapper.isNull(SysAccountAppKey::getOwner);
            return;
        }
        wrapper.and(w -> w.isNull(SysAccountAppKey::getOwner)
                .or().eq(SysAccountAppKey::getOwner, currentUserId));
    }

    /**
     * 解析归属：显式指定必须等于当前登录用户，否则拒绝；未指定时归属当前登录用户；
     * 未登录（部署级调用）时显式归属按值保留、缺省为共享。
     *
     * <p>不能把显式归属原样落库：列表（{@code applyOwnership}）与写操作（{@code assertWritable}）
     * 都按「owner 等于当前登录用户标识」判定归属，手填一个与当前用户标识不一致的 owner
     * （例如用用户名 {@code admin} 而不是数字 userId）会让密钥创建成功后立刻从列表里消失、
     * 也删不掉。</p>
     *
     * @param requested 请求体中的归属
     * @return 最终归属
     */
    private String resolveOwner(String requested) {
        String owner = trimToNull(requested);
        String currentUserId = AccountUserContext.currentUserId();
        if (StringUtils.isBlank(currentUserId)) {
            return owner;
        }
        if (owner != null && !owner.equals(currentUserId)) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM,
                    "归属只能为当前登录用户，不能指定其他用户");
        }
        return currentUserId;
    }

    /**
     * 生成不重复的访问 Key。
     *
     * @return 访问 Key
     */
    private String nextAppKey() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String candidate = randomToken(APP_KEY_PREFIX, APP_KEY_LENGTH);
            if (appKeyMapper.selectCount(Wrappers.<SysAccountAppKey>lambdaQuery()
                    .eq(SysAccountAppKey::getAppKey, candidate)) == 0) {
                return candidate;
            }
        }
        throw new ApiException(ApiErrorCode.INTERNAL_ERROR, "生成访问 Key 失败，请重试");
    }

    /**
     * 生成随机令牌。
     *
     * @param prefix 前缀
     * @param bytes  随机字节数
     * @return 前缀 + Base64URL（无填充）
     */
    private String randomToken(String prefix, int bytes) {
        byte[] buffer = new byte[bytes];
        RANDOM.nextBytes(buffer);
        return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
    }

    /**
     * 校验 IP 白名单。
     *
     * @param whitelist 逗号分隔，支持 {@code *} 与 {@code 192.168.*} 前缀
     * @param remoteIp  调用方 IP
     * @return true 表示允许
     */
    private boolean ipAllowed(String whitelist, String remoteIp) {
        if (StringUtils.isBlank(whitelist)) {
            return true;
        }
        if (StringUtils.isBlank(remoteIp)) {
            return false;
        }
        for (String entry : whitelist.split(",")) {
            String pattern = entry.trim();
            if (pattern.isEmpty()) {
                continue;
            }
            if ("*".equals(pattern) || pattern.equalsIgnoreCase(remoteIp)) {
                return true;
            }
            if (pattern.endsWith("*") && remoteIp.startsWith(pattern.substring(0, pattern.length() - 1))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 清空密文，避免接口回显。
     *
     * @param key 密钥
     * @return 同一实例
     */
    private SysAccountAppKey mask(SysAccountAppKey key) {
        if (key == null) {
            return null;
        }
        key.setSecret(null);
        return key;
    }

    /**
     * 归一凭据用途：空值按 {@code PROJECT}，只接受 {@code PROJECT} / {@code AI}。
     *
     * @param raw 原始用途
     * @return 归一大写用途
     */
    private String normalizePurpose(String raw) {
        if (StringUtils.isBlank(raw)) {
            return PURPOSE_PROJECT;
        }
        String value = raw.trim().toUpperCase(Locale.ROOT);
        if (!PURPOSE_PROJECT.equals(value) && !PURPOSE_AI.equals(value)) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, "凭据类型只支持 PROJECT / AI");
        }
        return value;
    }

    /**
     * 归一 AI key 的模型网关地址。
     *
     * <p>项目 key 恒为 {@code null}；AI key 必须给出 http(s) 地址。这里只做存储与格式校验，
     * 不探测上游（模型 / 余额 / 价格由调用方按需自行查询）。</p>
     *
     * @param raw     原始地址
     * @param purpose 凭据用途
     * @return 归一后的地址（项目 key 为 {@code null}）
     */
    private String normalizeBaseUrl(String raw, String purpose) {
        String value = requireMaxLength(trimToNull(raw), 512, "baseUrl");
        if (!PURPOSE_AI.equals(purpose)) {
            return null;
        }
        if (value == null) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, "AI 类型凭据必须填写 baseUrl");
        }
        String lower = value.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, "baseUrl 必须是 http:// 或 https:// 地址");
        }
        return value;
    }

    /**
     * 最大长度校验。
     *
     * @param value 值
     * @param max   上限
     * @param label 字段名
     * @return 原值
     */
    private static String requireMaxLength(String value, int max, String label) {
        if (value != null && value.length() > max) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, label + "长度不能超过 " + max);
        }
        return value;
    }

    /**
     * 必填文本。
     *
     * @param value 值
     * @param label 字段名
     * @return 去空白后的值
     */
    private String requireText(String value, String label) {
        String text = trimToNull(value);
        if (text == null) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, label + "不能为空");
        }
        return text;
    }

    /**
     * 去空白并转 {@code null}。
     *
     * @param value 值
     * @return 结果
     */
    private String trimToNull(String value) {
        return StringUtils.isBlank(value) ? null : value.trim();
    }
}
