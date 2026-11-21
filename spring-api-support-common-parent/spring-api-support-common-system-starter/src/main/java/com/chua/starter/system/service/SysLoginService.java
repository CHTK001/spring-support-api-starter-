package com.chua.starter.system.service;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.oauth.client.support.enums.LogoutType;
import com.chua.starter.oauth.client.support.provider.LoginData;
import com.chua.starter.oauth.client.support.provider.ThirdLoginData;
import com.chua.starter.oauth.client.support.user.LoginAuthResult;
import com.chua.starter.oauth.client.support.user.UserResume;
import com.chua.starter.system.pojo.RefreshToken;
import com.chua.starter.system.pojo.ThirdBindCompleteRequest;
import com.chua.starter.system.pojo.ThirdBindPendingVO;
import com.chua.starter.system.pojo.ThirdPartyUnbindRequest;
import com.chua.starter.system.pojo.LoginResult;
import com.chua.starter.system.pojo.UserInfoVO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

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
     * 为已绑定三方身份的本地用户签发访问令牌。
     *
     * <p>static 协议下 AuthClientExecute 的静态账号链路只认 {@code plugin.oauth.temp.user}
     * 配置的账号，三方登录对应的本地用户不在该名单里，必须复用与密码登录同源的
     * {@link #issueLocalToken(SysUser)}；远程协议（http 等）仍经 OAuth 服务器按用户标识签发。</p>
     *
     * @param userId    本地用户 ID
     * @param thirdType 三方平台类型（gitee / wechat / ...），写入令牌便于用量归因
     * @param request   HTTP 请求
     * @return 登录认证结果，用户不存在或签发失败返回 {@code null}
     */
    LoginAuthResult issueThirdPartyToken(Integer userId, String thirdType, HttpServletRequest request);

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
     * 第三方登录授权码
     *
     * @param loginData 登录数据
     * @param request   请求
     * @param response  响应
     * @return 授权码
     */
    ReturnResult<String> thirdLoginCode(ThirdLoginData loginData, HttpServletRequest request, HttpServletResponse response);

    /**
     * 第三方绑定授权码
     *
     * @param loginData 登录数据
     * @param request   请求
     * @param response  响应
     * @return 授权码
     */
    ReturnResult<String> thirdBindCode(ThirdLoginData loginData, HttpServletRequest request, HttpServletResponse response);

    /**
     * 获取第三方绑定信息
     *
     * @param userId 用户标识
     * @return 绑定信息
     */
    ReturnResult<List<String>> thirdBindInfo(String userId);

    /**
     * 第三方解绑
     *
     * @param userId                    用户标识
     * @param thirdPartyUnbindRequest   解绑请求
     * @return 解绑结果
     */
    ReturnResult<Boolean> thirdUnbind(String userId, ThirdPartyUnbindRequest thirdPartyUnbindRequest);

    /**
     * 三方登录换票：用回调带回的 redirectParam（AES 密文 + 一次性 nonce）换取登录结果
     *
     * <p>凭证一次一用：兑换时先核销 nonce 再解密，失败或重复兑换均返回错误。</p>
     *
     * @param redirectParam 回调带回的加密凭证
     * @return 登录结果
     */
    ReturnResult<LoginResult> thirdLoginExchange(String redirectParam);

    /**
     * 查询三方待绑定身份（不核销凭证，绑定完成时才一次性消费）
     *
     * @param bindToken 回调带回的待绑定凭证
     * @return 待绑定的三方身份
     */
    ReturnResult<ThirdBindPendingVO> thirdBindPending(String bindToken);

    /**
     * 三方账号绑定完成：核销 bindToken，校验本地账号密码后落绑定关系并签发登录结果
     *
     * <p>三方账号必须已绑定本地账号才可登录；未绑定时由前端绑定页提交本地账密，
     * 核验通过即完成绑定并直接签发登录结果（先绑定后发 token，不预发令牌）。</p>
     *
     * @param bindRequest 绑定请求（bindToken + 本地账号密码）
     * @param request     HTTP 请求
     * @param response    HTTP 响应
     * @return 登录结果
     */
    ReturnResult<LoginResult> thirdBindComplete(ThirdBindCompleteRequest bindRequest, HttpServletRequest request, HttpServletResponse response);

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
