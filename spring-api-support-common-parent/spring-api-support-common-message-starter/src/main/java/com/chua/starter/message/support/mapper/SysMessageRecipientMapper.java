package com.chua.starter.message.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.entity.system.SysMessageRecipient;
import org.apache.ibatis.annotations.Mapper;

/**
 * 消息接收人送达/已读映射器
 *
 * <p>广播消息的已读状态按接收人逐条记录，避免一个用户已读影响其他接收人。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Mapper
public interface SysMessageRecipientMapper extends BaseMapper<SysMessageRecipient> {
}
