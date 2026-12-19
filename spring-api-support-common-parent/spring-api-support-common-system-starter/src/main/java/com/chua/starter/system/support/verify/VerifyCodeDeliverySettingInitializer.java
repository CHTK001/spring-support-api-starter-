package com.chua.starter.system.support.verify;

import com.chua.starter.account.template.TemplateTypes;
import com.chua.starter.entity.service.SysSetting;
import com.chua.starter.service.SysSettingService;
import com.chua.starter.service.pojo.setting.SysSettingUpdate;
import com.chua.starter.system.support.stepup.StepUpSettings;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * 验证码模板配置初始化：缺失时在「参数配置」中补两条系统配置。
 *
 * <p>配置项存的是模板编码（{@code sys_message_template_code}），由
 * {@link VerifyCodeDeliverySettings} 在发送时解析为模板 ID。已有值不覆盖；
 * 初始化失败只告警，不阻断启动。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VerifyCodeDeliverySettingInitializer implements ApplicationRunner {

    private static final String GROUP = "config";

    private final SysSettingService settingService;

    @Override
    public void run(ApplicationArguments args) {
        ensure(StepUpSettings.ENABLED_KEY, "高危操作二次验证开关",
                "开启后标注 @RequireStepUp 的高危操作要求 X-Step-Up-Token", 919, "false");
        ensure(VerifyCodeDeliverySettings.SMS_TEMPLATE_CODE_KEY, "短信验证码模板编码",
                "短信二次验证/登录验证码使用的消息模板编码（sys_message_template_code）", 920,
                TemplateTypes.VERIFY_CODE_SMS);
        ensure(VerifyCodeDeliverySettings.EMAIL_TEMPLATE_CODE_KEY, "邮件验证码模板编码",
                "邮件二次验证/登录验证码使用的消息模板编码（sys_message_template_code）", 921,
                TemplateTypes.VERIFY_CODE_EMAIL);
    }

    private void ensure(String code, String name, String remark, int sort, String defaultValue) {
        try {
            List<SysSetting> rows = settingService.list(new SysSettingUpdate(), null);
            if (rows != null) {
                for (SysSetting row : rows) {
                    if (code.equals(row.getSysSettingCode())) {
                        return;
                    }
                }
            }
            SysSetting setting = new SysSetting();
            setting.setSysSettingName(name);
            setting.setSysSettingCode(code);
            setting.setSysSettingGroup(GROUP);
            setting.setSysSettingValue(defaultValue);
            setting.setSysSettingDefaultValue(defaultValue);
            setting.setSysSettingValueType("string");
            setting.setSysSettingRemark(remark);
            setting.setSysSettingSort(sort);
            setting.setSysSettingStatus(1);
            setting.setSysSettingInSystem(0);
            setting.setSysSettingAppInner(0);
            setting.setSysSettingIsSensitive(0);
            settingService.saveForEntity(setting, Set.of("SUPER_ADMIN"), "system", "初始化");
            log.info("[verify-code] 已补充系统配置: {}", code);
        } catch (RuntimeException e) {
            log.warn("[verify-code] 补充系统配置失败: code={}, error={}", code, e.getMessage());
        }
    }
}
