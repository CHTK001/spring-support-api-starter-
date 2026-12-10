package com.chua.starter.software.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.mybatis.utils.PageResultUtils;
import com.chua.starter.software.dto.ProviderQuery;
import com.chua.starter.software.entity.SwJob;
import com.chua.starter.software.entity.SwProvider;
import com.chua.starter.software.service.SoftwareCatalogService;
import com.chua.starter.software.service.SoftwareProviderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value={"/ms/software/providers"})
@Tag(name="Software Providers", description="\u8f6f\u4ef6\u63d0\u4f9b\u5546\uff1a\u4e0b\u8f7d\u6a21\u677f\u3001\u7248\u672c\u6765\u6e90\u4e0e\u5b98\u7f51\u56fe\u6807")
@Permission(role={"ADMIN", "SUPER_ADMIN"})
public class SoftwareProviderController {
    private final SoftwareProviderService providerService;
    private final SoftwareCatalogService catalogService;

    @Operation(summary="\u5206\u9875\u67e5\u8be2\u8f6f\u4ef6\u63d0\u4f9b\u5546")
    @GetMapping(value={"/page"})
    public ReturnPageResult<SwProvider> page(@ModelAttribute ProviderQuery query) {
        return PageResultUtils.ok(this.providerService.page(query.pageNum(), query.pageSize(), query.keyword(), query.category(), query.enabled()));
    }

    @Operation(summary="\u5217\u51fa\u5168\u90e8\u5df2\u542f\u7528\u63d0\u4f9b\u5546")
    @GetMapping(value={"/options"})
    public ReturnResult<List<SwProvider>> options() {
        return ReturnResult.ok(this.providerService.listEnabled());
    }

    @Operation(summary="\u63d0\u4f9b\u5546\u5206\u7c7b\u8ba1\u6570")
    @GetMapping(value={"/categories"})
    public ReturnResult<Map<String, Long>> categories() {
        return ReturnResult.ok(this.providerService.countByCategory());
    }

    @Operation(summary="\u67e5\u8be2\u8f6f\u4ef6\u63d0\u4f9b\u5546")
    @GetMapping(value={"/{id}"})
    public ReturnResult<SwProvider> get(@PathVariable Long id) {
        return ReturnResult.ok(this.providerService.get(id));
    }

    @Operation(summary="\u65b0\u5efa\u8f6f\u4ef6\u63d0\u4f9b\u5546")
    @PostMapping
    public ReturnResult<SwProvider> create(@RequestBody SwProvider form) {
        return ReturnResult.ok(this.providerService.create(form));
    }

    @Operation(summary="\u66f4\u65b0\u8f6f\u4ef6\u63d0\u4f9b\u5546")
    @PutMapping(value={"/{id}"})
    public ReturnResult<SwProvider> update(@PathVariable Long id, @RequestBody SwProvider form) {
        return ReturnResult.ok(this.providerService.update(id, form));
    }

    @Operation(summary="\u5220\u9664\u8f6f\u4ef6\u63d0\u4f9b\u5546")
    @DeleteMapping(value={"/{id}"})
    public ReturnResult<Boolean> delete(@PathVariable Long id) {
        return ReturnResult.ok(this.providerService.delete(id));
    }

    @Operation(summary="\u5bfc\u5165\u5185\u7f6e\u63d0\u4f9b\u5546\u6a21\u677f")
    @PostMapping(value={"/import-builtin"})
    public ReturnResult<Integer> importBuiltin() {
        return ReturnResult.ok(this.providerService.importBuiltinIfAbsent());
    }

    @Operation(summary="\u68c0\u67e5\u5355\u4e2a\u63d0\u4f9b\u5546\u7684\u66f4\u65b0")
    @PostMapping(value={"/{id}/check"})
    public ReturnResult<SwJob> check(@PathVariable Long id, @RequestParam(defaultValue="false") boolean download, @RequestParam(required=false) Long directoryId) {
        return ReturnResult.ok(this.catalogService.checkProviderAsync(id, download, directoryId));
    }

    @Operation(summary="\u68c0\u67e5\u5168\u90e8\u63d0\u4f9b\u5546\u7684\u66f4\u65b0")
    @PostMapping(value={"/check-all"})
    public ReturnResult<SwJob> checkAll(@RequestParam(defaultValue="false") boolean download, @RequestParam(required=false) Long directoryId) {
        return ReturnResult.ok(this.catalogService.checkAllAsync(download, directoryId));
    }

    @Generated
    public SoftwareProviderController(SoftwareProviderService providerService, SoftwareCatalogService catalogService) {
        this.providerService = providerService;
        this.catalogService = catalogService;
    }
}

