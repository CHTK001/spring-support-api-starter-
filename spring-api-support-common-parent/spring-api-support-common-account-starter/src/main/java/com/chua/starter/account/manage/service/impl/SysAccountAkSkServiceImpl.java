package com.chua.starter.account.manage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.concurrent.rate.RateLimiterFlow;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.account.common.ApiErrorCode;
import com.chua.starter.account.common.ApiException;
import com.chua.starter.account.manage.cache.AccountAkSkCache;
import com.chua.starter.account.manage.mapper.SysAccountAkSkMapper;
import com.chua.starter.account.manage.security.AccountSecretCodec;
import com.chua.starter.account.manage.security.AkSkNonceStore;
import com.chua.starter.account.manage.service.AkSkVerifyResult;
import com.chua.starter.account.manage.service.SysAccountAkSkService;
import com.chua.starter.account.manage.store.SysAccountAkSk;
import com.chua.starter.account.support.AccountUserContext;
import com.chua.starter.common.support.signature.AppRequestSignature;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.chua.starter.account.manage.event.CredentialRealtimeService;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/**
 * 外部 API AK/SK 签发与验签实现。
 *
 * <p>签名算法与 oauth 客户端共用 {@link AppRequestSignature}（oauth-app-v1）；
 * SK 只落密文、不回显。验签顺序：AK 台账 → 状态/过期/IP → 时间窗 →
 * 签名 → nonce 防重放。</p>
 *
 * @author CH
 * @since 4.0.0.60
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysAccountAkSkServiceImpl implements SysAccountAkSkService {

    /**
     * AccessKeyId 前缀。
     */
    private static final String AK_PREFIX = "ak_";

    /**
     * SecretAccessKey 前缀。
     */
    private static final String SK_PREFIX = "sk_";

    /**
     * AccessKeyId 随机字节数。
     */
    private static final int AK_LENGTH = 12;

    /**
     * SecretAccessKey 随机字节数。
     */
    private static final int SK_LENGTH = 24;

    /**
     * 允许的时钟偏差 / 未来时间上限（毫秒）。
     */
    private static final long WINDOW_MILLIS = 300_000L;

    /**
     * 最近使用时间写库节流（毫秒）。
     */
    private static final long LAST_USED_THROTTLE_MILLIS = 60_000L;

    /**
     * AK/SK 限流器名称前缀（按 AK 维度）
     */
    private static final String RATE_LIMITER_PREFIX = "account:aksk:";

    /**
     * 随机源。
     */
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SysAccountAkSkMapper akSkMapper;

    private final AccountSecretCodec secretCodec;

    private final AccountAkSkCache akSkCache;

    private final AkSkNonceStore nonceStore;

    /**
     * 凭据实时推送（变更广播 + 统计，事务提交后触发）
     */
    private final CredentialRealtimeService credentialRealtime;

    @Override
    public List<SysAccountAkSk> list(String keyword) {
        String owner = AccountUserContext.currentUserId();
        return akSkCache.getList(owner, keyword, () -> loadList(keyword));
    }

    /**
     * 回表加载列表（已掩码）。
     *
     * @param keyword 关键词
     * @return 列表
     */
    private List<SysAccountAkSk> loadList(String keyword) {
        LambdaQueryWrapper<SysAccountAkSk> wrapper = Wrappers.lambdaQuery();
        if (StringUtils.isNotBlank(keyword)) {
            String like = keyword.trim();
            wrapper.and(w -> w.like(SysAccountAkSk::getName, like)
                    .or().like(SysAccountAkSk::getAk, like));
        }
        applyOwnership(wrapper);
        wrapper.orderByDesc(SysAccountAkSk::getUpdatedAt).orderByDesc(SysAccountAkSk::getCreatedAt);
        List<SysAccountAkSk> rows = akSkMapper.selectList(wrapper);
        rows.forEach(this::mask);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysAccountAkSk create(SysAccountAkSk input) {
        if (input == null) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, "密钥内容不能为空");
        }
        String name = requireText(input.getName(), "密钥名称");
        requireMaxLength(name, 128, "密钥名称");
        String plainSk = randomToken(SK_PREFIX, SK_LENGTH);
        long now = System.currentTimeMillis();
        SysAccountAkSk row = new SysAccountAkSk();
        row.setAkSkId(UUID.randomUUID().toString().replace("-", ""));
        row.setName(name);
        row.setAk(nextAk());
        row.setSk(secretCodec.encrypt(plainSk));
        row.setOwner(resolveOwner(input.getOwner()));
        row.setStatus(input.getStatus() == null ? 1 : input.getStatus());
        row.setExpireAt(input.getExpireAt());
        row.setIpWhitelist(requireMaxLength(trimToNull(input.getIpWhitelist()), 512, "IP 白名单"));
        row.setIpBlacklist(requireMaxLength(trimToNull(input.getIpBlacklist()), 512, "IP 黑名单"));
        row.setRateLimit(normalizeRateLimit(input.getRateLimit()));
        row.setScopes(requireMaxLength(trimToNull(input.getScopes()), 512, "API 前缀"));
        row.setRemark(requireMaxLength(trimToNull(input.getRemark()), 512, "备注"));
        // 调用上限：0 或未填表示不限制；已用次数从 0 开始
        row.setCallLimit(normalizeCallLimit(input.getCallLimit()));
        row.setCallCount(0L);
        row.setDeleted(0);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        akSkMapper.insert(row);
        akSkCache.clear();
        RateLimiterFlow.remove(RATE_LIMITER_PREFIX + row.getAk());
        log.info("[account] 新增 AK/SK: id={}, ak={}, owner={}", row.getAkSkId(), row.getAk(), row.getOwner());
        mask(row);
        row.setPlainSk(plainSk);
        credentialRealtime.publishChangedAfterCommit("create");
        return row;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysAccountAkSk update(SysAccountAkSk input) {
        if (input == null || StringUtils.isBlank(input.getAkSkId())) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, "密钥标识不能为空");
        }
        SysAccountAkSk existing = requireRow(input.getAkSkId());
        assertWritable(existing);
        existing.setName(requireText(input.getName(), "密钥名称"));
        requireMaxLength(existing.getName(), 128, "密钥名称");
        existing.setStatus(input.getStatus() == null ? existing.getStatus() : input.getStatus());
        existing.setExpireAt(input.getExpireAt());
        // 清空（null/空串）必须真正落库：MyBatis-Plus updateById 默认忽略 null，这里统一写空串
        existing.setIpWhitelist(requireMaxLength(StringUtils.defaultString(input.getIpWhitelist(), "").trim(), 512, "IP 白名单"));
        existing.setIpBlacklist(requireMaxLength(StringUtils.defaultString(input.getIpBlacklist(), "").trim(), 512, "IP 黑名单"));
        if (input.getRateLimit() != null) {
            existing.setRateLimit(normalizeRateLimit(input.getRateLimit()));
        }
        existing.setScopes(requireMaxLength(trimToNull(input.getScopes()), 512, "API 前缀"));
        existing.setRemark(requireMaxLength(trimToNull(input.getRemark()), 512, "备注"));
        // 调用上限：null 表示本次不改；显式传值才覆盖
        if (input.getCallLimit() != null) {
            existing.setCallLimit(normalizeCallLimit(input.getCallLimit()));
        }
        existing.setUpdatedAt(System.currentTimeMillis());
        akSkMapper.updateById(existing);
        akSkCache.clear();
        RateLimiterFlow.remove(RATE_LIMITER_PREFIX + existing.getAk());
        log.info("[account] 更新 AK/SK: id={}", existing.getAkSkId());
        credentialRealtime.publishChangedAfterCommit("update");
        return mask(existing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysAccountAkSk rotate(String akSkId) {
        SysAccountAkSk existing = requireRow(akSkId);
        assertWritable(existing);
        String plainSk = randomToken(SK_PREFIX, SK_LENGTH);
        existing.setSk(secretCodec.encrypt(plainSk));
        existing.setUpdatedAt(System.currentTimeMillis());
        akSkMapper.updateById(existing);
        akSkCache.clear();
        RateLimiterFlow.remove(RATE_LIMITER_PREFIX + existing.getAk());
        log.info("[account] 轮换 AK/SK: id={}", existing.getAkSkId());
        mask(existing);
        existing.setPlainSk(plainSk);
        credentialRealtime.publishChangedAfterCommit("rotate");
        return existing;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(String akSkId) {
        SysAccountAkSk existing = requireRow(akSkId);
        assertWritable(existing);
        int rows = akSkMapper.deleteById(akSkId);
        akSkCache.clear();
        if (existing.getAk() != null) {
            RateLimiterFlow.remove(RATE_LIMITER_PREFIX + existing.getAk());
        }
        log.info("[account] 删除 AK/SK: id={}, rows={}", akSkId, rows);
        if (rows > 0) {
            credentialRealtime.publishChangedAfterCommit("delete");
        }
        return rows > 0;
    }

    @Override
    public AkSkVerifyResult verify(String ak, String method, String path, String query, String body,
                                   String time, String nonce, String signature, String remoteIp) {
        if (StringUtils.isBlank(ak) || StringUtils.isBlank(time)
                || StringUtils.isBlank(nonce) || StringUtils.isBlank(signature)) {
            return AkSkVerifyResult.fail("AK_SIGNATURE_MISSING", "缺少 AK/SK 签名头");
        }
        SysAccountAkSk row = akSkCache.get(ak.trim(), this::findByAk);
        if (row == null) {
            return AkSkVerifyResult.fail("AK_INVALID", "AccessKey 不存在");
        }
        if (!Integer.valueOf(1).equals(row.getStatus())) {
            return AkSkVerifyResult.fail("AK_DISABLED", "AccessKey 已停用");
        }
        long now = System.currentTimeMillis();
        if (row.getExpireAt() != null && row.getExpireAt() > 0 && row.getExpireAt() <= now) {
            return AkSkVerifyResult.fail("AK_EXPIRED", "AccessKey 已过期");
        }
        if (ipDenied(row.getIpBlacklist(), remoteIp)) {
            return AkSkVerifyResult.fail("IP_DENIED", "IP 在黑名单中");
        }
        if (!ipAllowed(row.getIpWhitelist(), remoteIp)) {
            return AkSkVerifyResult.fail("IP_DENIED", "IP 不在白名单");
        }
        if (!pathAllowed(row.getScopes(), path)) {
            return AkSkVerifyResult.fail("AK_SCOPE_DENIED", "AccessKey 不允许访问该路径");
        }
        long timestamp;
        try {
            timestamp = Long.parseLong(time.trim());
        } catch (NumberFormatException exception) {
            return AkSkVerifyResult.fail("TIMESTAMP_INVALID", "时间戳格式错误");
        }
        if (timestamp < now - WINDOW_MILLIS || timestamp > now + WINDOW_MILLIS) {
            return AkSkVerifyResult.fail("TIMESTAMP_EXPIRED", "请求时间戳过期");
        }
        String plainSk = secretCodec.decrypt(row.getSk());
        if (StringUtils.isBlank(plainSk)) {
            return AkSkVerifyResult.fail("AK_SECRET_UNAVAILABLE", "AccessKey 密钥不可用");
        }
        if (!AppRequestSignature.verify(row.getAk(), plainSk, method, path, query, body,
                time.trim(), nonce.trim(), signature.trim())) {
            return AkSkVerifyResult.fail("SIGNATURE_INVALID", "签名验证失败");
        }
        if (!nonceStore.tryUse(row.getAk(), nonce.trim())) {
            return AkSkVerifyResult.fail("NONCE_REPLAYED", "请求已使用");
        }
        // 限流：按 AK 维度的令牌桶；配置变更时 remove 重建（动态配置不永久缓存）
        int rate = row.getRateLimit() == null ? 0 : row.getRateLimit();
        if (rate > 0 && !RateLimiterFlow.of(RATE_LIMITER_PREFIX + row.getAk(), rate).tryAcquire()) {
            log.warn("[account] AK/SK 触发限流: ak={}, rate={}/s", row.getAk(), rate);
            return AkSkVerifyResult.fail("AK_RATE_LIMITED", "请求过于频繁，请稍后重试");
        }
        // 调用上限：计数以库内真实值为准（缓存里的 callCount 可能是旧的），
        // 判定通过后再原子累加；上限 0 表示不限制
        SysAccountAkSk freshRow = akSkMapper.selectById(row.getAkSkId());
        long used = freshRow == null || freshRow.getCallCount() == null ? 0L : freshRow.getCallCount();
        long limit = (freshRow != null && freshRow.getCallLimit() != null)
                ? freshRow.getCallLimit()
                : (row.getCallLimit() == null ? 0L : row.getCallLimit());
        if (limit > 0L && used >= limit) {
            log.warn("[account] AK/SK 已达调用上限: ak={}, used={}, limit={}", row.getAk(), used, limit);
            return AkSkVerifyResult.fail("AK_QUOTA_EXCEEDED", "AccessKey 调用次数已达上限");
        }
        long after = bumpCallCount(row, now);
        if (limit > 0L && after > limit) {
            log.warn("[account] AK/SK 超出调用上限: ak={}, used={}, limit={}", row.getAk(), after, limit);
            return AkSkVerifyResult.fail("AK_QUOTA_EXCEEDED", "AccessKey 调用次数已达上限");
        }
        return AkSkVerifyResult.ok(row.getOwner());
    }

    /**
     * 按 AK 取认证行。
     *
     * @param ak AccessKeyId
     * @return 行；不存在返回 {@code null}
     */
    private SysAccountAkSk findByAk(String ak) {
        return akSkMapper.selectOne(Wrappers.<SysAccountAkSk>lambdaQuery()
                .eq(SysAccountAkSk::getAk, ak)
                .last("limit 1"));
    }

    /**
     * 原子累加已用调用次数并回写最近使用时间。
     *
     * <p>用 {@code call_count = call_count + 1} 的条件更新，避免并发下丢计；
     * 同时把 {@code lastUsedAt} 合并进同一条 UPDATE（原先的节流逻辑改为随计数一起写）。</p>
     *
     * @param row 认证行
     * @param now 当前时间
     * @return 累加后的已用次数
     */
    private long bumpCallCount(SysAccountAkSk row, long now) {
        try {
            akSkMapper.update(null, Wrappers.<SysAccountAkSk>lambdaUpdate()
                    .setSql("sys_account_ak_sk_call_count = sys_account_ak_sk_call_count + 1")
                    .set(SysAccountAkSk::getLastUsedAt, now)
                    .eq(SysAccountAkSk::getAkSkId, row.getAkSkId()));
            SysAccountAkSk fresh = akSkMapper.selectById(row.getAkSkId());
            long used = fresh == null || fresh.getCallCount() == null ? 0L : fresh.getCallCount();
            row.setCallCount(used);
            row.setLastUsedAt(now);
            akSkCache.clear();
            return used;
        } catch (Exception exception) {
            log.debug("[account] 累加 AK/SK 调用次数失败: {}", exception.getMessage());
            long used = row.getCallCount() == null ? 0L : row.getCallCount() + 1;
            row.setCallCount(used);
            return used;
        }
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
     * 限流归一：null / 负数一律按 0（不限速）处理。
     *
     * @param value 入参每秒许可数
     * @return 归一后的许可数
     */
    private static int normalizeRateLimit(Integer value) {
        if (value == null || value <= 0) {
            return 0;
        }
        return value;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysAccountAkSk resetCallCount(String akSkId) {
        SysAccountAkSk existing = requireRow(akSkId);
        assertWritable(existing);
        SysAccountAkSk patch = new SysAccountAkSk();
        patch.setAkSkId(akSkId);
        patch.setCallCount(0L);
        patch.setUpdatedAt(System.currentTimeMillis());
        akSkMapper.updateById(patch);
        akSkCache.clear();
        log.info("[account] 重置 AK/SK 调用次数: id={}, 原已用={}", akSkId, existing.getCallCount());
        credentialRealtime.publishChangedAfterCommit("reset");
        return mask(requireRow(akSkId));
    }

    /**
     * 节流更新最近使用时间。
     *
     * @param row 认证行
     * @param now 当前时间
     */
    private void touchLastUsed(SysAccountAkSk row, long now) {
        if (row.getLastUsedAt() != null && row.getLastUsedAt() > now - LAST_USED_THROTTLE_MILLIS) {
            return;
        }
        try {
            SysAccountAkSk touch = new SysAccountAkSk();
            touch.setAkSkId(row.getAkSkId());
            touch.setLastUsedAt(now);
            akSkMapper.updateById(touch);
            row.setLastUsedAt(now);
        } catch (Exception exception) {
            log.debug("[account] 更新 AK/SK 最近使用时间失败: {}", exception.getMessage());
        }
    }

    /**
     * 按标识取行，不存在抛 404。
     *
     * @param akSkId 标识
     * @return 行
     */
    private SysAccountAkSk requireRow(String akSkId) {
        if (StringUtils.isBlank(akSkId)) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, "密钥标识不能为空");
        }
        SysAccountAkSk row = akSkMapper.selectById(akSkId);
        if (row == null) {
            throw new ApiException(ApiErrorCode.NOT_FOUND, "AK/SK 不存在: " + akSkId);
        }
        return row;
    }

    /**
     * 限制当前用户只能改自己的密钥；部署级密钥所有人可改。
     *
     * @param row 行
     */
    private void assertWritable(SysAccountAkSk row) {
        String owner = row.getOwner();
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
    private void applyOwnership(LambdaQueryWrapper<SysAccountAkSk> wrapper) {
        String currentUserId = AccountUserContext.currentUserId();
        if (StringUtils.isBlank(currentUserId)) {
            wrapper.isNull(SysAccountAkSk::getOwner);
            return;
        }
        wrapper.and(w -> w.isNull(SysAccountAkSk::getOwner)
                .or().eq(SysAccountAkSk::getOwner, currentUserId));
    }

    /**
     * 解析归属：显式指定优先，否则归属当前登录用户；未登录视为部署级共享。
     *
     * @param requested 请求归属
     * @return 归属
     */
    private String resolveOwner(String requested) {
        String owner = trimToNull(requested);
        return owner != null ? owner : AccountUserContext.currentUserId();
    }

    /**
     * 生成不重复的 AccessKeyId。
     *
     * @return AccessKeyId
     */
    private String nextAk() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String candidate = randomToken(AK_PREFIX, AK_LENGTH);
            if (akSkMapper.selectCount(Wrappers.<SysAccountAkSk>lambdaQuery()
                    .eq(SysAccountAkSk::getAk, candidate)) == 0) {
                return candidate;
            }
        }
        throw new ApiException(ApiErrorCode.INTERNAL_ERROR, "生成 AccessKey 失败，请重试");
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
     * IP 白名单：空=不限，支持 {@code *}、精确值与后缀 {@code *} 前缀。
     *
     * @param whitelist 白名单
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
     * IP 黑名单：空=不拒绝；命中语义与白名单一致（精确值 / * / 后缀 * 前缀）。
     *
     * @param blacklist 黑名单
     * @param remoteIp  调用方 IP
     * @return true 表示命中黑名单
     */
    private boolean ipDenied(String blacklist, String remoteIp) {
        if (StringUtils.isBlank(blacklist) || StringUtils.isBlank(remoteIp)) {
            return false;
        }
        for (String entry : blacklist.split(",")) {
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
     * API 前缀白名单：空=不限，逗号分隔，按前缀匹配。
     *
     * @param scopes 前缀串
     * @param path   请求路径
     * @return true 表示允许
     */
    private boolean pathAllowed(String scopes, String path) {
        if (StringUtils.isBlank(scopes)) {
            return true;
        }
        if (StringUtils.isBlank(path)) {
            return false;
        }
        for (String entry : scopes.split(",")) {
            String scope = entry.trim();
            if (!scope.isEmpty() && path.startsWith(scope)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 清空 SK，避免接口回显。
     *
     * @param row 行
     * @return 同一实例
     */
    private SysAccountAkSk mask(SysAccountAkSk row) {
        if (row == null) {
            return null;
        }
        row.setSk(null);
        return row;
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
     * 最大长度校验。
     *
     * @param value 值
     * @param max   上限
     * @param label 字段名
     * @return 原值
     */
    private String requireMaxLength(String value, int max, String label) {
        if (value != null && value.length() > max) {
            throw new ApiException(ApiErrorCode.INVALID_PARAM, label + "长度不能超过 " + max);
        }
        return value;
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
