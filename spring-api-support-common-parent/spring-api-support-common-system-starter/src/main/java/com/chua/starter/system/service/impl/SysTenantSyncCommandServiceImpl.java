// [P3C A20 豁免] A20/A30/A31: 含日志/SQL 字符串字面量等非业务魔法值场景，豁免。
package com.chua.starter.system.service.impl;

import com.chua.common.support.utils.IdUtils;
import com.chua.starter.entity.system.SysMenu;
import com.chua.starter.system.service.SysTenantSyncCommandService;
import com.chua.starter.system.util.PasswordUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 租户同步 system 域命令服务默认实现。
 * <p>SQL 语义与既有租户同步链路保持一致（线格式不变），仅把 system 域表的写入收敛到本模块。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Slf4j
@Service
public class SysTenantSyncCommandServiceImpl implements SysTenantSyncCommandService {

    /**
     * 租户库管理员的角色编码（db/init 种子里 sys_role_id=1 的那一条）
     */
    private static final String SUPER_ADMIN_ROLE_CODE = "SUPER_ADMIN";

    /**
     * 租户库默认部门（db/init 种子里 sys_dept_id=1 总部）
     */
    private static final int DEFAULT_DEPT_ID = 1;

    /**
     * 盐值长度，与种子账号（'123456'）保持同一量级，避免两种长度的盐混用
     */
    private static final int SALT_LENGTH = 6;

    /**
     * 合法的租户标识列名白名单，用于防止 SQL 注入
     */
    private static final Set<String> ALLOWED_TENANT_COLUMNS = Set.of(
            "sys_tenant_id", "tenant_id", "tenant_code", "org_id", "dept_id"
    );

    @Override
    public int countSyncUsers(JdbcTemplate target, String tenantIdColumn, String tenantId) {
        String sql = String.format("SELECT COUNT(*) FROM sys_user WHERE %s = ?",
                sanitizeTenantColumn(tenantIdColumn));
        Integer count = target.queryForObject(sql, Integer.class, tenantId);
        return count == null ? 0 : count;
    }

    @Override
    public void insertSyncUser(JdbcTemplate target, String tenantIdColumn, SyncUser user) {
        String sql = String.format("""
                INSERT INTO sys_user (
                    sys_user_nickname, sys_user_username, sys_user_password,
                    sys_user_phone, sys_user_email, sys_user_status,
                    %s, create_time, update_time
                ) VALUES (?, ?, ?, ?, ?, ?, ?, NOW(), NOW())
                """, sanitizeTenantColumn(tenantIdColumn));
        target.update(sql,
                user.nickname(),
                user.username(),
                user.plainPassword(),
                user.phone(),
                user.email(),
                user.status() == null ? 0 : user.status(),
                user.tenantId());
    }

    @Override
    public int updateSyncUser(JdbcTemplate target, String tenantIdColumn, SyncUser user) {
        StringBuilder sql = new StringBuilder("""
                UPDATE sys_user SET
                    sys_user_nickname = ?,
                    sys_user_username = ?,
                    sys_user_phone = ?,
                    sys_user_email = ?,
                    sys_user_status = ?
                """);
        List<Object> params = new ArrayList<>();
        params.add(user.nickname());
        params.add(user.username());
        params.add(user.phone());
        params.add(user.email());
        params.add(user.status());

        if (hasText(user.plainPassword())) {
            sql.append(", sys_user_password = ?");
            params.add(user.plainPassword());
        }

        sql.append(", update_time = NOW() WHERE ").append(sanitizeTenantColumn(tenantIdColumn)).append(" = ?");
        params.add(user.tenantId());
        return target.update(sql.toString(), params.toArray());
    }

    @Override
    public int deleteSyncUsers(JdbcTemplate target, String tenantIdColumn, String tenantId) {
        String sql = String.format("DELETE FROM sys_user WHERE %s = ?",
                sanitizeTenantColumn(tenantIdColumn));
        return target.update(sql, tenantId);
    }

