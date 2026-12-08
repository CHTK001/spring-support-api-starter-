package com.chua.starter.message.support.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.task.message.MessageResponse;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.annotations.SysLog;
import com.chua.starter.common.support.api.permission.PermissionRules;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.message.support.api.MessageTemplateVO;
import com.chua.starter.message.support.entity.SysMessageLog;
import com.chua.starter.message.support.entity.SysMessageProvider;
import com.chua.starter.message.support.pojo.ChannelInfo;
import com.chua.starter.message.support.pojo.MessageContentSendRequest;
import com.chua.starter.message.support.pojo.MessageRecipientStatsVO;
import com.chua.starter.message.support.pojo.MessageSendRequest;
import com.chua.starter.message.support.pojo.SendByCodeRequest;
import com.chua.starter.message.support.pojo.TemplatePreviewRequest;
import com.chua.starter.message.support.pojo.TemplatePreviewResponse;
import com.chua.starter.message.support.service.SysMessageService;
import com.chua.starter.message.support.template.MessageTemplateService;
import com.chua.starter.message.support.validation.AddGroup;
import com.chua.starter.message.support.validation.UpdateGroup;
import com.chua.starter.mybatis.entity.Query;
import com.chua.starter.mybatis.utils.PageResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.MediaType;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * 消息推送接口：提供商、模板、发送编排、推送日志与阅读追踪。
 *
 * <p>消息业务统一归 message 模块，端点路径与字段契约保持不变；
 * 采用独立 Bean 名与 system 侧历史控制器区分，避免同名 Bean 冲突。</p>
 *
 * @author CH
 * @since 2026/08/03
 */
@Tag(name = "消息推送接口")
@RestController("messagePushController")
@RequestMapping("/v2/message")
@RequiredArgsConstructor
public class SysMessageController {

    private final SysMessageService sysMessageService;
    private final MessageTemplateService templateService;

    /** 管理员角色集合，与平台权限判定口径一致。 */
    private static final String[] ADMIN_ROLES =
            {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN};

    @Operation(summary = "提供商分页查询")
    @GetMapping("/provider/page")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnPageResult<SysMessageProvider> pageForProvider(@ParameterObject SysMessageProvider provider,
                                                                @RequestParam(value = "page", defaultValue = "1") long page,
                                                                @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        return PageResultUtils.ok(sysMessageService.pageForProvider(provider, page, pageSize));
    }

    @Operation(summary = "提供商列表查询")
    @GetMapping("/provider/list")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<List<SysMessageProvider>> listForProvider() {
        return ReturnResult.ok(sysMessageService.listForProvider());
    }

    @Operation(summary = "已注册消息渠道列表")
    @GetMapping("/channel/list")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<List<ChannelInfo>> listChannels() {
        return ReturnResult.ok(sysMessageService.listChannels());
    }

    @Operation(summary = "新增提供商")
    @PostMapping("/provider/save")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<SysMessageProvider> saveProvider(@RequestBody SysMessageProvider provider) {
        return sysMessageService.saveProvider(provider);
    }

    @Operation(summary = "更新提供商")
    @PutMapping("/provider/update")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Boolean> updateProvider(@RequestBody SysMessageProvider provider) {
        return sysMessageService.updateProvider(provider);
    }

    @Operation(summary = "删除提供商")
    @DeleteMapping("/provider/delete")
    @Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Boolean> deleteProvider(@RequestParam Integer providerId) {
        return sysMessageService.deleteProvider(providerId);
    }

