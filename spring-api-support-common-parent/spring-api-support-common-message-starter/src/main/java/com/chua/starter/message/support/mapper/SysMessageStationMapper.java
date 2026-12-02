package com.chua.starter.message.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.entity.service.SysMessage;
import org.apache.ibatis.annotations.Mapper;

/**
 * 站内消息映射器
 *
 * <p>站内消息业务归 message 模块，表结构与实体沿用共享实体层。
 * 系统侧仅保留兼容路由，不再持有本表的持久层实现。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Mapper
public interface SysMessageStationMapper extends BaseMapper<SysMessage> {
}
