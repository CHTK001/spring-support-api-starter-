package com.chua.starter.ai.support.configuration.agent;

import com.chua.starter.ai.support.manage.common.ApiErrorCode;
import com.chua.starter.ai.support.manage.common.ApiException;
import com.chua.starter.ai.support.service.SysAiGlobalSettingService;
import com.chua.starter.ai.support.util.AiUserContext;
import lombok.extern.slf4j.Slf4j;

/**
 * 会话聊天与手动子 Agent 调用共用的工具访问策略。
 *
 * @author CH
 */
@Slf4j
public final class AgentToolAccessPolicy {

    /** 工具策略只通过静态入口使用。 */
    private AgentToolAccessPolicy() {
    }

    /**
     * 读取普通账号的工具开关；缺省或读取失败时关闭。
     *
     * @param settings 平台设置契约
     * @return 普通账号是否获准使用工具
     */
    public static boolean userToolsEnabled(SysAiGlobalSettingService settings) {
        try {
            return settings.getValue("runtime", "user_tool_access")
                    .map(value -> Boolean.parseBoolean(value.trim())).orElse(false);
        } catch (Exception failure) {
            log.warn("[Agent] 读取工具访问设置失败，按关闭处理（{}）", failure.getClass().getSimpleName());
            return false;
        }
    }

    /**
     * 在创建运行记录或子运行时之前检查工具访问权限。
     *
     * @param settings 平台设置契约
     * @throws ApiException 当前用户无工具权限
     */
    public static void requireToolsAllowed(SysAiGlobalSettingService settings) {
        AiUserContext.requireUserId();
        if (!AiUserContext.isAdmin() && !userToolsEnabled(settings)) {
            throw new ApiException(ApiErrorCode.FORBIDDEN, "当前账号未获准调用 Agent 工具");
        }
    }
}
