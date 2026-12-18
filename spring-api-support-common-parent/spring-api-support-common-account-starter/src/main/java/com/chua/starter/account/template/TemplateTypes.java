package com.chua.starter.account.template;

/**
 * 模板类型常量（account 模板域的唯一口径）。
 *
 * <p>{@link #VERIFY_CODE} 供「二次验证 / 登录验证码」专用模板使用：模板仍存
 * {@code sys_message_template}（渠道 SMS / EMAIL），类型取本常量，前后端与消息模块
 * 共用这一处定义，不再各写字符串。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
public final class TemplateTypes {

    /** 文档模板。 */
    public static final String DOCUMENT = "document";

    /** 短信模板。 */
    public static final String SMS = "sms";

    /** 邮件模板。 */
    public static final String EMAIL = "email";

    /** 标签模板。 */
    public static final String LABEL = "label";

    /** 其他模板。 */
    public static final String OTHER = "other";

    /** 二次验证 / 登录验证码模板。 */
    public static final String VERIFY_CODE = "VERIFY_CODE";

    /** 默认短信验证码模板编码。 */
    public static final String VERIFY_CODE_SMS = "VERIFY_CODE_SMS";

    /** 默认邮件验证码模板编码。 */
    public static final String VERIFY_CODE_EMAIL = "VERIFY_CODE_EMAIL";

    private TemplateTypes() {
    }
}
