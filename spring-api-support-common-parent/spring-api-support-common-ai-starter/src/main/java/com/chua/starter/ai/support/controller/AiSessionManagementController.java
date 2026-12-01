package com.chua.starter.ai.support.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.ai.support.service.AiSessionManagementService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 登录用户的会话管理只读入口；身份与本人/管理员校验由查询服务统一执行。
 *
 * @author CH
 */
@RestController
@RequestMapping("/v2/session-management")
@RequiredArgsConstructor
public class AiSessionManagementController {

    /** 会话管理查询，不复用聊天会话的读写入口。 */
    private final AiSessionManagementService service;

    /**
     * @param scope 本人或全部用户 @param archive 归档范围 @param keyword 标题、模型或会话编号
     * @param page 页码 @param pageSize 页大小 @return 真实分页结果
     */
    @GetMapping
    public ReturnResult<AiSessionManagementService.SessionPage> list(
            @RequestParam(value = "scope", defaultValue = "mine") String scope,
            @RequestParam(value = "archive", defaultValue = "all") String archive,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return ReturnResult.ok(service.list(scope, archive, keyword, page, pageSize));
    }

    /** @param id 会话主键 @return 已存在且有权读取的会话详情 */
    @GetMapping("/{id}")
    public ReturnResult<AiSessionManagementService.SessionDetail> detail(@PathVariable("id") String id) {
        return ReturnResult.ok(service.detail(id));
    }

    /** @param id 会话主键 @param keyword 正文关键字 @param page 页码 @param pageSize 页大小 @return 只读消息页 */
    @GetMapping("/{id}/messages")
    public ReturnResult<AiSessionManagementService.MessagePage> messages(
            @PathVariable("id") String id,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return ReturnResult.ok(service.messages(id, keyword, page, pageSize));
    }
}
