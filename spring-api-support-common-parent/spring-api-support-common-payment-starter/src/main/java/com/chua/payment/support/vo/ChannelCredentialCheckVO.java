package com.chua.payment.support.vo;

import java.time.LocalDateTime;

/**
 * 渠道凭据自检结果（只读探测，不下单、不落库）
 *
 * @param channelId   渠道标识
 * @param channelType 渠道类型
 * @param channelSubType 渠道子类型
 * @param category    结论分类：OK-凭据可用/ORDER_NOT_FOUND-凭据已通过仅订单不存在/PARAM_INVALID-参数或配置不完整/CREDENTIAL_INVALID-签名或证书不匹配/NETWORK_ERROR-网络不可达/UNSUPPORTED-该渠道暂不支持自检
 * @param message     人可读结论（不含密钥原文）
 * @param checkedAt   检测时间
 * @author CH
 * @since 4.0.0
 */
public record ChannelCredentialCheckVO(
        Long channelId,
        String channelType,
        String channelSubType,
        String category,
        String message,
        LocalDateTime checkedAt) {
}
