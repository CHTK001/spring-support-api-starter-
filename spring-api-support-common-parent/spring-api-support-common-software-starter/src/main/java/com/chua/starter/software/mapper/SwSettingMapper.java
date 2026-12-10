package com.chua.starter.software.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.software.entity.SwSetting;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SwSettingMapper
extends BaseMapper<SwSetting> {
}

