package com.chua.payment.support.vo;

/**
 * 订单渠道报文视图（详情抽屉「渠道报文」区数据源；密钥已在服务端脱敏）。
 *
 * @param thirdPartyOrderNo 渠道交易号（微信 transaction_id 等）
 * @param channelType 渠道类型
 * @param channelSubType 渠道子类型
 * @param latestRequestPayload 最近一笔流水请求报文（已脱敏）
 * @param latestResponsePayload 最近一笔流水响应报文（已脱敏）
 * @param latestTransactionNo 最近一笔流水号
 * @param latestTransactionType 最近一笔流水类型
 * @author CH
 * @since 4.0.0
 */
public record OrderChannelPayloadVO(
        String thirdPartyOrderNo,
        String channelType,
        String channelSubType,
        String latestRequestPayload,
        String latestResponsePayload,
        String latestTransactionNo,
        String latestTransactionType) {
}
