package com.chua.starter.system.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.entity.service.SysMessage;
import com.chua.starter.message.support.service.SysMessageStationService;
import com.chua.starter.mybatis.entity.Query;
import com.chua.starter.system.pojo.message.MessageStatisticVO;
import com.chua.starter.system.service.SysMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 系统消息服务实现（兼容门面）
 *
 * <p>站内消息业务归 message 模块，本实现只保留系统侧既有调用签名，
 * 全部委托给 {@link SysMessageStationService}，自身不持有 mapper，
 * 避免与消息模块重复实现同一业务（R1）。</p>
 *
 * @since 4.0.0.42
 * @author CH
 */
@Service
@RequiredArgsConstructor
public class SysMessageServiceImpl implements SysMessageService {

    private final SysMessageStationService stationService;

    @Override
    public IPage<SysMessage> pageForUser(Integer sysUserId, long page, long pageSize) {
        return stationService.pageForUser(sysUserId, page, pageSize);
    }

    @Override
    public long countUnread(Integer sysUserId) {
        return stationService.countUnread(sysUserId);
    }

    @Override
    public ReturnResult<Boolean> markRead(Integer sysUserId, Long lastId) {
        return stationService.markRead(sysUserId, lastId);
    }

    @Override
    public IPage<SysMessage> pageForAdmin(Query<SysMessage> query, SysMessage condition) {
        return stationService.pageForAdmin(query, condition);
    }

    @Override
    public ReturnResult<SysMessage> sendMessage(SysMessage message) {
        return stationService.sendMessage(message);
    }

    @Override
    public boolean save(SysMessage message) {
        stationService.saveMessage(message);
        return message != null && message.getSysMessageId() != null;
    }

    @Override
    public ReturnResult<Boolean> recallMessage(Long sysMessageId) {
        return stationService.recallMessage(sysMessageId);
    }

    @Override
    public ReturnResult<Boolean> deleteMessage(List<Long> sysMessageIds) {
        return stationService.deleteMessage(sysMessageIds);
    }

    @Override
    public ReturnResult<Integer> broadcast(SysMessage message, List<Integer> targetUserIds) {
        return stationService.broadcast(message, targetUserIds);
    }

    @Override
    public MessageStatisticVO statistic() {
        com.chua.starter.message.support.pojo.MessageStatisticVO stat = stationService.statistic();
        return new MessageStatisticVO(stat.total(), stat.read(), stat.unread());
    }
}
