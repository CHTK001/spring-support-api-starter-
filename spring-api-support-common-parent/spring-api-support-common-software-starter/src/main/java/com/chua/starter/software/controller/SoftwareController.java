package com.chua.starter.software.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.mybatis.utils.PageResultUtils;
import com.chua.starter.software.dto.SoftwareBatchCheckRequest;
import com.chua.starter.software.dto.SoftwareOption;
import com.chua.starter.software.dto.SoftwareQuery;
import com.chua.starter.software.entity.SwJob;
import com.chua.starter.software.entity.SwSoftware;
import com.chua.starter.software.entity.SwVersion;
import com.chua.starter.software.service.SoftwareCatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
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
@RequestMapping(value={"/ms/software/softwares"})
@Tag(name="Software Catalog", description="\u8f6f\u4ef6\u7ba1\u7406\uff1a\u5e73\u53f0 / \u67b6\u6784 / \u7248\u672c / \u6807\u7b7e")
@Permission(role={"ADMIN", "SUPER_ADMIN"})
public class SoftwareController {
    private final SoftwareCatalogService catalogService;

    @Operation(summary="\u5206\u9875\u67e5\u8be2\u8f6f\u4ef6\u6e05\u5355")
    @GetMapping(value={"/page"})
    public ReturnPageResult<SwSoftware> page(@ModelAttribute SoftwareQuery query) {
        return PageResultUtils.ok(this.catalogService.pageSoftware(query.pageNum(), query.pageSize(), query.keyword(), query.platform(), query.architecture(), query.tag(), query.status()));
    }

    @Operation(summary="\u67e5\u8be2\u5168\u90e8\u8f6f\u4ef6\u6807\u7b7e")
    @GetMapping(value={"/tags"})
    public ReturnResult<List<String>> tags() {
        return ReturnResult.ok(this.catalogService.listTags());
    }

    @Operation(summary="\u67e5\u8be2\u5168\u90e8\u8f6f\u4ef6\u5e73\u53f0")
    @GetMapping(value={"/platforms"})
    public ReturnResult<List<String>> platforms() {
        return ReturnResult.ok(this.catalogService.listPlatforms());
    }

    @Operation(summary="\u67e5\u8be2\u5168\u90e8\u8f6f\u4ef6\u67b6\u6784")
    @GetMapping(value={"/architectures"})
    public ReturnResult<List<String>> architectures() {
        return ReturnResult.ok(this.catalogService.listArchitectures());
    }

    @Operation(summary="\u67e5\u8be2\u8f6f\u4ef6\u4e0b\u62c9\u5019\u9009")
    @GetMapping(value={"/options"})
    public ReturnResult<List<SoftwareOption>> options() {
        return ReturnResult.ok(this.catalogService.listOptions());
    }

    @Operation(summary="\u67e5\u8be2\u8f6f\u4ef6")
    @GetMapping(value={"/{id}"})
    public ReturnResult<SwSoftware> get(@PathVariable Long id) {
        return ReturnResult.ok(this.catalogService.getSoftware(id));
    }

    @Operation(summary="\u66f4\u65b0\u8f6f\u4ef6")
    @PutMapping(value={"/{id}"})
    public ReturnResult<SwSoftware> update(@PathVariable Long id, @RequestBody SwSoftware form) {
        return ReturnResult.ok(this.catalogService.updateSoftware(id, form));
    }

    @Operation(summary="\u5220\u9664\u8f6f\u4ef6")
    @DeleteMapping(value={"/{id}"})
    public ReturnResult<Boolean> delete(@PathVariable Long id) {
        return ReturnResult.ok(this.catalogService.deleteSoftware(id));
    }

    @Operation(summary="\u67e5\u8be2\u8f6f\u4ef6\u7248\u672c\u5217\u8868")
    @GetMapping(value={"/{id}/versions"})
    public ReturnResult<List<SwVersion>> versions(@PathVariable Long id) {
        return ReturnResult.ok(this.catalogService.listVersions(id));
    }

    @Operation(summary="\u68c0\u67e5\u5355\u4e2a\u8f6f\u4ef6\u7684\u66f4\u65b0")
    @PostMapping(value={"/{id}/check"})
    public ReturnResult<SwJob> check(@PathVariable Long id, @RequestParam(defaultValue="false") boolean download, @RequestParam(required=false) Long directoryId) {
        return ReturnResult.ok(this.catalogService.checkSoftwareAsync(id, download, directoryId));
    }

    @Operation(summary="批量检查选中的软件")
    @PostMapping(value={"/check-batch"})
    public ReturnResult<SwJob> checkBatch(@RequestBody SoftwareBatchCheckRequest request) {
        return ReturnResult.ok(this.catalogService.checkSoftwaresAsync(request.softwareIds(), Boolean.TRUE.equals(request.download()), request.directoryId()));
    }

    @Operation(summary="\u4e0b\u8f7d\u8f6f\u4ef6\u7684\u6700\u65b0\u7248\u672c")
    @PostMapping(value={"/{id}/download-latest"})
    public ReturnResult<SwJob> downloadLatest(@PathVariable Long id, @RequestParam(required=false) Long directoryId) {
        return ReturnResult.ok(this.catalogService.downloadLatestAsync(id, directoryId));
    }

    @Generated
    public SoftwareController(SoftwareCatalogService catalogService) {
        this.catalogService = catalogService;
    }
}

