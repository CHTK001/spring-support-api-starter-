package com.chua.starter.attendance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.attendance.model.AttRule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 打卡规则映射器。
 */
@Mapper
public interface AttRuleMapper extends BaseMapper<AttRule> {
}
