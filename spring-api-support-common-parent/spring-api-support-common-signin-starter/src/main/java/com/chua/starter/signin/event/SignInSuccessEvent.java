package com.chua.starter.signin.event;

import com.chua.starter.signin.dto.SignInResultDTO;

/**
 * 签到成功事件
 *
 * <p>签到成功后由 {@link com.chua.starter.signin.service.SignInService} 发布。
 * 需要即时通知的消费方（前端推送、消息中心、积分中心等）通过
 * {@link org.springframework.context.event.EventListener} 订阅本事件，
 * 签到模块自身不绑定任何具体推送实现。</p>
 *
 * @param userId 签到用户标识
 * @param result 签到结果（连续天数、本次积分、累计积分等）
 * @author CH
 * @since 4.0.0.51
 */
public record SignInSuccessEvent(Long userId, SignInResultDTO result) {
}
