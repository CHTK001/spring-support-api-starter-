package com.chua.payment.support.vo;

import java.io.Serializable;

/**
 * 支付宝接入参数 VO（平台默认值）。
 *
 * <p>应用私钥不出响应，只回传是否已配置。</p>
 *
 * @param appId                支付宝应用 APPID
 * @param privateKeyConfigured 应用私钥是否已配置
 * @param publicKey            支付宝公钥
 * @param sandbox              平台默认是否走沙箱网关
 * @param serverUrl            网关地址（留空按沙箱开关解析）
 * @param signType             签名类型
 * @param charset              报文字符集
 * @param format               报文格式
 * @param connectTimeout       连接超时毫秒
 * @param readTimeout          读取超时毫秒
 * @param keepAliveDuration    连接保活毫秒
 * @author CH
 * @since 4.0.0.51
 */
public record AlipaySettingsVO(
        String appId,
        boolean privateKeyConfigured,
        String publicKey,
        boolean sandbox,
        String serverUrl,
        String signType,
        String charset,
        String format,
        Integer connectTimeout,
        Integer readTimeout,
        Long keepAliveDuration) implements Serializable {

    private static final long serialVersionUID = 1L;
}
