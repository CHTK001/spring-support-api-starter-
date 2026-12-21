package com.chua.starter.meta2d.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.meta2d.support.entity.Meta2dBinding;
import org.apache.ibatis.annotations.Mapper;

/**
 * Meta2D 图元绑定 Mapper。
 *
 * @since 4.0.0.51
 * @author CH
 */
@Mapper
public interface Meta2dBindingMapper extends BaseMapper<Meta2dBinding> {
}
