package com.chua.starter.message.support.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.utils.CollectionUtils;
import com.chua.starter.entity.service.SysMessage;
import com.chua.starter.entity.system.SysMessageRecipient;
import com.chua.starter.message.support.mapper.SysMessageRecipientMapper;
import com.chua.starter.message.support.mapper.SysMessageStationMapper;
import com.chua.starter.message.support.pojo.MessageRecipientStatsVO;
import com.chua.starter.message.support.pojo.MessageStatisticVO;
import com.chua.starter.message.support.service.SysMessageStationService;
import com.chua.starter.mybatis.entity.Query;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 站内消息持久化服务实现
 *
 * <p>站内消息业务归 message 模块：消息本体、接收人送达/已读、分页、统计、撤回与删除
 * 全部由本服务完成。广播消息（receiverId=0）的已读状态按接收人逐条记录，
 * 避免一个用户已读影响其他接收人。系统侧仅保留兼容路由。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Service("messageStationService")
@RequiredArgsConstructor
public class SysMessageStationServiceImpl implements SysMessageStationService {

    /** 广播消息接收者标识 */
    private static final int BROADCAST_RECEIVER_ID = 0;

    private final SysMessageStationMapper messageMapper;
    private final SysMessageRecipientMapper recipientMapper;

    @Override
    public IPage<SysMessage> pageForUser(Integer sysUserId, long page, long pageSize) {
        int userId = sysUserId == null ? 0 : sysUserId;
        Page<SysMessage> pager = messageMapper.selectPage(new Page<>(Math.max(page, 1), Math.max(pageSize, 1)),
                Wrappers.<SysMessage>lambdaQuery()
                        .and(w -> w.eq(SysMessage::getSysMessageReceiverId, userId)
                                .or().eq(SysMessage::getSysMessageReceiverId, BROADCAST_RECEIVER_ID))
                        .eq(SysMessage::getSysMessageStatus, SysMessage.Status.SENT)
                        .orderByDesc(SysMessage::getSysMessageSendTime)
                        .orderByDesc(SysMessage::getSysMessageId));
        Set<Integer> readBroadcastIds = readBroadcastIds(userId);
        for (SysMessage message : pager.getRecords()) {
            if (message.getSysMessageReceiverId() != null
                    && message.getSysMessageReceiverId() == BROADCAST_RECEIVER_ID) {
                message.setSysMessageRead(readBroadcastIds.contains(message.getSysMessageId()) ? 1 : 0);
            }
        }
        return pager;
    }

