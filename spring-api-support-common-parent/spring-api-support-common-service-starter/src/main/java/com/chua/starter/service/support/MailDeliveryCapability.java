package com.chua.starter.service.support;

/**
 * 服务器邮件发信能力探测点。
 *
 * <p>邮件 / 短信的配置与发送已统一收口到账号管理（{@code spring-api-support-common-account-starter}），
 * 但设置接口所在的通用服务模块不能反向依赖账号模块（账号模块会带入自己的控制器与建表脚本，
 * 视频 / OAuth / 监控等宿主也被迫承担这些依赖）。因此这里只留一个结论型接口：</p>
 *
 * <ul>
 *     <li>本模块（{@code SysSettingController}）只读布尔值，缺实现时一律视为「未具备」；</li>
 *     <li>引入账号模块的宿主（system）提供实现，答案来自
 *     {@code MailboxService.sendable(EMAIL)}，与真正发信、发验证码走同一口径。</li>
 * </ul>
 *
 * @author CH
 * @since 4.0.0.53
 */
public interface MailDeliveryCapability {

    /**
     * 未提供实现时的兜底：不具备邮件发信能力
     */
    MailDeliveryCapability NONE = () -> false;

    /**
     * 服务器是否已具备邮件发信能力。
     *
     * @return 已配置可发信的邮件账号返回 {@code true}
     */
    boolean available();
}
