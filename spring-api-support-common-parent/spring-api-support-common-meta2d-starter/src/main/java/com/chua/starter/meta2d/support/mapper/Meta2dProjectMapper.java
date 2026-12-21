package com.chua.starter.meta2d.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.meta2d.support.entity.Meta2dProject;
import org.apache.ibatis.annotations.Mapper;

/**
 * Meta2D 画布工程 Mapper。
 *
 * @since 4.0.0.51
 * @author CH
 */
@Mapper
public interface Meta2dProjectMapper extends BaseMapper<Meta2dProject> {
}
