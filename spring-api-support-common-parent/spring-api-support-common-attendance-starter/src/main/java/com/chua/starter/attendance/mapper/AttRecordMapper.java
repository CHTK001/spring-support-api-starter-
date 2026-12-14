package com.chua.starter.attendance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.attendance.model.AttRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 打卡记录映射器。
 */
@Mapper
public interface AttRecordMapper extends BaseMapper<AttRecord> {
}
