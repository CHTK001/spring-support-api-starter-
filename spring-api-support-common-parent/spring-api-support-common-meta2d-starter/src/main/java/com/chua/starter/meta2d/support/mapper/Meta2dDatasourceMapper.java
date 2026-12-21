package com.chua.starter.meta2d.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.meta2d.support.entity.Meta2dDatasource;
import org.apache.ibatis.annotations.Mapper;

/**
 * Meta2D 数据源台账 Mapper。
 *
 * @since 4.0.0.51
 * @author CH
 */
@Mapper
public interface Meta2dDatasourceMapper extends BaseMapper<Meta2dDatasource> {
}
