package com.chua.starter.system.pojo.message;

import java.util.List;

/**
 * 站内消息接收人统计
 *
 * <p>替代原先 {@code SysMessagePushServiceImpl#recipientStats} 返回的
 * {@code Map<String, Object>}，字段名与顺序沿用原 {@code put}：
 * total / sent / failed / read / unread / deliveredRecipients / readRecipients，
 * 保证前端与既有调用方的 JSON 形状不变。</p>
 *
 * @param total               接收人总数
 * @param sent                投递成功人数
 * @param failed              投递失败人数
 * @param read                已读人数
 * @param unread              未读人数，等于 {@code total - read}
 * @param deliveredRecipients 投递成功的接收人地址列表
 * @param readRecipients      已读的接收人地址列表
 *
 * @since 4.0.0
 * @author CH
 */
public record MessageRecipientStatsVO(
        int total,
        long sent,
        long failed,
        long read,
        long unread,
        List<String> deliveredRecipients,
        List<String> readRecipients
) {
}
