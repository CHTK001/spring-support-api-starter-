package com.chua.starter.service.dto.setting;

/**
 * 第三方登录凭据
 *
 * <p>与 {@link SysSettingThirdPartyRequest} 的区别：本记录只做凭据读取，
 * 不要求 {@code redirectUri}（小程序扫码登录等无回调地址的形态需要），
 * 也不创建 JustAuth 请求对象。</p>
 *
 * @param loginType    平台标识（小写）
 * @param enabled      {@code sso} 分组下同名开关是否开启
 * @param clientId     应用标识，缺失时为空串
 * @param clientSecret 应用密钥，缺失时为空串
 * @param redirectUri  回调地址，缺失时为空串
 * @author CH
 * @since 4.0.0.51
 */
public record SysSettingThirdPartyCredential(
        String loginType,
        boolean enabled,
        String clientId,
        String clientSecret,
        String redirectUri) {

    /**
     * 平台是否具备出码/换票所需的完整凭据。
     *
     * @return 开关已开启且应用标识、密钥均不为空时返回 true
     */
    public boolean usable() {
        return enabled
                && null != clientId && !clientId.isBlank()
                && null != clientSecret && !clientSecret.isBlank();
    }
}
