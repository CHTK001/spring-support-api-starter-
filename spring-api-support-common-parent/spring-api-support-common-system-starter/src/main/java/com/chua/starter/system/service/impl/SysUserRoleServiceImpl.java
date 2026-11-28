package com.chua.starter.system.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.chua.starter.entity.system.SysUserRole;
import com.chua.starter.system.mapper.SysUserRoleMapper;
import com.chua.starter.system.service.SysUserRoleService;
import org.springframework.stereotype.Service;
/**
 *
 * @since 2024/8/7
 * @author CH
 */
@Service
public class SysUserRoleServiceImpl extends ServiceImpl<SysUserRoleMapper, SysUserRole> implements SysUserRoleService{
    @Override
    /**
     * 保存用户角色
    */
    public void saveUserRole(Integer sysUserId, String roleCode) {
        if (baseMapper.saveUserRole(sysUserId, roleCode) != 1) {
            throw new IllegalStateException("用户角色配置缺失或不唯一，无法完成注册");
        }
    }
}
