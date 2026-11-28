package com.chua.starter.system.service.impl;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.message.StationMessage;
import com.chua.starter.common.support.message.StationMessageSender;
import com.chua.starter.entity.service.SysMessage;
import com.chua.starter.system.service.SysMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 系统消息中心对通用站内消息投递契约的适配器。
 */
@Component
@RequiredArgsConstructor
public class SystemStationMessageSender implements StationMessageSender {

    private final SysMessageService messageService;

    @Override
    public ReturnResult<Integer> broadcast(StationMessage message, List<Integer> targetUserIds) {
        if (message == null) {
            return ReturnResult.illegal("消息不能为空");
        }
        SysMessage entity = new SysMessage();
        entity.setSysMessageTitle(message.title());
        entity.setSysMessageContent(message.content());
        entity.setSysMessageType(message.type());
        entity.setSysMessageLevel(message.level());
        entity.setSysMessageChannel(message.channel());
        entity.setSysMessageSenderId(message.senderId());
        entity.setSysMessageSenderName(message.senderName());
        return messageService.broadcast(entity, targetUserIds);
    }
}
