package com.chua.starter.account.manage.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.utils.DigestUtils;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.account.manage.login.SysLoginAccount;
import com.chua.starter.account.manage.login.SysLoginAccountThirdParty;
import com.chua.starter.account.manage.mapper.SysLoginAccountMapper;
import com.chua.starter.account.manage.mapper.SysLoginAccountThirdPartyMapper;
import com.chua.starter.account.manage.service.SysLoginAccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 登录账号读写实现。
 *
 * <p>账号规则：口令摘要统一走 {@link DigestUtils#md5Hex(String)}（{@code md5Hex(口令 + 盐)}），
 * 不在本类另拼一套；同一「类型 + 标识」只允许一行，缺失时懒建。</p>
 *
 * <p>第三方绑定按 {@code provider + openId} 唯一：已存在则刷新绑定字段并复位解绑时间，
 * 不存在则补齐 UUID 后插入，解绑只置状态不动行。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Service
@RequiredArgsConstructor
public class SysLoginAccountServiceImpl implements SysLoginAccountService {

    /**
     * 可按登录标识直接登录的账号类型
     */
    private static final List<String> PRINCIPAL_TYPES = List.of(
            SysLoginAccount.TYPE_PASSWORD, SysLoginAccount.TYPE_PHONE, SysLoginAccount.TYPE_EMAIL);

    private final SysLoginAccountMapper loginAccountMapper;

    private final SysLoginAccountThirdPartyMapper thirdPartyMapper;

    @Override
    public Set<String> existingKeys() {
        List<SysLoginAccount> accounts = loginAccountMapper.selectList(Wrappers.<SysLoginAccount>lambdaQuery()
                .select(SysLoginAccount::getAccountType, SysLoginAccount::getIdentifier));
        Set<String> keys = new HashSet<>(accounts.size());
        for (SysLoginAccount account : accounts) {
            if (account.getAccountType() == null || account.getIdentifier() == null) {
                continue;
            }
            keys.add(account.getAccountType() + "\0" + account.getIdentifier());
        }
        return keys;
    }

    @Override
    public SysLoginAccount findById(String accountId) {
        return StringUtils.isBlank(accountId) ? null : loginAccountMapper.selectById(accountId);
    }

    @Override
    public SysLoginAccount findByPrincipal(String principal) {
        if (StringUtils.isBlank(principal)) {
            return null;
        }
        return loginAccountMapper.selectOne(Wrappers.<SysLoginAccount>lambdaQuery()
                .in(SysLoginAccount::getAccountType, PRINCIPAL_TYPES)
                .eq(SysLoginAccount::getIdentifier, principal.trim())
                .last("LIMIT 1"));
    }

    @Override
    public SysLoginAccount ensureAccount(Integer sysUserId, String type, String identifier,
                                         String secret, String salt, Integer status, Integer verified) {
        if (sysUserId == null || StringUtils.isBlank(type) || StringUtils.isBlank(identifier)) {
            return null;
        }
        String normalized = identifier.trim();
        SysLoginAccount existing = loginAccountMapper.selectOne(Wrappers.<SysLoginAccount>lambdaQuery()
                .eq(SysLoginAccount::getAccountType, type)
                .eq(SysLoginAccount::getIdentifier, normalized)
                .last("LIMIT 1"));
        if (existing != null) {
            return existing;
        }
        long now = System.currentTimeMillis();
        SysLoginAccount account = new SysLoginAccount();
        account.setAccountId(UUID.randomUUID().toString().replace("-", ""));
        account.setSysUserId(sysUserId);
        account.setAccountType(type);
        account.setIdentifier(normalized);
        account.setSecret(secret);
        account.setSalt(salt);
        account.setStatus(status == null ? 1 : status);
        account.setVerified(verified == null ? 0 : verified);
        account.setDeleted(0);
        account.setCreatedAt(now);
        account.setUpdatedAt(now);
        loginAccountMapper.insert(account);
        return account;
    }

    @Override
    public boolean matches(SysLoginAccount account, String credential) {
        if (account == null || StringUtils.isBlank(credential)
                || StringUtils.isBlank(account.getSecret())) {
            return false;
        }
        return StringUtils.safeEquals(
                DigestUtils.md5Hex(credential + account.getSalt()), account.getSecret());
    }

    @Override
    public void touchLastLogin(String accountId) {
        if (StringUtils.isBlank(accountId)) {
            return;
        }
        long now = System.currentTimeMillis();
        loginAccountMapper.update(null, Wrappers.<SysLoginAccount>lambdaUpdate()
                .eq(SysLoginAccount::getAccountId, accountId)
                .set(SysLoginAccount::getLastLoginAt, now)
                .set(SysLoginAccount::getUpdatedAt, now));
    }

    @Override
    public SysLoginAccountThirdParty findThirdParty(String provider, String openId) {
        if (StringUtils.isBlank(provider) || StringUtils.isBlank(openId)) {
            return null;
        }
        return thirdPartyMapper.selectOne(Wrappers.<SysLoginAccountThirdParty>lambdaQuery()
                .eq(SysLoginAccountThirdParty::getProvider, provider)
                .eq(SysLoginAccountThirdParty::getOpenId, openId)
                .eq(SysLoginAccountThirdParty::getStatus, 1)
                .last("LIMIT 1"));
    }

    @Override
    public SysLoginAccountThirdParty bindThirdParty(SysLoginAccountThirdParty binding) {
        if (binding == null || StringUtils.isBlank(binding.getProvider())
                || StringUtils.isBlank(binding.getOpenId()) || binding.getAccountId() == null) {
            return null;
        }
        SysLoginAccountThirdParty existing = thirdPartyMapper.selectOne(
                Wrappers.<SysLoginAccountThirdParty>lambdaQuery()
                        .eq(SysLoginAccountThirdParty::getProvider, binding.getProvider())
                        .eq(SysLoginAccountThirdParty::getOpenId, binding.getOpenId())
                        .last("LIMIT 1"));
        if (existing != null) {
            existing.setAccountId(binding.getAccountId());
            existing.setUnionId(binding.getUnionId());
            existing.setUid(binding.getUid());
            existing.setNickName(binding.getNickName());
            existing.setAvatar(binding.getAvatar());
            existing.setStatus(1);
            existing.setBindTime(LocalDateTime.now());
            existing.setUnbindTime(null);
            thirdPartyMapper.updateById(existing);
            return existing;
        }
        if (StringUtils.isBlank(binding.getId())) {
            binding.setId(UUID.randomUUID().toString().replace("-", ""));
        }
        binding.setStatus(1);
        binding.setBindTime(LocalDateTime.now());
        thirdPartyMapper.insert(binding);
        return binding;
    }
}
