package com.chua.starter.software.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.software.entity.SwVersion;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SwVersionMapper
extends BaseMapper<SwVersion> {
}