    @Override
    public long countUnread(Integer sysUserId) {
        int userId = sysUserId == null ? 0 : sysUserId;
        long targeted = count(Wrappers.<SysMessage>lambdaQuery()
                .eq(SysMessage::getSysMessageReceiverId, userId)
                .eq(SysMessage::getSysMessageStatus, SysMessage.Status.SENT)
                .eq(SysMessage::getSysMessageRead, 0));
        Set<Integer> readBroadcastIds = readBroadcastIds(userId);
        List<Integer> broadcastIds = messageMapper.selectList(Wrappers.<SysMessage>lambdaQuery()
                        .select(SysMessage::getSysMessageId)
                        .eq(SysMessage::getSysMessageReceiverId, BROADCAST_RECEIVER_ID)
                        .eq(SysMessage::getSysMessageStatus, SysMessage.Status.SENT))
                .stream().map(SysMessage::getSysMessageId).toList();
        long broadcastUnread = broadcastIds.stream().filter(id -> !readBroadcastIds.contains(id)).count();
        return targeted + broadcastUnread;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReturnResult<Boolean> markRead(Integer sysUserId, Long lastId) {
        int userId = sysUserId == null ? 0 : sysUserId;
        String address = String.valueOf(userId);
        // 定向消息：直接更新消息本体
        com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysMessage> update =
                Wrappers.<SysMessage>lambdaUpdate()
                        .eq(SysMessage::getSysMessageReceiverId, userId)
                        .eq(SysMessage::getSysMessageStatus, SysMessage.Status.SENT)
                        .eq(SysMessage::getSysMessageRead, 0);
        if (lastId != null && lastId > 0) {
            update.le(SysMessage::getSysMessageId, lastId.intValue());
        }
        SysMessage patch = new SysMessage();
        patch.setSysMessageRead(1);
        patch.setSysMessageReadTime(LocalDateTime.now());
        messageMapper.update(patch, update);
        // 广播消息：按接收人写已读记录
        List<SysMessage> broadcasts = messageMapper.selectList(Wrappers.<SysMessage>lambdaQuery()
                .select(SysMessage::getSysMessageId)
                .eq(SysMessage::getSysMessageReceiverId, BROADCAST_RECEIVER_ID)
                .eq(SysMessage::getSysMessageStatus, SysMessage.Status.SENT)
                .le(lastId != null && lastId > 0, SysMessage::getSysMessageId, lastId == null ? null : lastId.intValue()));
        Set<Integer> alreadyRead = readBroadcastIds(userId);
        for (SysMessage message : broadcasts) {
            Integer id = message.getSysMessageId();
            if (id == null || alreadyRead.contains(id)) {
                continue;
            }
            SysMessageRecipient recipient = new SysMessageRecipient();
            recipient.setSysMessageId(id.longValue());
            recipient.setRecipientType(SysMessageRecipient.TYPE_USER);
            recipient.setRecipientAddress(address);
            recipient.setDeliveryStatus(SysMessageRecipient.DELIVERY_SENT);
            recipient.setReadStatus(SysMessageRecipient.READ_READ);
            recipient.setReadTime(LocalDateTime.now());
            recipientMapper.insert(recipient);
        }
        return ReturnResult.ok(true);
    }

    @Override
    public IPage<SysMessage> pageForAdmin(Query<SysMessage> query, SysMessage condition) {
        SysMessage c = condition == null ? new SysMessage() : condition;
        return messageMapper.selectPage(query.createPage(), Wrappers.<SysMessage>lambdaQuery()
                .like(StringUtils.isNotBlank(c.getSysMessageTitle()),
                        SysMessage::getSysMessageTitle, c.getSysMessageTitle())
                .eq(StringUtils.isNotBlank(c.getSysMessageType()),
                        SysMessage::getSysMessageType, c.getSysMessageType())
                .eq(c.getSysMessageStatus() != null, SysMessage::getSysMessageStatus, c.getSysMessageStatus())
                .eq(c.getSysMessageReceiverId() != null, SysMessage::getSysMessageReceiverId, c.getSysMessageReceiverId())
                .eq(StringUtils.isNotBlank(c.getSysMessageChannel()),
                        SysMessage::getSysMessageChannel, c.getSysMessageChannel())
                .orderByDesc(SysMessage::getSysMessageSendTime)
                .orderByDesc(SysMessage::getSysMessageId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReturnResult<SysMessage> sendMessage(SysMessage message) {
        if (message == null || StringUtils.isBlank(message.getSysMessageTitle())) {
            return ReturnResult.illegal("消息标题不能为空");
        }
        if (message.getSysMessageReceiverId() == null) {
            message.setSysMessageReceiverId(BROADCAST_RECEIVER_ID);
        }
        if (message.getSysMessageRead() == null) {
            message.setSysMessageRead(0);
        }
        message.setSysMessageId(null);
        message.setSysMessageSendTime(LocalDateTime.now());
        message.setSysMessageStatus(SysMessage.Status.SENT);
        return messageMapper.insert(message) > 0 ? ReturnResult.ok(message) : ReturnResult.error("发送消息失败");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveMessage(SysMessage message) {
        if (message != null) {
            messageMapper.insert(message);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReturnResult<Integer> broadcast(SysMessage message, List<Integer> targetUserIds) {
        if (message == null || StringUtils.isBlank(message.getSysMessageTitle())) {
            return ReturnResult.illegal("消息标题不能为空");
        }
        message.setSysMessageId(null);
        message.setSysMessageSendTime(LocalDateTime.now());
        message.setSysMessageStatus(SysMessage.Status.SENT);
        if (message.getSysMessageRead() == null) {
            message.setSysMessageRead(0);
        }
        int count = 0;
        if (CollectionUtils.isEmpty(targetUserIds)) {
            message.setSysMessageReceiverId(BROADCAST_RECEIVER_ID);
            messageMapper.insert(message);
            count = 1;
        } else {
            for (Integer userId : targetUserIds) {
                if (userId == null) {
                    continue;
                }
                messageMapper.insert(copyForReceiver(message, userId));
                count++;
            }
        }
        return count == 0 ? ReturnResult.error("发送消息失败") : ReturnResult.ok(count);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReturnResult<Boolean> recallMessage(Long sysMessageId) {
        if (sysMessageId == null) {
            return ReturnResult.illegal("消息ID不能为空");
        }
        SysMessage patch = new SysMessage();
        patch.setSysMessageId(sysMessageId.intValue());
        patch.setSysMessageStatus(SysMessage.Status.RECALLED);
        return ReturnResult.of(messageMapper.updateById(patch) > 0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReturnResult<Boolean> deleteMessage(List<Long> sysMessageIds) {
        if (CollectionUtils.isEmpty(sysMessageIds)) {
            return ReturnResult.illegal("消息ID不能为空");
        }
        List<Integer> ids = sysMessageIds.stream().map(Long::intValue).toList();
        if (!ids.isEmpty()) {
            recipientMapper.delete(Wrappers.<SysMessageRecipient>lambdaQuery()
                    .in(SysMessageRecipient::getSysMessageId, ids.stream().map(Integer::longValue).toList()));
        }
        return ReturnResult.of(messageMapper.deleteBatchIds(ids) > 0);
    }

    @Override
    public MessageStatisticVO statistic() {
        long total = count(Wrappers.<SysMessage>lambdaQuery());
        long read = count(Wrappers.<SysMessage>lambdaQuery().eq(SysMessage::getSysMessageRead, 1));
        long unread = count(Wrappers.<SysMessage>lambdaQuery().eq(SysMessage::getSysMessageRead, 0));
        return new MessageStatisticVO(total, read, unread);
    }

    @Override
    public MessageRecipientStatsVO recipientStats(Long sysMessageId) {
        if (sysMessageId == null) {
            return new MessageRecipientStatsVO(0, 0, 0, 0, 0, Collections.emptyList(), Collections.emptyList());
        }
        List<SysMessageRecipient> list = recipientMapper.selectList(
                Wrappers.<SysMessageRecipient>lambdaQuery()
                        .eq(SysMessageRecipient::getSysMessageId, sysMessageId));
        long sent = list.stream().filter(r -> SysMessageRecipient.DELIVERY_SENT.equals(r.getDeliveryStatus())).count();
        long failed = list.stream().filter(r -> SysMessageRecipient.DELIVERY_FAILED.equals(r.getDeliveryStatus())).count();
        long read = list.stream().filter(r -> SysMessageRecipient.READ_READ.equals(r.getReadStatus())).count();
        List<String> delivered = list.stream()
                .filter(r -> SysMessageRecipient.DELIVERY_SENT.equals(r.getDeliveryStatus()))
                .map(SysMessageRecipient::getRecipientAddress).toList();
        List<String> readList = list.stream()
                .filter(r -> SysMessageRecipient.READ_READ.equals(r.getReadStatus()))
                .map(SysMessageRecipient::getRecipientAddress).toList();
        return new MessageRecipientStatsVO(list.size(), sent, failed, read,
                list.size() - read, delivered, readList);
    }

    @Override
    public void saveRecipient(SysMessageRecipient recipient) {
        if (recipient != null) {
            recipientMapper.insert(recipient);
        }
    }

    /**
     * 统计当前用户对广播消息的已读消息ID集合
     */
    private Set<Integer> readBroadcastIds(int userId) {
        List<SysMessageRecipient> rows = recipientMapper.selectList(
                Wrappers.<SysMessageRecipient>lambdaQuery()
                        .eq(SysMessageRecipient::getRecipientType, SysMessageRecipient.TYPE_USER)
                        .eq(SysMessageRecipient::getRecipientAddress, String.valueOf(userId))
                        .eq(SysMessageRecipient::getReadStatus, SysMessageRecipient.READ_READ));
        return rows.stream()
                .filter(r -> r.getSysMessageId() != null)
                .map(r -> r.getSysMessageId().intValue())
                .collect(Collectors.toCollection(HashSet::new));
    }

    /**
     * 通用计数
     */
    private long count(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysMessage> wrapper) {
        Long c = messageMapper.selectCount(wrapper);
        return c == null ? 0L : c;
    }

    /**
     * 复制消息体并设置指定接收者
     */
    private SysMessage copyForReceiver(SysMessage source, Integer receiverId) {
        SysMessage row = new SysMessage();
        row.setSysMessageTitle(source.getSysMessageTitle());
        row.setSysMessageContent(source.getSysMessageContent());
        row.setSysMessageType(source.getSysMessageType());
        row.setSysMessageLevel(source.getSysMessageLevel());
        row.setSysMessageChannel(source.getSysMessageChannel());
        row.setSysMessageSenderId(source.getSysMessageSenderId());
        row.setSysMessageSenderName(source.getSysMessageSenderName());
        row.setSysMessageReceiverId(receiverId);
        row.setSysMessageRead(0);
        row.setSysMessageSendTime(source.getSysMessageSendTime());
        row.setSysMessageExpireTime(source.getSysMessageExpireTime());
        row.setSysMessageBizType(source.getSysMessageBizType());
        row.setSysMessageBizId(source.getSysMessageBizId());
        row.setSysMessageUrl(source.getSysMessageUrl());
        row.setSysMessageExtra(source.getSysMessageExtra());
        row.setSysMessageStatus(SysMessage.Status.SENT);
        return row;
    }
}
