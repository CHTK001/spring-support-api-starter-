package com.chua.starter.account.manage.mailbox;

import com.chua.starter.account.manage.service.ManageAccountService;
import com.chua.starter.account.manage.store.SysAccount;
import com.chua.starter.email.support.mail.MailboxAccountSelection;
import com.chua.starter.email.support.mail.MailboxAccountView;
import com.chua.starter.email.support.mail.MailboxCredentialResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 邮件域账号/凭据契约的账号侧实现。
 *
 * <p><b>方向</b>：契约由底层（{@code spring-support-email-starter}）声明，本类在上层实现。
 * 邮件模块不认识 {@code SysAccount}、账号 Mapper 与密钥库；本类负责把账号台账映射成
 * 邮件域视图，凭据只在 {@link #secret(String)} 里解密后交付。</p>
 *
 * <p><b>归属不变</b>：账号的创建、判重、归属隔离、加密落库仍全部走 {@link ManageAccountService}，
 * 本类只做形状转换与意图转达，不新增任何账号规则。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MailboxCredentialResolverAdapter implements MailboxCredentialResolver {

    /**
     * 统一账号服务（账号业务的唯一入口）
     */
    private final ManageAccountService accountService;

    /**
     * 账号密钥库（短信通道引用 {@code config.secretId} 时用）
     */
    private final org.springframework.beans.factory.ObjectProvider<
            com.chua.starter.account.manage.service.SysAccountSecretService> secretService;

    @Override
    public MailboxAccountView find(String accountId) {
        if (accountId == null || accountId.isBlank()) {
            return null;
        }
        // getInternal：系统级读取（不校验当前用户归属），收报警/调度等后台链路需要
        return toView(accountService.getInternal(accountId.trim()));
    }

    @Override
    public List<MailboxAccountView> list() {
        List<MailboxAccountView> views = new ArrayList<>();
        // 邮件与短信号码都可能承载收信箱；是否可收发由邮件域按能力位判断
        addAll(views, "EMAIL");
        addAll(views, "SMS");
        addAll(views, "PHONE");
        addAll(views, "TEMP_PHONE");
        return views;
    }

    @Override
    public MailboxAccountView resolveDefault(String kind) {
        return toView(accountService.resolveDefault(kind));
    }

    @Override
    public String secret(String accountId) {
        if (accountId == null || accountId.isBlank()) {
            return null;
        }
        return accountService.resolveSecret(accountId.trim());
    }

    @Override
    public MailboxAccountView create(MailboxAccountDraft input) {
        if (input == null) {
            return null;
        }
        SysAccount entity = new SysAccount();
        entity.setCode(input.code());
        entity.setName(input.name());
        entity.setKind(input.kind());
        entity.setVendor(input.vendor());
        entity.setUsername(input.username());
        entity.setSecret(input.secret());
        entity.setEndpoint(input.endpoint());
        entity.setConfig(input.config() == null ? null : new java.util.LinkedHashMap<>(input.config()));
        entity.setStatus(input.status() == null ? 1 : input.status());
        return toView(accountService.create(entity));
    }

    @Override
    public boolean delete(String accountId) {
        if (accountId == null || accountId.isBlank()) {
            return false;
        }
        return accountService.delete(accountId.trim());
    }

    @Override
    public com.chua.starter.email.support.mail.MailboxSecretRef secretRef(String secretId) {
        if (secretId == null || secretId.isBlank()) {
            return null;
        }
        var service = secretService == null ? null : secretService.getIfAvailable();
        if (service == null) {
            return null;
        }
        try {
            var ref = service.requireVisible(secretId.trim());
            return ref == null ? null
                    : new com.chua.starter.email.support.mail.MailboxSecretRef(
                            secretId.trim(), ref.getAccessKey(), ref.getRegion());
        } catch (RuntimeException e) {
            log.warn("[mailbox] 读取密钥条目失败: id={}, msg={}", secretId, e.getMessage());
            return null;
        }
    }

    @Override
    public String secretRefSecret(String secretId) {
        if (secretId == null || secretId.isBlank()) {
            return null;
        }
        var service = secretService == null ? null : secretService.getIfAvailable();
        return service == null ? null : service.resolveSecret(secretId.trim());
    }

    /**
     * 按种类追加账号（停用账号也返回，是否可用由调用方按视图状态判断）。
     *
     * @param target 目标列表
     * @param kind   账号种类
     */
    private void addAll(List<MailboxAccountView> target, String kind) {
        List<SysAccount> rows;
        try {
            rows = accountService.list(kind, null, null);
        } catch (RuntimeException e) {
            log.warn("[mailbox] 列举 {} 账号失败: {}", kind, e.getMessage());
            return;
        }
        if (rows == null) {
            return;
        }
        for (SysAccount row : rows) {
            MailboxAccountView view = toView(row);
            if (view != null) {
                target.add(view);
            }
        }
    }

    /**
     * 账号实体 → 邮件域视图（不含明文凭据）。
     *
     * @param account 账号实体
     * @return 视图；{@code null} 透传
     */
    private MailboxAccountView toView(SysAccount account) {
        if (account == null) {
            return null;
        }
        return new MailboxAccountView(
                account.getAccountId(),
                account.getKind(),
                account.getName(),
                account.getUsername(),
                account.getVendor(),
                account.getEndpoint(),
                account.getStatus(),
                account.getDefaultAccount(),
                account.getOwner(),
                account.getConfig() == null ? null : new java.util.LinkedHashMap<>(account.getConfig()));
    }
}
