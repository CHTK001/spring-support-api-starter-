/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.chua.common.support.lang.code.ReturnResult
 *  com.chua.starter.common.support.annotations.Permission
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  lombok.Generated
 *  org.springframework.web.bind.annotation.DeleteMapping
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.PutMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package com.chua.starter.server.support.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.server.support.entity.MsServerHighlightRule;
import com.chua.starter.server.support.service.HighlightRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.Generated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name="主机高亮规则", description="进程/端口着色规则")
@RestController
@RequestMapping(value={"/ms/server/host/highlight-rules"})
public class HighlightRuleController {
    private final HighlightRuleService service;

    @Operation(summary="规则列表")
    @GetMapping
    public ReturnResult<List<MsServerHighlightRule>> list(@RequestParam(required=false) Long hostId) {
        return ReturnResult.ok(this.service.list(hostId));
    }

    @Operation(summary="规则列表（只含指定归属，供编辑界面区分主机级 / 全局）")
    @GetMapping(value={"/owned"})
    public ReturnResult<List<MsServerHighlightRule>> listOwned(@RequestParam(required=false) Long hostId) {
        return ReturnResult.ok(this.service.listOwned(hostId));
    }

    @Operation(summary="新增规则")
    @Permission(value={"admin"})
    @PostMapping
    public ReturnResult<MsServerHighlightRule> create(@RequestBody MsServerHighlightRule rule) {
        rule.setId(null);
        return ReturnResult.ok((Object)this.service.save(rule));
    }

    @Operation(summary="更新规则")
    @Permission(value={"admin"})
    @PutMapping(value={"/{id}"})
    public ReturnResult<MsServerHighlightRule> update(@PathVariable Long id, @RequestBody MsServerHighlightRule rule) {
        rule.setId(id);
        return ReturnResult.ok((Object)this.service.save(rule));
    }

    @Operation(summary="删除规则")
    @Permission(value={"admin"})
    @DeleteMapping(value={"/{id}"})
    public ReturnResult<Void> delete(@PathVariable Long id) {
        this.service.delete(id);
        return ReturnResult.ok();
    }

    @Generated
    public HighlightRuleController(HighlightRuleService service) {
        this.service = service;
    }
}

