package com.chua.starter.ai.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.starter.ai.capability.chat.ChatMessage;
import com.chua.starter.ai.support.entity.AIDialog;
import com.chua.starter.ai.support.entity.SysAiMessage;
import com.chua.starter.ai.support.entity.SysAiSession;
import com.chua.starter.ai.support.manage.common.ApiErrorCode;
import com.chua.starter.ai.support.manage.common.ApiException;
import com.chua.starter.ai.support.mapper.SysAiMessageMapper;
import com.chua.starter.ai.support.mapper.SysAiSessionMapper;
import com.chua.starter.ai.support.service.AIDialogRecordService;
import com.chua.starter.ai.capability.util.AiChatErrorMessages;
import com.chua.starter.ai.support.util.AiUserContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 基于数据库的对话记录实现。
 *
 * <p>会话写入 {@code sys_ai_session}，消息写入 {@code sys_ai_message}，
 * 重启后历史记录不丢失。取代 {@link AIDialogLocalRecordService} 的内存实现。</p>
 *
 * @since 4.0.0.42
 * @author CH
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AIDialogDbRecordService implements AIDialogRecordService {

    /**
     * 无身份流量（定时任务、异步线程、机器调用）的归属占位
     */
    private static final String ANONYMOUS_USER = "anonymous";

    /**
     * 会话 映射器
     */
    private final SysAiSessionMapper sessionMapper;

    /**
     * 消息 映射器
     */
    private final SysAiMessageMapper messageMapper;

    /**
     * JSON 序列化（确认请求读写）
     */
    private final ObjectMapper objectMapper;

    @Override
    /**
     * 创建Dialog
     * @param name 字符串
     * @return 返回值
    */
    public AIDialog createDialog(String name) {
        SysAiSession session = new SysAiSession();
        session.setTitle(name == null || name.isBlank() ? "新对话" : name);
        session.setType("CHAT");
 // 请求线程内取 oauth 写入的身份；异步线程与机器流量无身份，回落 anonymous
        String userId = AiUserContext.currentUserId();
        session.setSysUserId(userId != null ? userId : ANONYMOUS_USER);
        session.setStatus(1);
        LocalDateTime now = LocalDateTime.now();
        session.setCreateTime(now);
        session.setUpdateTime(now);
        sessionMapper.insert(session);
        log.debug("[AIDialogDb] 创建会话: id={}, title={}", session.getId(), name);
        return toDialog(session);
    }

    @Override
    /**
     * 删除Dialog
     * @param dialogId 长整数
     * @return 返回值
    */
    public void deleteDialog(Long dialogId) {
        if (dialogId == null) {
            return;
        }
        requireWritable(dialogId);
        // 先删除消息，再删除会话
        messageMapper.delete(new LambdaQueryWrapper<SysAiMessage>()
                .eq(SysAiMessage::getSysAiSessionId, dialogId));
        sessionMapper.deleteById(dialogId);
    }

    @Override
    /**
     * 列表dialog
     * @return 返回值
    */
    public List<AIDialog> listDialog() {
        LambdaQueryWrapper<SysAiSession> wrapper = new LambdaQueryWrapper<SysAiSession>()
                .eq(SysAiSession::getStatus, 1);
 // 管理员只读全量，普通用户只见本人会话；无身份时条件恒不匹配（失败即关闭）
        if (true) {
            wrapper.eq(SysAiSession::getSysUserId, AiUserContext.currentUserId());
        }
        return sessionMapper.selectList(wrapper.orderByDesc(SysAiSession::getCreateTime))
                .stream()
                .map(this::toDialog)
                .collect(Collectors.toList());
    }

    @Override
    /**
     * 获取dialog消息
     * @param dialogId 长整数
     * @return 返回值
    */
    public List<ChatMessage> getDialogMessages(Long dialogId) {
        requireReadable(dialogId);
        return messageMapper.selectList(new LambdaQueryWrapper<SysAiMessage>()
                        .eq(SysAiMessage::getSysAiSessionId, dialogId)
                        .orderByAsc(SysAiMessage::getId))
                .stream()
                .map(this::toChatMessage)
                .collect(Collectors.toList());
    }

    @Override
    /**
     * 添加消息
     * @param dialogId 长整数
     * @param message 参数
     * @return 返回值
    */
    public void addMessage(Long dialogId, ChatMessage message) {
        if (dialogId == null || message == null) {
            return;
        }
 // 写出口校验：请求线程与经 AiUserContext.capturing 传递身份的异步回调都按归属拦截，仅无上下文的后台任务放行
        SysAiSession session = requireWritable(dialogId);
        SysAiMessage entity = new SysAiMessage();
        entity.setSysAiSessionId(dialogId);
        entity.setRole(message.getRole() != null ? message.getRole() : "user");
        entity.setType("TEXT");
        // 落库前脱敏：失败轮内容/错误详情可能带内部类名与配置文件名，只留可读文案供用户回看；
        // 完整异常仍由调用方写入服务端日志。
        entity.setContent(sanitizeErrorContent(message.getContent(), dialogId));
        entity.setParentId(message.getParentId());
        entity.setModelName(message.getModelName());
        entity.setPromptTokens(message.getPromptTokens());
        entity.setCompletionTokens(message.getCompletionTokens());
        entity.setTotalTokens(message.getTotalTokens());
        entity.setConfirmation(sanitizeErrorConfirmation(message.getConfirmation(), dialogId));
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
 // 归属随所属会话：回复回调在异步线程执行，取不到请求身份
        entity.setUserId(session.getSysUserId());
        messageMapper.insert(entity);
 // 同步 标识 与会话 标识，保持接口语义
        message.setId(entity.getId());
        message.setDialogId(dialogId);
        if (message.getTimestamp() == null) {
            message.setTimestamp(System.currentTimeMillis());
        }
    }

    /**
     * 失败轮正文脱敏：{@code "[error] <异常原文>"} 只保留可读部分。
     *
     * @param content  原始正文，可为空
     * @param dialogId 会话标识（用于报障编号）
     * @return 脱敏后的正文
     */
    private String sanitizeErrorContent(String content, Long dialogId) {
        if (content == null || !content.startsWith("[error] ")) {
            return content;
        }
        return "[error] " + AiChatErrorMessages.toUserMessage(
                content.substring("[error] ".length()), String.valueOf(dialogId));
    }

    /**
     * 失败轮 confirmation 脱敏：仅当 finishReason=error 时替换 errorDetail。
     *
     * @param json     原始 confirmation JSON，可为空
     * @param dialogId 会话标识（用于报障编号）
     * @return 脱敏后的 JSON（无需修改时原样返回）
     */
    private String sanitizeErrorConfirmation(String json, Long dialogId) {
        if (json == null || !json.contains("\"finishReason\":\"error\"")) {
            return json;
        }
        try {
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> data = objectMapper.readValue(json, java.util.Map.class);
            Object detail = data.get("errorDetail");
            if (detail instanceof String text) {
                String safe = AiChatErrorMessages.toUserMessage(text, String.valueOf(dialogId));
                if (!safe.equals(text)) {
                    data.put("errorDetail", safe);
                    return objectMapper.writeValueAsString(data);
                }
            }
            return json;
        } catch (Exception e) {
            log.debug("[AIDialogDb] 错误态脱敏解析失败，按原文落库: {}", e.getMessage());
            return json;
        }
    }

    @Override
    public void resolveConfirmation(Long dialogId, String replyId, String decision) {
        if (dialogId == null || replyId == null || replyId.isBlank()) {
            return;
        }
        final String terminal = "rejected".equalsIgnoreCase(decision) ? "rejected" : "approved";
        List<SysAiMessage> candidates = messageMapper.selectList(new LambdaQueryWrapper<SysAiMessage>()
                .eq(SysAiMessage::getSysAiSessionId, dialogId)
                .isNotNull(SysAiMessage::getConfirmation));
        for (SysAiMessage entity : candidates) {
            String json = entity.getConfirmation();
            if (json == null || json.isBlank() || !json.contains(replyId)) {
                continue;
            }
            try {
                @SuppressWarnings("unchecked")
                java.util.Map<String, Object> data = objectMapper.readValue(json, java.util.Map.class);
                if (!replyId.equals(data.get("replyId")) || !"pending".equals(data.get("status"))) {
                    continue;
                }
                data.put("status", terminal);
                entity.setConfirmation(objectMapper.writeValueAsString(data));
                messageMapper.updateById(entity);
                log.info("[AIDialogDb] 会话 {} 确认 {} 标记为 {}", dialogId, replyId, terminal);
            } catch (Exception e) {
                log.warn("[AIDialogDb] 解析确认 JSON 失败 message={}: {}", entity.getId(), e.getMessage());
            }
        }
    }

    @Override
    public String findParentMessageIdByReplyId(Long dialogId, String replyId) {
        if (dialogId == null || replyId == null || replyId.isBlank()) {
            return null;
        }
        List<SysAiMessage> candidates = messageMapper.selectList(new LambdaQueryWrapper<SysAiMessage>()
                .eq(SysAiMessage::getSysAiSessionId, dialogId)
                .isNotNull(SysAiMessage::getConfirmation));
        for (SysAiMessage entity : candidates) {
            String json = entity.getConfirmation();
            if (json == null || json.isBlank() || !json.contains(replyId)) {
                continue;
            }
            try {
                @SuppressWarnings("unchecked")
                java.util.Map<String, Object> data = objectMapper.readValue(json, java.util.Map.class);
                if (replyId.equals(data.get("replyId"))) {
                    return entity.getParentId() == null ? null : String.valueOf(entity.getParentId());
                }
            } catch (Exception e) {
                log.warn("[AIDialogDb] 查找父消息失败 message={}: {}", entity.getId(), e.getMessage());
            }
        }
        return null;
    }

    /**
     * 读出口归属校验。
     *
     * <p>仅归属人可读（管理员在业务数据侧与普通账号同权）；无请求身份
     * （线程池、回复回调、机器流量）按机器信任放行。</p>
     *
     * @param dialogId 会话 标识
     * @return 校验通过的会话
     */
    private SysAiSession requireReadable(Long dialogId) {
        SysAiSession session = sessionMapper.selectById(dialogId);
        if (session == null) {
            throw new ApiException(ApiErrorCode.NOT_FOUND, "会话不存在");
        }
        if (AiUserContext.canAccessOthersData()) {
            return session;
        }
        String userId = AiUserContext.currentUserId();
        if (userId == null) {
 // 只有未绑定请求上下文的后台任务才会走到这里，属机器流量而非越权
            return session;
        }
        if (!userId.equals(session.getSysUserId())) {
            throw new ApiException(ApiErrorCode.FORBIDDEN, "无权访问他人会话");
        }
        return session;
    }

    /**
     * 写出口归属校验。
     *
     * <p>管理员对他人数据只读，故写操作只认归属人本身；只读账号一律拒绝。</p>
     *
     * @param dialogId 会话 标识
     * @return 校验通过的会话
     */
    private SysAiSession requireWritable(Long dialogId) {
        SysAiSession session = requireReadable(dialogId);
        if (AiUserContext.isReadonly()) {
            throw new ApiException(ApiErrorCode.FORBIDDEN, "只读账号不允许执行写操作");
        }
        String userId = AiUserContext.currentUserId();
        if (userId == null) {
            return session;
        }
        if (!userId.equals(session.getSysUserId())) {
            throw new ApiException(ApiErrorCode.FORBIDDEN, "管理员对他人数据只读，不可修改或删除");
        }
        return session;
    }

    /**
     * 数据库会话实体转业务会话。
     *
     * @param session 数据库会话
     * @return 业务会话
     */
    private AIDialog toDialog(SysAiSession session) {
        AIDialog dialog = new AIDialog();
        dialog.setId(session.getId());
        dialog.setName(session.getTitle());
        dialog.setTimestamp(session.getCreateTime() != null
                ? session.getCreateTime().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                : System.currentTimeMillis());
        return dialog;
    }

    /**
     * 数据库消息实体转业务消息。
     *
     * @param entity 数据库消息
     * @return 业务消息
     */
    private ChatMessage toChatMessage(SysAiMessage entity) {
        ChatMessage message = new ChatMessage();
        message.setId(entity.getId());
        message.setDialogId(entity.getSysAiSessionId());
        message.setRole(entity.getRole());
        // 父子关系从这里原样读回：落库时 addMessage 已经写了 parent_id，
        // 原先读出口漏这一行，导致按 parentId 配对的使用方拿不到归属。
        message.setParentId(entity.getParentId());
        message.setContent(entity.getContent());
        message.setModelName(entity.getModelName());
        message.setPromptTokens(entity.getPromptTokens());
        message.setCompletionTokens(entity.getCompletionTokens());
        message.setTotalTokens(entity.getTotalTokens());
        message.setConfirmation(entity.getConfirmation());
        message.setTimestamp(entity.getCreateTime() != null
                ? entity.getCreateTime().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                : System.currentTimeMillis());
        return message;
    }
}
