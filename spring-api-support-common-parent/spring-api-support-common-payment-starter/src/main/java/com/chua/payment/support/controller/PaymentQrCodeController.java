package com.chua.payment.support.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.payment.support.service.PaymentQrCodeService;
import com.chua.payment.support.vo.QrCodeResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.annotation.TokenForIgnore;
import com.chua.starter.common.support.api.permission.PermissionRules;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 待支付订单二维码：生成扫码内容，并提供钱包扫码确认。
 *
 * @author CH
 * @since 4.0.0.51
 */
@Tag(name = "订单二维码", description = "待支付订单生成二维码与钱包扫码确认")
@RestController
@RequestMapping("/qrcode")
@RequiredArgsConstructor
public class PaymentQrCodeController {

    /**
     * 二维码服务
     */
    private final PaymentQrCodeService paymentQrCodeService;

    /**
     * 为待支付订单生成扫码内容。
     *
     * @param orderNo 订单号
     * @return 二维码结果
     */
    @Operation(summary = "生成待支付订单二维码")
    @GetMapping("/generate")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<QrCodeResult> generate(@RequestParam String orderNo) {
        return ReturnResult.ok(paymentQrCodeService.generate(orderNo));
    }

    /**
     * 钱包扫码确认：浏览器扫码后访问该地址，校验一次性令牌并真实扣余额。
     *
     * <p>该端点由 OAuth 白名单放行（回调场景无登录令牌），安全由一次性 HMAC 令牌保证。</p>
     *
     * @param token 一次性扫码令牌
     * @return 确认后的订单号
     */
    @Operation(summary = "钱包扫码确认")
    @TokenForIgnore
    @GetMapping("/wallet/confirm")
    public ReturnResult<String> confirmWallet(@RequestParam String token) {
        return ReturnResult.ok(paymentQrCodeService.confirmWallet(token));
    }

    /**
     * 将扫码内容渲染为二维码 PNG，前端 {@code <img>} 直接展示，零二维码库依赖。
     *
     * @param codeUrl 扫码内容
     * @return PNG 图片
     */
    @Operation(summary = "生成二维码图片")
    @GetMapping(value = "/image", produces = MediaType.IMAGE_PNG_VALUE)
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ResponseEntity<byte[]> image(@RequestParam String codeUrl) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(paymentQrCodeService.renderPng(codeUrl));
    }
}
