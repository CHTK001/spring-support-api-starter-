package com.chua.starter.acme.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.acme.support.entity.MonitorAcmeOrder;
import org.apache.ibatis.annotations.Mapper;

/**
 * ACME 订单 映射器，提供 监控_acme_订单 表的基础增删改查能力。
 *
 * @since 2025-10-17
 * @author CH
 */
@Mapper
public interface MonitorAcmeOrderMapper extends BaseMapper<MonitorAcmeOrder> {
}
