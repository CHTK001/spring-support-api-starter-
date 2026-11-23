package com.chua.starter.system.service;

import com.chua.starter.entity.system.SysMenu;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

/**
 * 租户同步 system 域命令服务。
 * <p>
 * 租户同步链路（平台下发、租户节点落库、租户独立库管理员同步）统一经由本服务
 * 写入 system 域表（sys_user / sys_menu / sys_user_role / sys_role / sys_dept），
 * 代替各处散落的原生 SQL，使 system 域表的写入规则收敛到 system 模块内。
 * </p>
 * <p>
 * 目标库由调用方以 {@link JdbcTemplate} 指定：租户节点传主库模板，
 * 平台侧同步租户独立库时传自建数据源模板。本服务不管理事务，
 * 事务边界由调用方负责（与主库事务管理器绑定的模板可加入同一事务）。
 * </p>
 *
 * @since 4.0.0.51
 * @author CH
 */
public interface SysTenantSyncCommandService {

    /**
     * 统计指定租户标识列下的用户数量。
     *
     * @param target         目标库模板
     * @param tenantIdColumn 租户标识列名
     * @param tenantId       租户标识
     * @return 用户数量
     */
    int countSyncUsers(JdbcTemplate target, String tenantIdColumn, String tenantId);

    /**
     * 插入同步用户（口令按调用方给定的值原样落库，与既有线格式保持一致）。
     *
     * @param target         目标库模板
     * @param tenantIdColumn 租户标识列名
     * @param user           同步用户数据
     */
    void insertSyncUser(JdbcTemplate target, String tenantIdColumn, SyncUser user);

    /**
     * 按租户标识列更新同步用户（口令为空时不更新口令列）。
     *
     * @param target         目标库模板
     * @param tenantIdColumn 租户标识列名
     * @param user           同步用户数据
     * @return 影响行数
     */
    int updateSyncUser(JdbcTemplate target, String tenantIdColumn, SyncUser user);

    /**
     * 按租户标识列删除同步用户。
     *
     * @param target         目标库模板
     * @param tenantIdColumn 租户标识列名
     * @param tenantId       租户标识
     * @return 影响行数
     */
    int deleteSyncUsers(JdbcTemplate target, String tenantIdColumn, String tenantId);

    /**
     * upsert 单条菜单：存在则更新，否则插入。
     *
     * @param target         目标库模板
     * @param tenantId       租户标识
     * @param tenantIdColumn 租户标识列名
     * @param menu           菜单数据
     * @return 菜单ID非空且已落库返回 true
     */
    boolean upsertMenu(JdbcTemplate target, String tenantId, String tenantIdColumn, SysMenu menu);

    /**
     * 删除租户下不在保留清单内的菜单；保留清单为空时清空该租户全部菜单。
     *
     * @param target         目标库模板
     * @param tenantId       租户标识
     * @param tenantIdColumn 租户标识列名
     * @param keepMenuIds    保留的菜单ID
     * @return 删除数量
     */
    int deleteMenusNotIn(JdbcTemplate target, String tenantId, String tenantIdColumn, List<Integer> keepMenuIds);

    /**
     * 删除单条菜单。
     *
     * @param target         目标库模板
     * @param tenantId       租户标识
     * @param tenantIdColumn 租户标识列名
     * @param menuId         菜单ID
     * @return 影响行数
     */
    int deleteMenu(JdbcTemplate target, String tenantId, String tenantIdColumn, Integer menuId);

    /**
     * 在目标库 upsert 管理员账号并绑定超级管理员角色（口令在本服务内加盐加密落库）。
     *
     * @param target  目标库模板
     * @param account 管理员账号数据
     * @return 同步结果（账号主键 + 是否新建）
     */
    AdminSyncResult upsertAdminAccount(JdbcTemplate target, AdminAccount account);

    /**
     * 同步用户数据（口令为调用方已定型的落库值）。
     *
     * @param tenantId      租户标识
     * @param nickname      昵称
     * @param username      账号
     * @param plainPassword 落库口令值
     * @param phone         手机号
     * @param email         邮箱
     * @param status        状态
     */
    record SyncUser(String tenantId, String nickname, String username, String plainPassword,
                    String phone, String email, Integer status) {
    }

    /**
     * 租户库管理员账号数据（口令为明文，由本服务负责加盐加密）。
     *
     * @param username      管理员账号
     * @param nickname      昵称
     * @param plainPassword 明文口令
     * @param phone         手机号
     * @param email         邮箱
     * @param creator       创建来源标识（写入 create_name）
     */
    record AdminAccount(String username, String nickname, String plainPassword,
                        String phone, String email, String creator) {
    }

    /**
     * 管理员同步结果。
     *
     * @param userId  账号主键
     * @param created 是否新建（false = 已存在，口令已覆盖）
     */
    record AdminSyncResult(int userId, boolean created) {
    }
}
