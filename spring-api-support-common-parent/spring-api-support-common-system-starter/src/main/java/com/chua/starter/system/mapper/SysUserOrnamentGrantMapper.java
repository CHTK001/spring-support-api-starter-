package com.chua.starter.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.entity.system.SysUserOrnamentGrant;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户饰品领取记录 映射器
 *
 * @author CH
 * @since 4.0.0
 */
@Mapper
public interface SysUserOrnamentGrantMapper extends BaseMapper<SysUserOrnamentGrant> {
}
