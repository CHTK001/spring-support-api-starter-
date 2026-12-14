package com.chua.starter.attendance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.attendance.model.AttSchedule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 排班映射器。
 */
@Mapper
public interface AttScheduleMapper extends BaseMapper<AttSchedule> {
}
