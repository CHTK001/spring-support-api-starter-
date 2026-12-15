package com.chua.starter.system.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.api.annotation.TokenForIgnore;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.oauth.client.support.constants.AuthConstant;
import com.chua.starter.sso.pojo.LoginResult;
import com.chua.starter.system.mapper.SysUserMapper;
import com.chua.starter.system.pojo.verify.VerifyCodeSentVO;
import com.chua.starter.system.service.SecondFactorService;
import com.chua.starter.system.service.SysLoginService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 二次认证公开入口，凭服务端挑战而非正式登录令牌访问。
 * @author CH
 */
@RestController
@RequestMapping("/v2/user/login/second-factor")
@RequiredArgsConstructor
public class SecondFactorController {
    /** 挑战与短信投递。 */
    private final SecondFactorService secondFactorService;
    /** 完成认证后统一签发。 */
    private final SysLoginService sysLoginService;
    /** 就绪检查取启用用户。 */
    private final SysUserMapper sysUserMapper;

    /**
     * 向挑战关联的手机号发送短信。
     * @param request 挑战凭证
     * @return 真实短信发送结果
     */
    @TokenForIgnore
    @PostMapping("/send")
    public ReturnResult<VerifyCodeSentVO> send(@Valid @RequestBody SendRequest request) {
        return secondFactorService.send(request.challengeToken());
    }

    /**
     * 完成短信验证后签发正式登录态。
     * @param request 挑战与验证码
     * @param response 认证 Cookie 响应
     * @return 登录结果
     */
    @TokenForIgnore
    @PostMapping("/complete")
    public ReturnResult<LoginResult> complete(@Valid @RequestBody CompleteRequest request, HttpServletResponse response) {
        return sysLoginService.completeSecondFactor(request.challengeToken(), request.code(), response);
    }

    /**
     * 就绪检查（仅管理员）：汇总当前渠道下全部启用用户是否都已绑可用目标。
     * @return 开关/渠道/结论与未就绪用户名单
     */
    @Permission(role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    @GetMapping("/readiness")
    public ReturnResult<SecondFactorService.Readiness> readiness() {
        List<SysUser> users = sysUserMapper.selectList(null);
        if (users != null) {
            users.removeIf(u -> u == null
                    || u.getSysUserStatus() == null || u.getSysUserStatus() != 1
                    || (u.getSysUserDelete() != null && u.getSysUserDelete() != 0));
        }
        return ReturnResult.ok(secondFactorService.readiness(users));
    }

    /** @param challengeToken 服务端签发的挑战 */
    public record SendRequest(@NotBlank @Size(max = 100) String challengeToken) {
    }

    /**
     * @param challengeToken 服务端签发的挑战
     * @param code 验证码：短信为纯数字、邮箱为字母数字混排（统一转大写）
     */
    public record CompleteRequest(@NotBlank @Size(max = 100) String challengeToken,
                                  @NotBlank @Pattern(regexp = "[A-Za-z0-9]{4,6}") String code) {
    }
}
