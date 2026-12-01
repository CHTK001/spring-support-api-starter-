package com.chua.starter.ai.support.service;

import com.chua.starter.common.support.api.permission.PermissionRules;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * 会话管理的独立只读查询。跨账号权限仅适用于本服务，不进入聊天读写链路。
 *
 * @author CH
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiSessionManagementService {

    /** 本模块会话与消息的查询出口。 */
    private final JdbcTemplate jdbcTemplate;

    /** 仅消费平台身份契约；宿主未装配鉴权时拒绝读取。 */
    private final ObjectProvider<AuthService> authService;

    /** 管理视图仅公开必要元信息，不返回会话设置、工作目录或凭据。 */
    private static final String SESSION_COLUMNS = "sys_ai_session_id, sys_ai_session_title, sys_user_id, "
            + "model_id, character_id, is_archived, create_time, update_time";

    /**
     * 管理列表，COUNT 与分页共享完整条件，不截断候选集。
     *
     * @param scope mine 或 all；all 仅限管理员
     * @param archive all、active 或 archived
     * @param keyword 标题、模型或精确会话编号
     * @param page 从 1 开始的页码
     * @param pageSize 页大小，上限 100
     * @return 分页与服务端确认的查看范围
     */
    public SessionPage list(String scope, String archive, String keyword, int page, int pageSize) {
        Actor actor = requireActor();
        boolean admin = actor.admin();
        String selectedScope = choice(scope, "mine", List.of("mine", "all"));
        String selectedArchive = choice(archive, "all", List.of("all", "active", "archived"));
        if ("all".equals(selectedScope) && !admin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅管理员可查看全部用户会话");
        }
        int current = Math.max(page, 1);
        int size = pageSize < 1 ? 20 : Math.min(pageSize, 100);
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if ("mine".equals(selectedScope)) {
            where.append(" AND sys_user_id = ?");
            args.add(actor.id());
        }
        if ("archived".equals(selectedArchive)) {
            where.append(" AND is_archived = ?");
            args.add(true);
        } else if ("active".equals(selectedArchive)) {
            where.append(" AND (is_archived = ? OR is_archived IS NULL)");
            args.add(false);
        }
        String text = keyword == null ? "" : keyword.trim();
        if (!text.isEmpty()) {
            where.append(" AND (sys_ai_session_title LIKE ? ESCAPE '!' OR model_id LIKE ? ESCAPE '!'"
                    + " OR sys_ai_session_id = ?)");
            args.add(like(text));
            args.add(like(text));
            args.add(numericId(text));
        }
        long total = count("SELECT COUNT(*) FROM sys_ai_session" + where, args);
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) (current - 1) * size);
        List<SessionView> items = jdbcTemplate.query("SELECT " + SESSION_COLUMNS + " FROM sys_ai_session"
                        + where + " ORDER BY update_time DESC, sys_ai_session_id DESC LIMIT ? OFFSET ?",
                (rs, row) -> sessionView(rs), pageArgs.toArray());
        return new SessionPage(items, total, current, size, selectedScope, admin);
    }

    /**
     * 只读详情：不存在与越权均返回未找到，禁止补建或伪造默认会话。
     *
     * @param id 持久化会话主键
     * @return 会话与消息总数
     */
    public SessionDetail detail(String id) {
        SessionView session = readableSession(id);
        long total = count("SELECT COUNT(*) FROM sys_ai_message WHERE sys_ai_session_id = ?",
                List.of(numericId(session.id())));
        return new SessionDetail(session, total);
    }

    /**
     * 分页读取已持久化消息，先校验会话归属，不调用聊天补建或恢复入口。
     *
     * @param id 会话主键
     * @param keyword 正文关键字
     * @param page 从 1 开始的页码
     * @param pageSize 页大小，上限 100
     * @return 按创建时间与主键升序排列的真实消息
     */
    public MessagePage messages(String id, String keyword, int page, int pageSize) {
        SessionView session = readableSession(id);
        int current = Math.max(page, 1);
        int size = pageSize < 1 ? 20 : Math.min(pageSize, 100);
        StringBuilder where = new StringBuilder(" WHERE sys_ai_session_id = ?");
        List<Object> args = new ArrayList<>();
        args.add(numericId(session.id()));
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND sys_ai_message_content LIKE ? ESCAPE '!'");
            args.add(like(keyword.trim()));
        }
        long total = count("SELECT COUNT(*) FROM sys_ai_message" + where, args);
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size);
        pageArgs.add((long) (current - 1) * size);
        List<MessageView> items = jdbcTemplate.query("SELECT sys_ai_message_id, sys_ai_message_role, "
                        + "sys_ai_message_content, model_name, create_time FROM sys_ai_message" + where
                        + " ORDER BY create_time ASC, sys_ai_message_id ASC LIMIT ? OFFSET ?",
                (rs, row) -> new MessageView(rs.getString("sys_ai_message_id"),
                        rs.getString("sys_ai_message_role"), rs.getString("sys_ai_message_content"),
                        rs.getString("model_name"), epochMillis(rs.getTimestamp("create_time"))),
                pageArgs.toArray());
        return new MessagePage(items, total, current, size);
    }

    /** @return 当前身份快照，空身份与匿名兜底编号 0 均拒绝。 */
    private Actor requireActor() {
        AuthService service = authService.getIfAvailable();
        CurrentUser user = service == null ? null : service.getCurrentUser();
        String id = user == null ? null : user.getUserId();
        if (id == null || id.isBlank() || "0".equals(id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        }
        return new Actor(id, user.hasRole(new String[]{PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN}));
    }

    /** @param id 会话主键 @return 本人或管理员可读取的已存在会话 */
    private SessionView readableSession(String id) {
        Actor actor = requireActor();
        Long sessionId = numericId(id);
        if (sessionId == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "会话不存在");
        }
        List<Object> args = new ArrayList<>();
        args.add(sessionId);
        String ownerFilter = actor.admin() ? "" : " AND sys_user_id = ?";
        if (!actor.admin()) {
            args.add(actor.id());
        }
        List<SessionView> items = jdbcTemplate.query("SELECT " + SESSION_COLUMNS
                        + " FROM sys_ai_session WHERE sys_ai_session_id = ?" + ownerFilter,
                (rs, row) -> sessionView(rs), args.toArray());
        if (items.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "会话不存在");
        }
        return items.get(0);
    }

    /** @param sql 计数语句 @param args 绑定参数 @return 完整筛选总数 */
    private long count(String sql, List<Object> args) {
        Long total = jdbcTemplate.queryForObject(sql, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    /** @param value 原值 @param fallback 缺省值 @param allowed 合法值 @return 已校验选项 */
    private static String choice(String value, String fallback, List<String> allowed) {
        String selected = value == null || value.isBlank() ? fallback : value;
        if (!allowed.contains(selected)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "筛选条件无效");
        }
        return selected;
    }

    /** @param text 用户关键字 @return 参数化 LIKE 字面匹配模式 */
    private static String like(String text) {
        return "%" + text.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    /** @param value 主键文本 @return 正整数主键；非法与溢出返回 null */
    private static Long numericId(String value) {
        if (value == null || !value.matches("[0-9]+")) {
            return null;
        }
        try {
            long id = Long.parseLong(value);
            return id > 0 ? id : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** @param rs 当前结果行 @return 会话元信息 @throws SQLException 数据库读取失败 */
    private static SessionView sessionView(ResultSet rs) throws SQLException {
        return new SessionView(rs.getString("sys_ai_session_id"), rs.getString("sys_ai_session_title"),
                rs.getString("sys_user_id"), rs.getString("model_id"), rs.getString("character_id"),
                rs.getBoolean("is_archived"), epochMillis(rs.getTimestamp("create_time")),
                epochMillis(rs.getTimestamp("update_time")));
    }

    /** @param time 数据库时间 @return 毫秒时间戳；缺失保持 null */
    private static Long epochMillis(Timestamp time) {
        return time == null ? null : time.toInstant().toEpochMilli();
    }

    /** @param id 平台账号编号 @param admin 是否拥有跨账号只读权限 */
    private record Actor(String id, boolean admin) {
    }

    /**
     * @param id 会话主键 @param title 标题 @param userId 归属账号 @param modelId 模型
     * @param characterId 角色主键 @param archived 归档状态 @param createdAt 创建时间 @param updatedAt 更新时间
     */
    public record SessionView(String id, String title, String userId, String modelId, String characterId,
                              boolean archived, Long createdAt, Long updatedAt) {
    }

    /** @param session 会话 @param messageCount 消息总数 */
    public record SessionDetail(SessionView session, long messageCount) {
    }

    /** @param id 消息编号 @param role 角色 @param content 原文 @param modelName 模型 @param createdAt 创建时间 */
    public record MessageView(String id, String role, String content, String modelName, Long createdAt) {
    }

    /**
     * @param items 当前页 @param total 总数 @param page 页码 @param pageSize 页大小
     * @param scope 已确认范围 @param canViewAll 管理员只读能力
     */
    public record SessionPage(List<SessionView> items, long total, int page, int pageSize,
                              String scope, boolean canViewAll) {
        public SessionPage {
            items = List.copyOf(items);
        }
    }

    /** @param items 当前页 @param total 总数 @param page 页码 @param pageSize 页大小 */
    public record MessagePage(List<MessageView> items, long total, int page, int pageSize) {
        public MessagePage {
            items = List.copyOf(items);
        }
    }
}
