package com.chua.starter.system.service;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.oauth.client.support.enums.LogoutType;
import com.chua.starter.oauth.client.support.enums.AuthType;
import com.chua.starter.oauth.client.support.provider.LoginData;
import com.chua.starter.oauth.client.support.user.LoginAuthResult;
import com.chua.starter.oauth.client.support.user.UserResume;
import com.chua.starter.sso.pojo.LoginResult;
import com.chua.starter.sso.pojo.UserInfoVO;
import com.chua.starter.system.pojo.RefreshToken;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 登录服务接口
 *
 * @since 2024/9/12
 * @author CH
 */
public interface SysLoginService {

    /**
     * 登录
     *
     * @param loginData   登录数据
     * @param request     请求
     * @param response    响应
     * @param fingerprint 设备指纹
     * @return 登录结果
     */
    ReturnResult<LoginResult> login(LoginData loginData, HttpServletRequest request, HttpServletResponse response, String fingerprint);

    /**
     * 获取当前登录用户信息
     *
     * @return 用户信息
     */
    UserInfoVO getUserLoginInfo();

    /**
     * 获取当前登录用户信息
     *
     * @param token 令牌
     * @return 用户信息
     */
    UserInfoVO getUserLoginInfo(String token);

    /**
     * 将登录态用户信息转换为前端用户信息
     *
     * @param userResume 登录态用户信息
     * @return 用户信息
     */
    UserInfoVO buildUserInfo(UserResume userResume);

    /**
     * 为已通过身份校验的本地用户签发访问令牌（static 协议）。
     *
     * <p>短信 / 邮箱验证码登录在验证码校验通过后复用密码登录的令牌构建逻辑，
     * 保证不同登录方式得到结构一致的令牌。</p>
     *
     * @param user 已认证用户
     * @return 登录认证结果
     */
    LoginAuthResult issueLocalToken(SysUser user);

    /**
     * 身份已核实后的统一入口：先二次认证，再由当前协议签发令牌。
     * @param user 已验证用户
     * @param type 首次认证类型
     * @param ext 服务端归因
     * @return 令牌或互斥的二次认证挑战
     */
    LoginAuthResult issueVerifiedLogin(SysUser user, AuthType type, java.util.Map<String, Object> ext);

    /**
     * 完成短信二次认证，恢复原租户上下文后回读账号并签发。
     * @param challengeToken 挑战凭证
     * @param code 短信验证码
     * @param response 成功时写认证 Cookie
     * @return 正式登录结果，或认证失败
     */
    ReturnResult<LoginResult> completeSecondFactor(String challengeToken, String code, HttpServletResponse response);

    /**
     * 刷新令牌
     *
     * @param refreshToken 刷新令牌
     * @param request      请求
     * @param response     响应
     * @return 登录结果
     */
    ReturnResult<LoginResult> refresh(RefreshToken refreshToken, HttpServletRequest request, HttpServletResponse response);

    /**
     * 记录一次登出事件，供个人中心「登录日志」按人查询
     *
     * @param request    HTTP 请求
     * @param loginType  登录类型，为空时按 WEB 记录
     * @param logoutType 登出类型
     * @param resume     令牌吊销前取到的用户上下文，为空则不记录
     * @param cost       本次登出耗时（毫秒）
     */
    void recordLogoutLog(HttpServletRequest request, String loginType, LogoutType logoutType, UserResume resume, long cost);
}
