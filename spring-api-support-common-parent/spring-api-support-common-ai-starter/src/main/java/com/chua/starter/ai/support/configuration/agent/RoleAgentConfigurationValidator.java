package com.chua.starter.ai.support.configuration.agent;

import com.chua.starter.ai.capability.agent.RoleAgentSettings;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.ai.support.entity.SysAiRole;
import com.chua.starter.ai.support.mapper.SysAiRoleMapper;
import com.chua.starter.ai.support.manage.mapper.SysAiAgentMapper;
import com.chua.starter.ai.support.manage.store.SysAiAgent;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates role-owned Agent settings and resolves the explicitly selected role
 * sub-agent graph.  This class deliberately reads only the AI module's own
 * mappers; callers receive immutable snapshots and never a persistence object
 * belonging to another module.
 */
@Service
public final class RoleAgentConfigurationValidator {
    private static final int MAX_DEPTH = 8;
    private static final int MAX_NODES = 64;
    private static final int MAX_SETTINGS = 65_536;

    private final SysAiRoleMapper roles;
    private final SysAiAgentMapper managedAgents;

    public RoleAgentConfigurationValidator(SysAiRoleMapper roles, SysAiAgentMapper managedAgents) {
        this.roles = roles;
        this.managedAgents = managedAgents;
    }

    /** A detached role graph node consumed by the facade during one request. */
    public record RoleNode(SysAiRole role, Map<String, Object> settings, List<RoleNode> children) {
        public RoleNode {
            settings = immutableMap(settings == null ? Map.of() : settings);
            children = children == null ? List.of() : List.copyOf(children);
        }
    }

    /** Validate a role before insert/update. */
    public void validate(SysAiRole role, String userId) {
        if (role == null) {
            throw new IllegalArgumentException("角色不能为空");
        }
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("角色归属用户不能为空");
        }
        if (role.getUserId() != null && !userId.equals(role.getUserId())) {
            throw new IllegalArgumentException("角色不属于当前用户");
        }
        if (role.getName() == null || role.getName().isBlank()) {
            throw new IllegalArgumentException("角色名称不能为空");
        }
        if (role.getSettings() != null && role.getSettings().length() > MAX_SETTINGS) {
            throw new IllegalArgumentException("角色设置超过允许大小");
        }
        Map<String, Object> settings = parseSettings(role.getSettings());
        RoleAgentSettings.from(settings);
        resolveChildren(settings, userId, role.getId());
    }

    /** Resolve explicitly selected child roles from a request settings object. */
    public List<RoleNode> resolveChildren(Map<String, Object> settings, String userId) {
        return resolveChildren(settings, userId, null);
    }

    private List<RoleNode> resolveChildren(Map<String, Object> settings, String userId, Integer rootRoleId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("角色归属用户不能为空");
        }
        Map<String, Object> source = settings == null ? Map.of() : settings;
        Object raw = source.get("agents");
        if (raw == null) {
            raw = source.get("sub_agents");
        }
        if (raw == null) {
            Object plugins = source.get("plugins");
            if (plugins instanceof Map<?, ?> p) {
                raw = p.get("sub_agent");
            }
        }
        Map<String, Object> selected = map(raw);
        if (selected.isEmpty()) {
            return List.of();
        }
        if (Boolean.TRUE.equals(bool(selected.get("__default")))) {
            throw new IllegalArgumentException("不允许隐式委派全部角色");
        }
        List<SysAiRole> available = roles.selectList(Wrappers.<SysAiRole>lambdaQuery()
                .eq(SysAiRole::getUserId, userId)
                .eq(SysAiRole::getStatus, 1)
                .eq(SysAiRole::getDeleted, 0)
                .ne(SysAiRole::getSource, SysAiRole.SOURCE_WORLD_SIM));
        Map<Integer, SysAiRole> byId = new LinkedHashMap<>();
        for (SysAiRole role : available) {
            if (role.getId() != null) byId.put(role.getId(), role);
        }
        Set<Integer> path = new HashSet<>();
        if (rootRoleId != null) {
            path.add(rootRoleId);
        }
        List<RoleNode> result = new ArrayList<>();
        int[] count = {0};
        for (Map.Entry<String, Object> entry : selected.entrySet()) {
            if ("__default".equals(entry.getKey()) || !Boolean.TRUE.equals(bool(entry.getValue()))) {
                continue;
            }
            Integer id = integer(entry.getKey());
            if (id == null) {
                throw new IllegalArgumentException("子 Agent 角色标识必须为正整数: " + entry.getKey());
            }
            SysAiRole role = byId.get(id);
            if (role == null) {
                throw new IllegalArgumentException("角色不存在、已停用或无权访问: " + id);
            }
            result.add(build(role, userId, path, 1, count));
        }
        return List.copyOf(result);
    }

    private RoleNode build(SysAiRole role, String userId, Set<Integer> path, int depth, int[] count) {
        if (depth > MAX_DEPTH) {
            throw new IllegalArgumentException("角色子 Agent 深度超过 " + MAX_DEPTH);
        }
        if (++count[0] > MAX_NODES) {
            throw new IllegalArgumentException("角色子 Agent 数量超过 " + MAX_NODES);
        }
        Integer id = role.getId();
        if (id != null && !path.add(id)) {
            throw new IllegalArgumentException("角色子 Agent 图存在循环: " + id);
        }
        try {
            Map<String, Object> settings = parseSettings(role.getSettings());
            List<RoleNode> children = resolveChildren(settings, userId, id);
            return new RoleNode(role, settings, children);
        } finally {
            if (id != null) {
                path.remove(id);
            }
        }
    }

    private Map<String, Object> parseSettings(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        if (json.length() > MAX_SETTINGS) {
            throw new IllegalArgumentException("角色设置超过允许大小");
        }
        try {
            Object value = new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, Object.class);
            return map(value);
        } catch (Exception e) {
            throw new IllegalArgumentException("角色设置 JSON 格式无效", e);
        }
    }

    private static Map<String, Object> map(Object raw) {
        if (raw == null) {
            return Map.of();
        }
        if (!(raw instanceof Map<?, ?> input)) {
            throw new IllegalArgumentException("角色 Agent 配置必须为对象");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        input.forEach((key, value) -> {
            if (!(key instanceof String text)) {
                throw new IllegalArgumentException("角色 Agent 配置字段名无效");
            }
            result.put(text, value);
        });
        return result;
    }

    private static Boolean bool(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean flag) {
            return flag;
        }
        if (value instanceof String text) {
            return Boolean.valueOf(text.trim());
        }
        throw new IllegalArgumentException("角色子 Agent 开关必须为布尔值");
    }

    private static Integer integer(String value) {
        try {
            int id = Integer.parseInt(value.trim());
            return id > 0 ? id : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Map<String, Object> immutableMap(Map<String, Object> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        source.forEach((key, value) -> result.put(key, value instanceof Map<?, ?> nested
                ? immutableMap(map(nested)) : value instanceof List<?> list
                ? List.copyOf(list) : value));
        return Collections.unmodifiableMap(result);
    }
}
