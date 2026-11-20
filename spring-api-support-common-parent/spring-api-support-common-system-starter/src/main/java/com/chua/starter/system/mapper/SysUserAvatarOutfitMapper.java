package com.chua.starter.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.entity.system.SysUserAvatarOutfit;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户头像搭配方案 映射器
 *
 * @author CH
 * @since 4.0.0
 */
@Mapper
public interface SysUserAvatarOutfitMapper extends BaseMapper<SysUserAvatarOutfit> {
}
