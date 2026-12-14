package com.chua.starter.system.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.system.model.user.SysUserQuery;
import com.chua.starter.entity.system.SysUser;
import com.chua.starter.system.pojo.menu.SysMiniMenuVO;
import com.chua.starter.system.pojo.menu.SysMenuVO;
import com.chua.starter.system.pojo.user.SysUserPasswordUpdate;
import com.chua.starter.system.pojo.user.SysUserUpdate;
import com.chua.starter.system.pojo.user.SysUserVO;
import com.chua.starter.system.pojo.user.SysUserImportVO;
import com.chua.starter.system.pojo.user.UserLayout;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;

/**
 * 系统用户服务接口，定义了与系统用户相关的操作
 * 继承了通用的服务接口i服务，为系统用户提供增删查改等操作
 *
 * @since 2024/8/7
 * @author CH
 */
public interface SysUserService extends IService<SysUser> {

    /**
     * 根据用户查询条件和角色集合分页查询用户信息
     *
     * @param sysUserQuery 用户查询条件对象，包含查询的各类参数
     * @param roles 用户角色集合，用于筛选用户
     * @return 分页查询结果，包含用户信息列表和分页数据
     * @param currentUserId 当前用户ID，不允许为 null
     * @param currentDeptId 当前DeptID，不允许为 null
     */
    IPage<SysUserVO> pageForUser(SysUserQuery sysUserQuery, Set<String> roles, Integer currentUserId, Integer currentDeptId);

    /**
     * 删除指定用户
     *
     * @param userId 用户标识，用于确定要删除的用户
     * @return 操作结果对象，包含操作是否成功和相关提示信息
     */
    ReturnResult<Boolean> delete(Long userId);

    /**
     * 重置指定用户的业主信息
     *
     * @param userId 用户标识，用于确定要重置的用户
     * @return 操作结果对象，包含操作是否成功和相关提示信息
     */
    ReturnResult<SysUser> resetOwner(Long userId);

    /**
     * 重置指定用户的登录密码
     *
     * @param userId 用户标识，用于确定要重置的用户
     * @return 操作结果对象，包含操作是否成功和相关提示信息
     */
    ReturnResult<String> reset(Long userId);

    /**
     * 重置用户密码（使用自定义密码）
     *
     * @param userId 用户标识
     * @param password 自定义密码
     * @return 操作结果对象，包含操作是否成功和相关提示信息
     */
    ReturnResult<String> resetWithPassword(Long userId, String password);

    /**
     * 更新用户信息，包括角色等
     *
     * @param roles 当前操作人的角色集合
     * @param callerUsername 当前操作人账号，用于识别内置 admin 账号与是否有权增删超管角色
     * @param userId 当前登录用户标识，用于"更新自己"分支定位目标行
     * @param sysUser 更新的用户信息对象
     * @return 操作结果对象，包含操作是否成功和相关提示信息
     */
    ReturnResult<SysUser> updateUser(Set<String> roles, String callerUsername, Long userId, SysUserUpdate sysUser);

    /**
     * 保存新用户信息
     *
     * @param sysUserUpdate 新用户信息对象，包含用户的基本信息
     * @param request HTTP请求对象，用于获取请求相关的数据
     * @return 操作结果对象，包含操作是否成功和相关提示信息
     */
    ReturnResult<SysUser> saveUser(SysUserUpdate sysUserUpdate, HttpServletRequest request);

    /**
     * 获取当前登录用户的菜单列表
     *
     * @param roles 用户的角色集合，用于筛选菜单
     * @return 菜单列表对象，包含当前登录用户可以访问的菜单信息
     * @param sysMenuEngine sysMenu引擎，不允许为 null
     * @param username 当前登录账号；内置 admin 账号拥有全部菜单，其余账号按角色授权
     */
    ReturnResult<List<SysMenuVO>> getUserMenu(Set<String> roles, Integer sysMenuEngine, String username);

    /**
     * 获取用户MiniMenu。
     *
     * @param roles 方法入参 roles
     * @param username 当前登录账号；内置 admin 账号全部可见，其余账号按角色授权
     * @return Return结果 对象
     */
    ReturnResult<List<SysMiniMenuVO>> getUserMiniMenu(Set<String> roles, String username);

    /**
     * 更新指定用户的登录密码
     *
     * @param roles 角色集合
     * @param userId 用户标识，用于确定要更新的用户
     * @param sysUserPasswordUpdate 更新的用户密码信息对象
     * @return 操作结果对象，包含操作是否成功和相关提示信息
     */
    ReturnResult<SysUser> updateOwner(Set<String> roles, Long userId, SysUserPasswordUpdate sysUserPasswordUpdate);

    /**
     * 获取当前登录用户的布局信息
     *
     * @param userId 用户标识
     * @param roles  用户的角色集合，用于筛选布局信息
     * @return 布局信息对象，包含当前登录用户的布局信息
     */
    UserLayout getUserLayout(Long userId, Set<String> roles);

    /**
     * 保存用户布局信息
     *
     * @param userId 用户标识，用于确定要保存布局的用户
     * @param userLayout 用户布局信息对象，包含用户的布局信息
     * @return 布局信息对象，包含保存后的布局信息
     */
    UserLayout saveUserLayout(Long userId, UserLayout userLayout);

    /**
     * 导出用户列表到CSV
     *
     * @param query 查询条件
     * @param roles 角色集合
     * @param response HTTP响应对象
     */
    void exportUsers(SysUserQuery query, Set<String> roles, HttpServletResponse response);

    /**
     * 下载用户导入模板
     *
     * @param response HTTP响应对象
     */
    void downloadTemplate(HttpServletResponse response);

    /**
     * 导入用户
     *
     * @param file CSV文件
     * @return 导入结果
     */
    ReturnResult<String> importUsers(MultipartFile file);

    /**
     * 批量删除用户
     *
     * @param userIds 用户ID列表
     * @return 操作结果
     */
    ReturnResult<Boolean> deleteBatch(List<Long> userIds);

    /**
     * 批量更新用户状态
     *
     * @param userIds 用户ID列表
     * @param status  状态 0:禁用 1:启用
     * @return 操作结果
     */
    ReturnResult<Boolean> updateStatusBatch(List<Long> userIds, Integer status);

    /**
     * 解绑当前用户邮箱（一人一邮箱；解绑后该邮箱可被其他账号绑定）。
     * <p>只清本人行：邮箱置空、已验证标记与验证时间清零，不影响其他账号。</p>
     *
     * @param userId 当前登录用户标识
     * @return 操作结果对象，包含操作是否成功和相关提示信息
     */
    ReturnResult<Boolean> unbindEmail(Long userId);

}
