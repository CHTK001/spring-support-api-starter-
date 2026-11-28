package com.chua.starter.system.support;

import com.chua.starter.service.support.SmsDeliveryCapability;
import com.chua.starter.system.service.VerifyCodeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 短信验证码投递能力：与验证码发送使用同一渠道配置判断。
 *
 * <p>设置接口（{@code /v2/setting/default} 的 {@code other.smsLogin.enable}）复用
 * {@link VerifyCodeService#configured(String)}，由消息模块判断模板、提供商及投递实现，
 * 不再以账号模块的默认短信账号推断消息模板是否可投递。</p>
 *
 * <p>取不到账号（未建库表、未配置默认账号等）时按「未具备」处理：这是能力开关，
 * 探测本身不应把设置接口打成 500。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MessageSmsDeliveryCapability implements SmsDeliveryCapability {

    /**
     * 验证码渠道能力的统一入口。
     */
    private final VerifyCodeService verifyCodeService;

    @Override
    public boolean available() {
        try {
            return verifyCodeService.configured("SMS");
        } catch (RuntimeException e) {
            log.debug("[setting] 短信验证码能力判定失败，按未具备处理: {}", e.getClass().getSimpleName());
            return false;
        }
    }
}
