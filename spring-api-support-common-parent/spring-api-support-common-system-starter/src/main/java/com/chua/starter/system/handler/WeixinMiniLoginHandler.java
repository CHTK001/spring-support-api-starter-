package com.chua.starter.system.handler;

import com.chua.common.support.reflection.ReflectUtils;
import com.chua.common.support.spi.annotations.Spi;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.utils.StringUtils;
import com.chua.spring.support.configuration.SpringBeanUtils;
import com.chua.starter.common.support.utils.CookieUtil;
import com.chua.starter.oauth.client.support.enums.AuthType;
import com.chua.starter.oauth.client.support.provider.LoginData;
import com.chua.starter.oauth.client.support.user.LoginAuthResult;
import com.chua.starter.sso.pojo.LoginResult;
import com.chua.starter.sso.service.MiniAppIdentityService;
import com.chua.starter.system.service.impl.SysLoginServiceImpl;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.Map;

import static com.chua.common.support.lang.code.ReturnCode.REQUEST_PARAM_ERROR;
import static com.chua.spring.support.utils.RequestUtils.getIpAddress;

/**
 * 微信小程序登录处理器
 * <p>
 * 微信小程序登录流程：
 * 1. 前端调用 wx.login() 获取 编码
 * 2. 前端调用 wx.获取phone数字() 获取手机号加密数据（或直接传 phone编码）
 * 3. 后端通过 编码 换取 会话_键 与 openid
 * 4. 后端通过 phone编码 获取手机号
 * 5. 原子关联手机号账号和 openid
 * 6. 进入统一二次认证及令牌签发流程
 * </p>
 *
 * @since 2024/12/11
 * @author CH
 */
@Slf4j
@Spi("WECHAT")
public class WeixinMiniLoginHandler implements LoginHandler {

    /**
     * 第三方类型标识
     */
    private static final String THIRD_PARTY_TYPE = "wx_mini_app";

    @Override
    /**
     * Login
     * @param sysLoginService syslogin服务
     * @param loginData login数据
     * @param request 请求
     * @param response 响应
     * @param fingerprint fingerprint
     */
    public ReturnResult<LoginResult> login(SysLoginServiceImpl sysLoginService, LoginData loginData,
                                           HttpServletRequest request, HttpServletResponse response,
                                           String fingerprint) {
        log.debug("微信小程序登录开始");

        // 获取微信小程序处理器
        Object tencentMaHandler = getTencentMaHandler();
        if (tencentMaHandler == null) {
            log.error("微信小程序服务未配置，请检查 plugin.tencent.mini-app 配置");
            return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "微信小程序服务未配置");
        }

        try {
 // 1. 从登录数据中获取微信 编码 与 phone编码
 // 微信小程序登录：用户名 传 wx.login 的 编码
 // 密码 传 wx.获取phone数字 的 编码（phone编码）
            var wxCode = loginData.getUsername();
            var phoneCode = loginData.getPassword();

            if (StringUtils.isBlank(wxCode)) {
                log.warn("微信登录缺少 code 参数");
                return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "缺少微信授权码");
            }

