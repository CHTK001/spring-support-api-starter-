package com.chua.starter.system.controller;

import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.system.validator.group.AddGroup;
import com.chua.starter.system.validator.group.UpdateGroup;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.annotations.SysLog;
import com.chua.starter.mybatis.entity.Query;
import com.chua.starter.mybatis.utils.PageResultUtils;
import com.chua.starter.oauth.client.support.constants.AuthConstant;
import com.chua.starter.system.pojo.message.MessageTemplateVO;
import com.chua.starter.system.pojo.message.TemplatePreviewRequest;
import com.chua.starter.system.pojo.message.TemplatePreviewResponse;
import com.chua.starter.system.service.SysMessagePushService;
import com.chua.starter.system.service.SysMessageTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import org.springframework.transaction.annotation.Transactional;
import java.util.Arrays;
import java.util.List;

/**
 * 消息模板接口 —— 数据源为账号侧统一模板库
 *
 * <p>本控制器只做契约代理：端点路径与字段名保持历史形状，
 * 模板标识为模板库字符串 UUID；存储与判重规则由账号模块统一实现。</p>
 *
 * @since 4.0.0.50
 * @author CH
 */
@Tag(name = "消息模板接口")
@RestController
@RequestMapping("/v2/message/template")
@RequiredArgsConstructor
public class SysMessageTemplateController {

    /**
     * 消息模板服务（模板库代理）
     */
    private final SysMessageTemplateService sysMessageTemplateService;

    /**
     * 消息推送服务，渠道侧模板同步由它执行
     */
    private final SysMessagePushService sysMessagePushService;

    /**
     * 模板分页列表
     *
     * @param query    分页查询条件
     * @param template 模板过滤条件
     * @return 模板分页列表
     */
    @Operation(summary = "消息模板分页列表")
    @GetMapping("/page")
    @Permission(value = "sys:message:template:page", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnPageResult<MessageTemplateVO> page(@ParameterObject Query<MessageTemplateVO> query,
                                                    @ParameterObject MessageTemplateVO template) {
        return PageResultUtils.ok(sysMessageTemplateService.pageForTemplate(query, template));
    }

    /**
     * 启用中的模板列表
     *
     * @return 启用中的模板列表
     */
    @Operation(summary = "消息模板列表")
    @GetMapping("/list")
    @Permission(value = "sys:message:template:list", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<List<MessageTemplateVO>> list() {
        return ReturnResult.ok(sysMessageTemplateService.listForTemplate());
    }

    /**
     * 新增模板
     *
     * @param template     待新增的模板
     * @param bindingResult 校验结果
     * @return 新增后的模板
     */
    @Operation(summary = "新增消息模板")
    @PostMapping("/save")
    @SysLog
    @Permission(value = "sys:message:template:add", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<MessageTemplateVO> save(@Validated(AddGroup.class) @RequestBody MessageTemplateVO template,
                                                BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }
        return sysMessageTemplateService.saveTemplate(template);
    }

    /**
     * 修改模板
     *
     * @param template      待修改的模板
     * @param bindingResult 校验结果
     * @return 修改结果
     */
    @Operation(summary = "修改消息模板")
    @PutMapping("/update")
    @SysLog
    @Permission(value = "sys:message:template:update", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Boolean> update(@Validated(UpdateGroup.class) @RequestBody MessageTemplateVO template,
                                        BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return ReturnResult.illegal(bindingResult.getAllErrors().getFirst().getDefaultMessage());
        }
        return sysMessageTemplateService.updateTemplate(template);
    }

    /**
     * 删除模板(支持批量)
     * @param sysMessageTemplateId 模板标识，多个用逗号分隔
     * @return Return结果 对象
     */
    @Operation(summary = "删除消息模板")
    @DeleteMapping("/delete")
    @SysLog
    @Transactional(rollbackFor = Exception.class)
    @Permission(value = "sys:message:template:delete", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Boolean> delete(@RequestParam String sysMessageTemplateId) {
        if (null == sysMessageTemplateId || sysMessageTemplateId.trim().isEmpty()) {
            return ReturnResult.illegal("模板ID不能为空");
        }
        List<String> idList = Arrays.stream(sysMessageTemplateId.split(",")).map(String::trim)
                .filter(s -> !s.isEmpty()).toList();
        return sysMessageTemplateService.deleteTemplate(idList);
    }

    /**
     * 模板渲染预览
     *
     * @param request 预览请求（模板 ID 与变量）
     * @return 渲染预览结果
     */
    @Operation(summary = "模板渲染预览")
    @PostMapping("/preview")
    @Permission(value = "sys:message:template:preview", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<TemplatePreviewResponse> preview(@RequestBody TemplatePreviewRequest request) {
        return sysMessageTemplateService.previewTemplate(request);
    }

    /**
     * 按渠道同步已审核模板(channel=EMAIL/SMS，为空默认 SMS)
     *
     * @param channel 渠道，可选
     * @return 同步条数
     */
    @Operation(summary = "按渠道同步模板")
    @PostMapping("/sync")
    @SysLog(module = "同步")
    @Permission(value = "sys:message:template:sync", role = {AuthConstant.ADMIN, AuthConstant.SUPER_ADMIN})
    public ReturnResult<Integer> sync(@RequestParam(required = false) String channel) {
        return sysMessagePushService.syncTemplates(channel);
    }
}