    @Override
    public boolean upsertMenu(JdbcTemplate target, String tenantId, String tenantIdColumn, SysMenu menu) {
        if (menu == null || menu.getSysMenuId() == null) {
            log.warn("[租户同步] 菜单ID为空，忽略数据: {}", menu);
            return false;
        }
        String column = sanitizeTenantColumn(tenantIdColumn);
        Integer count = target.queryForObject("SELECT COUNT(*) FROM sys_menu WHERE sys_menu_id = ?",
                Integer.class, menu.getSysMenuId());
        if (count != null && count > 0) {
            updateMenu(target, tenantId, menu, column);
        } else {
            insertMenu(target, tenantId, menu, column);
        }
        return true;
    }

    @Override
    public int deleteMenusNotIn(JdbcTemplate target, String tenantId, String tenantIdColumn,
                                List<Integer> keepMenuIds) {
        String column = sanitizeTenantColumn(tenantIdColumn);
        List<Integer> keepIds = keepMenuIds == null ? List.of() : keepMenuIds;
        if (keepIds.isEmpty()) {
            String deleteSql = String.format("DELETE FROM sys_menu WHERE %s = ?", column);
            return target.update(deleteSql, tenantId);
        }
        String placeholders = keepIds.stream().map(menuId -> "?").collect(Collectors.joining(","));
        String deleteSql = String.format(
                "DELETE FROM sys_menu WHERE %s = ? AND sys_menu_id NOT IN (%s)", column, placeholders);
        Object[] params = new Object[keepIds.size() + 1];
        params[0] = tenantId;
        for (int i = 0; i < keepIds.size(); i++) {
            params[i + 1] = keepIds.get(i);
        }
        return target.update(deleteSql, params);
    }

    @Override
    public int deleteMenu(JdbcTemplate target, String tenantId, String tenantIdColumn, Integer menuId) {
        if (menuId == null || menuId == 0) {
            return 0;
        }
        String deleteSql = String.format("DELETE FROM sys_menu WHERE sys_menu_id = ? AND %s = ?",
                sanitizeTenantColumn(tenantIdColumn));
        return target.update(deleteSql, menuId, tenantId);
    }

    @Override
    public AdminSyncResult upsertAdminAccount(JdbcTemplate target, AdminAccount account) {
        String username = account.username().trim();
        List<Map<String, Object>> rows = target.queryForList(
                "SELECT sys_user_id, sys_user_salt FROM sys_user "
                        + "WHERE sys_user_username = ? AND sys_user_delete = 0", username);
        int userId;
        boolean created;
        if (rows.isEmpty()) {
            userId = insertAdmin(target, account, username);
            created = true;
        } else {
            Object idValue = rows.get(0).get("sys_user_id");
            Object saltValue = rows.get(0).get("sys_user_salt");
            userId = idValue instanceof Number number ? number.intValue() : Integer.parseInt(String.valueOf(idValue));
            String salt = saltValue == null || String.valueOf(saltValue).isBlank()
                    ? newSalt()
                    : String.valueOf(saltValue);
            target.update("UPDATE sys_user SET sys_user_password = ?, sys_user_salt = ?, "
                            + "sys_user_status = 1, sys_user_delete = 0 WHERE sys_user_id = ?",
                    PasswordUtils.encrypt(account.plainPassword(), salt), salt, userId);
            created = false;
        }
        bindSuperAdmin(target, userId);
        return new AdminSyncResult(userId, created);
    }

    /**
     * 插入租户库管理员账号。
     *
     * @param target   目标库模板
     * @param account  管理员账号数据
     * @param username 管理员账号名
     * @return 新账号主键
     */
    private int insertAdmin(JdbcTemplate target, AdminAccount account, String username) {
        String salt = newSalt();
        Timestamp now = new Timestamp(System.currentTimeMillis());
        Integer deptId = existingDeptId(target);
        target.update("INSERT INTO sys_user (sys_user_username, sys_user_nickname, sys_user_password, "
                        + "sys_user_salt, sys_user_delete, sys_user_status, sys_user_in_system, sys_dept_id, "
                        + "sys_user_phone, sys_user_email, sys_client_id, create_name, create_time, "
                        + "sys_user_must_change_password) "
                        + "VALUES (?, ?, ?, ?, 0, 1, 1, ?, ?, ?, NULL, ?, ?, 0)",
                username,
                hasText(account.nickname()) ? account.nickname() : username,
                PasswordUtils.encrypt(account.plainPassword(), salt),
                salt,
                deptId,
                account.phone(),
                account.email(),
                account.creator(),
                now);
        Integer id = target.queryForObject(
                "SELECT sys_user_id FROM sys_user WHERE sys_user_username = ? AND sys_user_delete = 0",
                Integer.class, username);
        if (id == null) {
            throw new IllegalStateException("租户库管理员插入后未查到主键: " + username);
        }
        return id;
    }

