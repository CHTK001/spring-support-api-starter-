package com.chua.payment.support.service.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 凭据自检结论分类器测试：纯函数，覆盖真实出现过的四类文案。
 *
 * <p>重点钉住两条历史缺陷：① TLS 证书失败曾被误判为「凭据通过」；
 * ② 上游「系统异常」曾被当成「探测单已被受理」。两条都必须归到失败类。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
class ChannelProbeClassifierTest {

    @Test
    @DisplayName("TLS/证书失败归网络错误，且优先于凭据特征词")
    void tlsFailureIsNetworkError() {
        String text = "支付宝查单失败: javax.net.ssl.SSLHandshakeException: "
                + "(certificate_expired) PKIX path validation failed";

        assertEquals(ChannelProbeClassifier.NETWORK_ERROR,
                ChannelProbeClassifier.classify(text, true));
    }

    @Test
    @DisplayName("签名/私钥错误归凭据无效")
    void signatureFailureIsCredentialInvalid() {
        String text = "支付宝查单失败: com.alipay.api.AlipayApiException: RSA2签名遭遇异常，"
                + "请检查私钥格式是否正确。java.security.InvalidKeyException: Unable to decode key content";

        assertEquals(ChannelProbeClassifier.CREDENTIAL_INVALID,
                ChannelProbeClassifier.classify(text, true));
    }

    @Test
    @DisplayName("订单不存在仍算凭据可用（探测单被受理）")
    void orderNotFoundIsOk() {
        assertEquals(ChannelProbeClassifier.OK,
                ChannelProbeClassifier.classify("交易不存在", true));
    }

    @Test
    @DisplayName("上游系统异常归 UNAVAILABLE，不能算凭据通过")
    void upstreamSystemErrorIsUnavailable() {
        assertEquals(ChannelProbeClassifier.UNAVAILABLE,
                ChannelProbeClassifier.classify("系统异常", true));
        assertEquals(ChannelProbeClassifier.UNAVAILABLE,
                ChannelProbeClassifier.classify("支付宝查单失败: 系统繁忙，请稍后重试", true));
    }

    @Test
    @DisplayName("已知上游错误码归 UNAVAILABLE")
    void upstreamErrorCodesAreUnavailable() {
        assertEquals(ChannelProbeClassifier.UNAVAILABLE,
                ChannelProbeClassifier.classify("sub_code=isp.unknow-error", true));
        assertEquals(ChannelProbeClassifier.UNAVAILABLE,
                ChannelProbeClassifier.classify("service unavailable", true));
    }

    @Test
    @DisplayName("异常分支的不可判定错误归 PARAM_INVALID")
    void unknownExceptionIsParamInvalid() {
        assertEquals(ChannelProbeClassifier.PARAM_INVALID,
                ChannelProbeClassifier.classify("something odd", false));
        assertEquals(ChannelProbeClassifier.PARAM_INVALID,
                ChannelProbeClassifier.classify(null, false));
        assertEquals(ChannelProbeClassifier.OK,
                ChannelProbeClassifier.classify(null, true));
    }
}