 // 2. 通过 编码 换取 会话_键 与 openid（使用反射调用）
            Object sessionInfo = invokeMethod(tencentMaHandler, "getSessionInfo", wxCode);
            if (sessionInfo == null) {
                return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "微信授权码无效");
            }
            String openid = getPropertyValue(sessionInfo, "openid");
            if (StringUtils.isBlank(openid)) {
                return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "微信身份缺失，请重新授权");
            }

            // 3. 获取手机号
            String phoneNumber = getPhoneNumber(tencentMaHandler, phoneCode);
            if (StringUtils.isBlank(phoneNumber)) {
                log.warn("微信登录无法获取手机号");
                return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "无法获取手机号，请授权后重试");
            }
            // 本入口未提供独立库租户定位，禁止误将租户用户注册到主库。
            if (StringUtils.isNotBlank(loginData.getTenantId()) || StringUtils.isNotBlank(loginData.getTenantCode())) {
                return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "小程序暂不支持租户登录");
            }
            MiniAppIdentityService identities = SpringBeanUtils.getBean(MiniAppIdentityService.class);
            if (identities == null) {
                return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "小程序身份关联服务未配置");
            }
            var user = identities.resolve(openid, phoneNumber, request);
            if (user == null) {
                return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "手机号未注册，请先通过短信验证码注册");
            }
            // 仅openid无手机号时按手机号查库直登（见下方手机号分支）

            // 身份事务已提交后才能进入二次认证或签发令牌。
            String address = getIpAddress(request);

            Map<String, Object> wechatExt = new HashMap<>();
            wechatExt.put("address", address);
            wechatExt.put("fingerprint", fingerprint);
            wechatExt.put("ua", request.getHeader("User-Agent"));
            wechatExt.put("openid", openid);
            wechatExt.put("thirdPartyType", THIRD_PARTY_TYPE);
            LoginAuthResult accessToken = sysLoginService.issueVerifiedLogin(user, AuthType.THIRD_PARTY, wechatExt);
            if (accessToken != null && accessToken.getSecondFactor() != null) {
                return ReturnResult.ok(LoginResult.builder().secondFactor(accessToken.getSecondFactor()).build());
            }

            if (accessToken == null) {
                return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "微信登录失败，请重新授权");
            }

            if (accessToken.getCode() != 200 || StringUtils.isBlank(accessToken.getToken())) {
                return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), accessToken.getMessage());
            }

            // 6. 构建登录结果
            LoginResult loginResult = LoginResult.builder()
                    .userInfo(accessToken.getUserResume() != null
                            ? sysLoginService.buildUserInfo(accessToken.getUserResume())
                            : sysLoginService.getUserLoginInfo(accessToken.getToken()))
                    .tokenType("Bearer")
                    .accessToken(accessToken.getToken())
                    .refreshToken(accessToken.getRefreshToken())
                    .build();

            CookieUtil.set(response, "x-oauth-cookie", accessToken.getToken(), true);
            log.info("微信小程序登录成功，userId={}", user.getSysUserId());
            return ReturnResult.ok(loginResult);

        } catch (Exception e) {
            log.warn("微信小程序登录未完成: exception={}", e.getClass().getSimpleName());
            return ReturnResult.error(REQUEST_PARAM_ERROR.getCode(), "微信登录异常，请稍后重试");
        }
    }

    /**
     * 获取手机号
     *
     * @param tencentMaHandler 微信小程序处理器
     * @param phoneCode        手机号授权码
     * @return 手机号
     */
    private String getPhoneNumber(Object tencentMaHandler, String phoneCode) {
 // 优先使用 phone编码 获取手机号（新版微信接口）
        if (StringUtils.isNotBlank(phoneCode)) {
            try {
                Object phoneNumberInfo = invokeMethod(tencentMaHandler, "getPhoneNumber", phoneCode);
                if (phoneNumberInfo != null) {
                    String purePhoneNumber = getPropertyValue(phoneNumberInfo, "purePhoneNumber");
                    if (StringUtils.isNotBlank(purePhoneNumber)) {
                        return purePhoneNumber;
                    }
                    String phoneNumber = getPropertyValue(phoneNumberInfo, "phoneNumber");
                    if (StringUtils.isNotBlank(phoneNumber)) {
                        return phoneNumber;
                    }
                }
            } catch (Exception e) {
                log.warn("微信手机号授权失败: {}", e.getClass().getSimpleName());
            }
        }

        return null;
    }

    /**
     * 反射调用方法
     *
     * @param target     目标对象
     * @param methodName 方法名
     * @param args       参数
     * @return 方法返回值
     */
    private Object invokeMethod(Object target, String methodName, Object... args) {
        try {
            return ReflectUtils.invoke(target, methodName, Object.class, args);
        } catch (Exception e) {
            log.warn("微信平台方法调用失败: method={}, exception={}", methodName, e.getClass().getSimpleName());
            return null;
        }
    }

    /**
     * 反射获取对象属性值
     *
     * @param target       目标对象
     * @param propertyName 属性名
     * @return 属性值
     */
    private String getPropertyValue(Object target, String propertyName) {
        if (target == null) {
            return null;
        }
        try {
            // 尝试调用 getter 方法
            String getterName = "get" + Character.toUpperCase(propertyName.charAt(0)) + propertyName.substring(1);
            Object result = ReflectUtils.invoke(target, getterName, Object.class);
            return result != null ? result.toString() : null;
        } catch (Exception e) {
            log.debug("获取属性 {} 失败: {}", propertyName, e.getMessage());
            return null;
        }
    }

    /**
     * 获取微信小程序处理器
     *
     * @return TencentMaHandler 实例，未配置时返回 空
     */
    private Object getTencentMaHandler() {
        try {
            // 通过类名获取 Bean，避免编译时依赖
            Class<?> clazz = ReflectUtils.forName("com.chua.tencent.support.miniapp.TencentMaHandler");
            if (clazz == null) {
                log.debug("TencentMaHandler 类未找到，微信小程序功能不可用");
                return null;
            }
            return SpringBeanUtils.getBean(clazz);
        } catch (Exception e) {
            log.debug("TencentMaHandler 未配置: {}", e.getMessage());
            return null;
        }
    }
}