    /**
     * 绑定超级管理员角色（角色种子缺失时只告警，不打断账号创建）。
     *
     * @param target 目标库模板
     * @param userId 账号主键
     */
    private void bindSuperAdmin(JdbcTemplate target, int userId) {
        try {
            List<Integer> roleIds = target.queryForList(
                    "SELECT sys_role_id FROM sys_role WHERE sys_role_code = ?",
                    Integer.class, SUPER_ADMIN_ROLE_CODE);
            if (roleIds.isEmpty()) {
                // 种子（initdata 通道）可能还没跑完：账号已经能登录，角色可以下次补
                log.warn("[租户同步] 目标库缺少 {} 角色种子，暂不绑定角色（可再次同步补做）",
                        SUPER_ADMIN_ROLE_CODE);
                return;
            }
            int roleId = roleIds.get(0);
            List<Integer> bound = target.queryForList(
                    "SELECT sys_user_role_id FROM sys_user_role WHERE sys_user_id = ? AND sys_role_id = ?",
                    Integer.class, userId, roleId);
            if (!bound.isEmpty()) {
                return;
            }
            target.update("INSERT INTO sys_user_role (sys_user_id, sys_role_id) VALUES (?, ?)", userId, roleId);
            log.info("[租户同步] 已绑定角色: userId={}, roleId={}", userId, roleId);
        } catch (Exception e) {
            log.warn("[租户同步] 绑定角色失败（不影响账号本身）: {}", e.getMessage());
        }
    }

