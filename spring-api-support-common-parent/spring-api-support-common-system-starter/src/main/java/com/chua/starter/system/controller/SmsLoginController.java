package com.chua.starter.system.controller;

import com.chua.common.support.annotation.Ignore;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.sso.pojo.LoginResult;
import com.chua.starter.system.pojo.SmsCodeRequest;
import com.chua.starter.system.pojo.SmsLoginRequest;
import com.chua.starter.system.pojo.verify.VerifyCodeSentVO;
import com.chua.starter.system.service.SmsCodeService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 短信验证码登录控制器
 * <p>提供短信验证码发送和登录接口</p>
 *
 * @since 2024/12/11
 * @author CH
 */
@Slf4j
@RestController
@Api(tags = "短信验证码登录")
@Tag(name = "短信验证码登录")
@RequestMapping("/v2/sms")
@RequiredArgsConstructor
public class SmsLoginController {

    /**
     * SMS代码服务
    */
    private final SmsCodeService smsCodeService;

    /**
     * 第三方人机验证闸门（未接入时恒放行）
     */
    private final com.chua.starter.system.support.ThirdPartyCaptchaGate thirdPartyCaptchaGate;

    /**
     * 发送短信验证码
     *
     * @param request 发送请求
     * @return 发送结果
     */
    @Ignore
    @PostMapping("/send")
    @ApiOperation("发送短信验证码")
    @Operation(summary = "发送短信验证码")
    public ReturnResult<VerifyCodeSentVO> sendCode(@Valid @RequestBody SmsCodeRequest request,
                                                   HttpServletRequest httpRequest) {
        log.debug("发送短信验证码请求: phone={}, bizType={}", request.phone(), request.bizType());
        String captchaError = thirdPartyCaptchaGate.checkCodeSend(httpRequest);
        if (captchaError != null) {
            return ReturnResult.error(captchaError);
        }
        return smsCodeService.sendCode(request);
    }

    /**
     * 短信验证码登录
     *
     * @param request     登录请求
     * @param httpRequest HTTP请求
     * @param response    HTTP响应
     * @return 登录结果
     */
    @Ignore
    @PostMapping("/login")
    @ApiOperation("短信验证码登录")
    @Operation(summary = "短信验证码登录")
    public ReturnResult<LoginResult> login(@Valid @RequestBody SmsLoginRequest request,
                                           HttpServletRequest httpRequest,
                                           HttpServletResponse response) {
        log.debug("短信验证码登录请求: phone={}", request.phone());
        String captchaError = thirdPartyCaptchaGate.checkLogin(httpRequest);
        if (captchaError != null) {
            return ReturnResult.error(captchaError);
        }
        return smsCodeService.login(request, httpRequest, response);
    }
}
