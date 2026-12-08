package com.chua.starter.service.support;

/**
 * 服务器短信发信能力探测点。
 *
 * <p>与 {@link MailDeliveryCapability} 完全对称：短信的配置与发送同样收口在账号管理
 * （{@code spring-api-support-common-account-starter}），而本模块不能反向依赖账号模块。
 * 因此这里只留一个结论型接口：</p>
 *
 * <ul>
 *     <li>本模块（{@code SysSettingController}）只读布尔值，缺实现时一律视为「未具备」；</li>
 *     <li>引入账号模块的宿主（system）提供实现，答案来自
 *     {@code MailboxService.sendable(SMS)}，与真正发短信、发验证码走同一口径。</li>
 * </ul>
 *
 * <p>登录页据此决定是否显示「短信登录」入口：没有可用的短信账号时，
 * 展示入口只会把用户引到一个必然失败的流程。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
public interface SmsDeliveryCapability {

    /**
     * 未提供实现时的兜底：不具备短信发信能力
     */
    SmsDeliveryCapability NONE = () -> false;

    /**
     * 服务器是否已具备短信发信能力。
     *
     * @return 已配置可发短信的短信账号返回 {@code true}
     */
    boolean available();
}