    /**
     * 取种子里的默认部门，缺失时返回 {@code null}（部门非必填，硬写会造成孤儿外键）。
     *
     * @param target 目标库模板
     * @return 部门ID
     */
    private Integer existingDeptId(JdbcTemplate target) {
        try {
            List<Integer> deptIds = target.queryForList(
                    "SELECT sys_dept_id FROM sys_dept WHERE sys_dept_id = ?",
                    Integer.class, DEFAULT_DEPT_ID);
            return deptIds.isEmpty() ? null : deptIds.get(0);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 生成口令盐值。
     *
     * @return 盐值
     */
    private String newSalt() {
        String uuid = IdUtils.createSimpleUuid();
        return uuid.length() <= SALT_LENGTH ? uuid : uuid.substring(0, SALT_LENGTH);
    }

    /**
     * 更新菜单。
     *
     * @param target         目标库模板
     * @param tenantId       租户标识
     * @param menu           菜单数据
     * @param tenantIdColumn 租户标识列名
     */
    private void updateMenu(JdbcTemplate target, String tenantId, SysMenu menu, String tenantIdColumn) {
        String updateSql = String.format("""
                UPDATE sys_menu SET
                    %s = ?,
                    sys_menu_name = ?, sys_menu_path = ?, sys_menu_i18n = ?, sys_menu_title = ?,
                    sys_menu_perm = ?, sys_menu_pid = ?, sys_menu_tree_id = ?, sys_menu_component = ?,
                    sys_menu_icon = ?, sys_menu_extra_icon = ?, sys_menu_type = ?, sys_menu_sort = ?,
                    sys_menu_hidden = ?, sys_menu_show_parent = ?, sys_menu_hidden_tag = ?, sys_menu_fixed_tag = ?,
                    sys_menu_redirect = ?, sys_menu_enter_transition = ?, sys_menu_leave_transition = ?,
                    sys_menu_active_path = ?, sys_menu_frame_src = ?, sys_menu_keep_alive = ?,
                    sys_menu_role = ?, sys_menu_home = ?, sys_menu_engine = ?, update_time = NOW()
                WHERE sys_menu_id = ?
                """, tenantIdColumn);

        target.update(updateSql,
                tenantId,
                menu.getSysMenuName(), menu.getSysMenuPath(), menu.getSysMenuI18n(), menu.getSysMenuTitle(),
                menu.getSysMenuPerm(), menu.getSysMenuPid(), menu.getSysMenuTreeId(), menu.getSysMenuComponent(),
                menu.getSysMenuIcon(), menu.getSysMenuExtraIcon(), menu.getSysMenuType(), menu.getSysMenuSort(),
                menu.getSysMenuHidden(), menu.getSysMenuShowParent(), menu.getSysMenuHiddenTag(), menu.getSysMenuFixedTag(),
                menu.getSysMenuRedirect(), menu.getSysMenuEnterTransition(), menu.getSysMenuLeaveTransition(),
                menu.getSysMenuActivePath(), menu.getSysMenuFrameSrc(), menu.getSysMenuKeepAlive(),
                menu.getSysMenuRole(), menu.getSysMenuHome(), menu.getSysMenuEngine(),
                menu.getSysMenuId());
    }

    /**
     * 插入菜单。
     *
     * @param target         目标库模板
     * @param tenantId       租户标识
     * @param menu           菜单数据
     * @param tenantIdColumn 租户标识列名
     */
    private void insertMenu(JdbcTemplate target, String tenantId, SysMenu menu, String tenantIdColumn) {
        String insertSql = String.format("""
                INSERT INTO sys_menu (
                    sys_menu_id, sys_menu_name, sys_menu_path, sys_menu_i18n, sys_menu_title,
                    sys_menu_perm, sys_menu_pid, sys_menu_tree_id, sys_menu_component,
                    sys_menu_icon, sys_menu_extra_icon, sys_menu_type, sys_menu_sort,
                    sys_menu_hidden, sys_menu_show_parent, sys_menu_hidden_tag, sys_menu_fixed_tag,
                    sys_menu_redirect, sys_menu_enter_transition, sys_menu_leave_transition, sys_menu_active_path,
                    sys_menu_frame_src, sys_menu_keep_alive, sys_menu_role, sys_menu_home,
                    sys_menu_engine, sys_menu_remind, %s, create_time, update_time
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW(), NOW())
                """, tenantIdColumn);

        target.update(insertSql,
                menu.getSysMenuId(), menu.getSysMenuName(), menu.getSysMenuPath(), menu.getSysMenuI18n(), menu.getSysMenuTitle(),
                menu.getSysMenuPerm(), menu.getSysMenuPid(), menu.getSysMenuTreeId(), menu.getSysMenuComponent(),
                menu.getSysMenuIcon(), menu.getSysMenuExtraIcon(), menu.getSysMenuType(), menu.getSysMenuSort(),
                menu.getSysMenuHidden(), menu.getSysMenuShowParent(), menu.getSysMenuHiddenTag(), menu.getSysMenuFixedTag(),
                menu.getSysMenuRedirect(), menu.getSysMenuEnterTransition(), menu.getSysMenuLeaveTransition(), menu.getSysMenuActivePath(),
                menu.getSysMenuFrameSrc(), menu.getSysMenuKeepAlive(), menu.getSysMenuRole(), menu.getSysMenuHome(),
                menu.getSysMenuEngine(), menu.getSysMenuRemind(), tenantId);
    }

    /**
     * 是否包含文本。
     *
     * @param value 待判断值
     * @return 非空白返回 true
     */
    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /**
     * 校验租户标识列名是否在白名单内，防止 SQL 注入。
     *
     * @param column 列名
     * @return 合法的列名
     * @throws IllegalArgumentException 当列名不在白名单中时
     */
    private String sanitizeTenantColumn(String column) {
        if (column == null || !ALLOWED_TENANT_COLUMNS.contains(column)) {
            throw new IllegalArgumentException("非法的租户 ID 列名: " + column
                    + "，允许的列名: " + ALLOWED_TENANT_COLUMNS);
        }
        return column;
    }
}
