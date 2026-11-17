package com.chua.starter.tenant.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.tenant.entity.SysServiceMenu;
import org.apache.ibatis.annotations.Mapper;

/**
 * 服务菜单/按钮配置 映射器接口
 *
 * @since 4.0.0.51
 * @author CH
 */
@Mapper
public interface SysServiceMenuMapper extends BaseMapper<SysServiceMenu> {
}
