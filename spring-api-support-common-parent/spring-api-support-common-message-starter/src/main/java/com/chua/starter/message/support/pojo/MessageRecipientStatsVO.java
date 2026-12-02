package com.chua.starter.message.support.pojo;

import java.util.List;

/**
 * 站内消息接收人统计
 *
 * <p>字段名与系统侧历史 VO 保持一致，保证 JSON 形状不变。</p>
 *
 * @param total               接收人总数
 * @param sent                投递成功人数
 * @param failed              投递失败人数
 * @param read                已读人数
 * @param unread              未读人数
 * @param deliveredRecipients 投递成功的接收人地址列表
 * @param readRecipients      已读的接收人地址列表
 *
 * @author CH
 * @since 4.0.0.51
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
