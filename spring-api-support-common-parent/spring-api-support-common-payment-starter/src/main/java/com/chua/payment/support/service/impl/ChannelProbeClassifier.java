package com.chua.payment.support.service.impl;

import org.springframework.util.StringUtils;

import java.util.regex.Pattern;

/**
 * 渠道凭据自检的结论分类器（纯函数，便于单元测试）。
 *
 * <p>顺序不可调换：网络/TLS 优先，其次凭据被拒，再判「上游系统异常」，最后才是受理成功。
 * 先判凭据会把 TLS 证书失败误报成「凭据通过」（2026-12-16 支付宝沙箱实证）；
 * 不判系统异常则会把上游 `系统异常` 当成「探测单已被受理」（2026-12-17 实证）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
final class ChannelProbeClassifier {

    /**
     * 结论：凭据可用（探测单被上游受理）。
     */
    static final String OK = "OK";

    /**
     * 结论：无法连接上游（网络/TLS）。
     */
    static final String NETWORK_ERROR = "NETWORK_ERROR";

    /**
     * 结论：上游拒绝签名或凭据。
     */
    static final String CREDENTIAL_INVALID = "CREDENTIAL_INVALID";

    /**
     * 结论：上游可达但自身异常，无法判定凭据。
     */
    static final String UNAVAILABLE = "UNAVAILABLE";

    /**
     * 结论：不可判定的错误。
     */
    static final String PARAM_INVALID = "PARAM_INVALID";

    private static final Pattern NETWORK = Pattern.compile(
            "(?i)(timeout|timed out|超时|connect|连接|unknown host|unreachable|ssl|tls|pkix|certificate"
                    + "|handshake|证书过期|refused|no route)");

    private static final Pattern CREDENTIAL = Pattern.compile(
            "(?i)(sign|签名|invalid app|appid|应用id|应用 id|密钥|私钥|证书|credential|unauthorized|401|403)");

    private static final Pattern UPSTREAM_UNAVAILABLE = Pattern.compile(
            "(?i)(系统异常|系统繁忙|服务暂不可用|稍后重试|unknown-error|unknow-error"
                    + "|isv\\.unknown|aop\\.unknown|isp\\.unknown|service unavailable"
                    + "|gateway timeout|bad gateway)");

    private ChannelProbeClassifier() {
    }

    /**
     * 归类自检探测的返回文本。
     *
     * @param text       上游返回或异常文案
     * @param fromResult true=来自上游响应；false=业务体抛异常
     * @return 结论分类
     */
    static String classify(String text, boolean fromResult) {
        if (matchesNetworkError(text)) {
            return NETWORK_ERROR;
        }
        if (matchesCredentialError(text)) {
            return CREDENTIAL_INVALID;
        }
        if (matchesUpstreamUnavailable(text)) {
            return UNAVAILABLE;
        }
        return fromResult ? OK : PARAM_INVALID;
    }

    /**
     * 是否为网络/TLS 类失败。
     *
     * @param text 文案
     * @return 命中返回 true
     */
    static boolean matchesNetworkError(String text) {
        return matches(NETWORK, text);
    }

    /**
     * 是否为签名/凭据被拒。
     *
     * @param text 文案
     * @return 命中返回 true
     */
    static boolean matchesCredentialError(String text) {
        return matches(CREDENTIAL, text);
    }

    /**
     * 是否为上游自身系统异常（非凭据、非网络）。
     *
     * @param text 文案
     * @return 命中返回 true
     */
    static boolean matchesUpstreamUnavailable(String text) {
        return matches(UPSTREAM_UNAVAILABLE, text);
    }

    private static boolean matches(Pattern pattern, String text) {
        return StringUtils.hasText(text) && pattern.matcher(text).find();
    }
}
