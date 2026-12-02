package com.chua.starter.message.support.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.entity.service.SysMessage;
import com.chua.starter.message.support.pojo.MessageRecipientStatsVO;
import com.chua.starter.message.support.pojo.MessageStatisticVO;
import com.chua.starter.mybatis.entity.Query;

import java.util.List;

/**
 * 站内消息持久化服务
 *
 * <p>站内消息业务归 message 模块：消息本体、接收人送达/已读、分页、统计、撤回与删除
 * 全部在本服务内完成。广播消息（receiverId=0）的已读状态按接收人逐条记录，
 * 避免一个用户已读影响其他接收人。系统侧仅保留兼容路由，不再持有本业务的实现。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public interface SysMessageStationService {

    /**
     * 当前用户站内消息分页（含每用户已读状态）
     *
     * @param sysUserId 当前用户标识
     * @param page      页码
     * @param pageSize  每页条数
     * @return 消息分页
     */
    IPage<SysMessage> pageForUser(Integer sysUserId, long page, long pageSize);

    /**
     * 当前用户未读数
     *
     * @param sysUserId 当前用户标识
     * @return 未读条数
     */
    long countUnread(Integer sysUserId);

    /**
     * 标记已读（lastId 为空标记全部，否则标记 id &lt;= lastId）
     *
     * @param sysUserId 当前用户标识
     * @param lastId    已读游标，可空
     * @return 处理结果
     */
    ReturnResult<Boolean> markRead(Integer sysUserId, Long lastId);

    /**
     * 管理端分页
     *
     * @param query     分页参数
     * @param condition 查询条件
     * @return 消息分页
     */
    IPage<SysMessage> pageForAdmin(Query<SysMessage> query, SysMessage condition);

    /**
     * 管理员发送消息
     *
     * @param message 消息体
     * @return 发送后的消息
     */
    ReturnResult<SysMessage> sendMessage(SysMessage message);

    /**
     * 留一条站内消息记录（邮件/短信推送留痕）
     *
     * @param message 消息体
     */
    void saveMessage(SysMessage message);

    /**
     * 广播/定向发送
     *
     * @param message       消息体
     * @param targetUserIds 目标用户，为空表示全局广播
     * @return 创建的消息条数
     */
    ReturnResult<Integer> broadcast(SysMessage message, List<Integer> targetUserIds);

    /**
     * 撤回消息
     *
     * @param sysMessageId 消息ID
     * @return 处理结果
     */
    ReturnResult<Boolean> recallMessage(Long sysMessageId);

    /**
     * 批量删除消息（同时清理接收人记录）
     *
     * @param sysMessageIds 消息ID集合
     * @return 处理结果
     */
    ReturnResult<Boolean> deleteMessage(List<Long> sysMessageIds);

    /**
     * 消息统计（总数/已读/未读）
     *
     * @return 统计结果
     */
    MessageStatisticVO statistic();

    /**
     * 接收人送达/已读统计
     *
     * @param sysMessageId 消息ID
     * @return 统计结果
     */
    MessageRecipientStatsVO recipientStats(Long sysMessageId);

    /**
     * 写一条接收人送达记录（邮件/短信推送留痕）
     *
     * @param recipient 接收人记录
     */
    void saveRecipient(com.chua.starter.entity.system.SysMessageRecipient recipient);
}
