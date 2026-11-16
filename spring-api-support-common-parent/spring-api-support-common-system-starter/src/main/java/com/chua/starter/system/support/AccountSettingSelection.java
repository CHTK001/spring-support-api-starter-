package com.chua.starter.system.support;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.account.manage.store.AccountKind;
import com.chua.starter.account.spi.AccountSelection;
import com.chua.starter.entity.service.SysSetting;
import com.chua.starter.service.SysSettingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 账号选择：配置管理里为邮件 / 短信选定的账号。
 *
 * <p>「配置管理 → 邮件 / 短信」的账号行（{@code smtp.accountId} / {@code sms.accountId}）
 * 是业务侧的唯一来源，账号模块解析默认账号时经本类读取，避免出现「配置页选了账号、
 * 发送仍用另一套默认值」的两套口径。</p>
 *
 * <p>只认启用行（{@code sys_setting_status = 1}）；取不到配置服务、行不存在或值非法时
 * 返回 {@code null}，由账号模块回退默认解析，不影响既有部署。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountSettingSelection implements AccountSelection {

    /**
     * 邮件配置分组（沿用历史分组名）
     */
    private static final String GROUP_MAIL = "smtp";

    /**
     * 短信配置分组（沿用历史分组名）
     */
    private static final String GROUP_SMS = "sms";

    /**
     * 承载账号标识的配置项名称
     */
    private static final String NAME_ACCOUNT_ID = "accountId";

    /**
     * 配置状态：启用
     */
    private static final int STATUS_ENABLED = 1;

    /**
     * 配置服务（宿主未提供时为空）
     */
    private final ObjectProvider<SysSettingService> settingServiceProvider;

    @Override
    public String selectAccountId(String kind) {
        if (AccountKind.EMAIL.equalsIgnoreCase(kind)) {
            return read(GROUP_MAIL);
        }
        if (AccountKind.SMS.equalsIgnoreCase(kind)) {
            return read(GROUP_SMS);
        }
        return null;
    }

    /**
     * 读取指定分组下的账号标识。
     *
     * @param group 配置分组
     * @return 账号标识；未配置或读取失败返回 {@code null}
     */
    private String read(String group) {
        SysSettingService service = settingServiceProvider == null ? null : settingServiceProvider.getIfAvailable();
        if (service == null) {
            return null;
        }
        try {
            SysSetting setting = service.getOne(Wrappers.<SysSetting>lambdaQuery()
                    .eq(SysSetting::getSysSettingGroup, group)
                    .eq(SysSetting::getSysSettingName, NAME_ACCOUNT_ID)
                    .eq(SysSetting::getSysSettingStatus, STATUS_ENABLED)
                    .last("limit 1"), false);
            if (setting == null || null == setting.getSysSettingValue()) {
                return null;
            }
            String value = setting.getSysSettingValue().trim();
            return value.isEmpty() ? null : value;
        } catch (Exception e) {
            log.warn("[setting] 读取账号选择失败: group={}, error={}", group, e.getMessage());
            return null;
        }
    }
}