    @Operation(summary = "消息模板分页列表")
    @GetMapping("/template/page")
    @Permission(value = "sys:message:template:page", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnPageResult<MessageTemplateVO> pageForTemplate(@ParameterObject Query<MessageTemplateVO> query,
                                                              @ParameterObject MessageTemplateVO template) {
        MessageTemplateVO condition = template == null ? MessageTemplateVO.empty() : template;
        Page<com.chua.starter.message.support.entity.SysMessageTemplate> page =
                new Page<>(query.getPage(), query.getPageSize());
        IPage<com.chua.starter.message.support.entity.SysMessageTemplate> records =
                templateService.page(page, condition.sysMessageTemplateName(), condition.sysMessageTemplateCode(),
                        condition.sysMessageChannel(), condition.sysMessageTemplateType(),
                        condition.sysMessageTemplateStatus());
        return PageResultUtils.ok(records.convert(MessageTemplateVO::from));
    }

    @Operation(summary = "消息模板列表")
    @GetMapping("/template/list")
    @Permission(value = "sys:message:template:list", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<List<MessageTemplateVO>> listForTemplate() {
        return ReturnResult.ok(templateService.list(null).stream()
                .filter(item -> Integer.valueOf(1).equals(item.getSysMessageTemplateStatus()))
                .map(MessageTemplateVO::from).toList());
    }

    @Operation(summary = "新增消息模板")
    @PostMapping("/template/save")
    @SysLog
    @Permission(value = "sys:message:template:add", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<MessageTemplateVO> saveTemplate(
            @Validated(AddGroup.class) @RequestBody MessageTemplateVO template, BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }
        try {
            return ReturnResult.ok(MessageTemplateVO.from(templateService.save(template.toTemplate())));
        } catch (RuntimeException e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Operation(summary = "修改消息模板")
    @PutMapping("/template/update")
    @SysLog
    @Permission(value = "sys:message:template:update", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Boolean> updateTemplate(
            @Validated(UpdateGroup.class) @RequestBody MessageTemplateVO template, BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }
        try {
            templateService.save(template.toTemplate());
            return ReturnResult.ok(Boolean.TRUE);
        } catch (RuntimeException e) {
            return ReturnResult.error(e.getMessage());
        }
    }

    @Operation(summary = "删除消息模板（支持批量）")
    @DeleteMapping("/template/delete")
    @SysLog
    @Transactional(rollbackFor = Exception.class)
    @Permission(value = "sys:message:template:delete", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Boolean> deleteTemplate(@RequestParam String sysMessageTemplateId) {
        if (sysMessageTemplateId == null || sysMessageTemplateId.isBlank()) {
            return ReturnResult.illegal("模板ID不能为空");
        }
        boolean removed = false;
        for (String id : Arrays.stream(sysMessageTemplateId.split(",")).map(String::trim)
                .filter(value -> !value.isEmpty()).toList()) {
            removed |= templateService.delete(id);
        }
        return ReturnResult.of(removed);
    }

    @Operation(summary = "模板内容渲染预览")
    @PostMapping("/template/preview")
    @Permission(value = "sys:message:template:preview", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<TemplatePreviewResponse> previewTemplate(@RequestBody TemplatePreviewRequest request) {
        return sysMessageService.previewTemplate(request);
    }

    @Operation(summary = "按渠道同步模板")
    @PostMapping("/template/sync")
    @SysLog(module = "同步")
    @Permission(value = "sys:message:template:sync", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Integer> syncTemplate(@RequestParam(required = false) String channel) {
        return sysMessageService.syncTemplates(channel);
    }

    @Operation(summary = "按模板ID发送消息")
    @PostMapping("/send")
    @SysLog(module = "发送")
    @Permission(value = "sys:message:send", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<List<MessageResponse>> send(@RequestBody MessageSendRequest request) {
        return sysMessageService.send(request);
    }

    @Operation(summary = "按模板编码发送消息")
    @PostMapping("/send/by-code")
    @SysLog(module = "发送")
    @Permission(value = "sys:message:send", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<List<MessageResponse>> sendByCode(@RequestBody SendByCodeRequest request) {
        return sysMessageService.sendByCode(request);
    }

    @Operation(summary = "按内容发送消息")
    @PostMapping("/send/content")
    @SysLog(module = "发送")
    @Permission(value = "sys:message:send", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<List<MessageResponse>> sendContent(@RequestBody MessageContentSendRequest request) {
        return sysMessageService.sendContent(request);
    }

    @Operation(summary = "消息送达/已读统计")
    @PostMapping("/recipient/stats")
    @Permission(value = "sys:message:send", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<MessageRecipientStatsVO> recipientStats(@RequestParam Long sysMessageId) {
        return ReturnResult.ok(sysMessageService.recipientStats(sysMessageId));
    }

    @Operation(summary = "推送日志分页查询")
    @GetMapping("/log/page")
    @Permission(value = "sys:message:log:page", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnPageResult<SysMessageLog> pageForLog(@ParameterObject SysMessageLog log,
                                                      @RequestParam(value = "page", defaultValue = "1") long page,
                                                      @RequestParam(value = "pageSize", defaultValue = "10") long pageSize) {
        return PageResultUtils.ok(sysMessageService.pageForLog(log, page, pageSize));
    }

    @Operation(summary = "清理推送日志")
    @PostMapping("/log/clean")
    @SysLog(module = "清理")
    @Transactional(rollbackFor = Exception.class)
    @Permission(value = "sys:message:log:clean", role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
    public ReturnResult<Integer> cleanLog(@RequestParam String beforeTime) {
        return sysMessageService.cleanLog(parseBeforeTime(beforeTime));
    }

    @Operation(summary = "邮件阅读追踪接口")
    @GetMapping(value = "/track/{token}", produces = MediaType.IMAGE_GIF_VALUE)
    public byte[] track(@PathVariable String token) {
        sysMessageService.markLogRead(token);
        return Base64.getDecoder().decode("R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7");
    }

    /** 截止时间内兼容 {@code yyyy-MM-dd} 与 ISO 本地时间串。 */
    private LocalDateTime parseBeforeTime(String beforeTime) {
        if (beforeTime == null || beforeTime.isBlank()) {
            return null;
        }
        String value = beforeTime.trim();
        try {
            return LocalDateTime.parse(value);
        } catch (Exception ignored) {
            // 退化为日期格式
        }
        try {
            return LocalDate.parse(value).atStartOfDay();
        } catch (Exception ignored) {
            return null;
        }
    }
}
