package com.chua.starter.software.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.mybatis.utils.PageResultUtils;
import com.chua.starter.software.dto.DownloadRequest;
import com.chua.starter.software.dto.VersionBatchRequest;
import com.chua.starter.software.dto.VersionQuery;
import com.chua.starter.software.entity.SwJob;
import com.chua.starter.software.entity.SwVersion;
import com.chua.starter.software.service.SoftwareCatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Generated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value={"/ms/software/versions"})
@Tag(name="Software Versions", description="\u7248\u672c\u68c0\u7d22\u3001\u4e0b\u8f7d\u4e0e\u6587\u4ef6\u6e05\u7406")
@Permission(role={"ADMIN", "SUPER_ADMIN"})
public class SoftwareVersionController {
    private final SoftwareCatalogService catalogService;

    @Operation(summary="\u68c0\u7d22\u7248\u672c")
    @GetMapping(value={"/page"})
    public ReturnPageResult<SwVersion> page(@ModelAttribute VersionQuery query) {
        return PageResultUtils.ok(this.catalogService.pageVersions(query.pageNum(), query.pageSize(), query.keyword(), query.platform(), query.architecture(), query.downloaded(), query.softwareId()));
    }

    @Operation(summary="\u4e0b\u8f7d\u6307\u5b9a\u7248\u672c")
    @PostMapping(value={"/download"})
    public ReturnResult<SwJob> download(@RequestBody DownloadRequest request) {
        return ReturnResult.ok(this.catalogService.downloadAsync(request.versionIds(), request.directoryId()));
    }

    @Operation(summary="\u5220\u9664\u5df2\u4e0b\u8f7d\u7684\u7248\u672c\u6587\u4ef6")
    @DeleteMapping(value={"/{id}/file"})
    public ReturnResult<Boolean> deleteFile(@PathVariable Long id) {
        return ReturnResult.ok(this.catalogService.deleteVersionFile(id));
    }

    @Operation(summary="批量删除已下载的版本文件")
    @PostMapping(value={"/batch-delete-files"})
    public ReturnResult<Integer> deleteFiles(@RequestBody VersionBatchRequest request) {
        return ReturnResult.ok(this.catalogService.deleteVersionFiles(request.versionIds()));
    }

    @Operation(summary="批量删除版本记录")
    @PostMapping(value={"/batch-delete"})
    public ReturnResult<Integer> deleteBatch(@RequestBody VersionBatchRequest request) {
        return ReturnResult.ok(this.catalogService.deleteVersions(request.versionIds()));
    }

    @Operation(summary="\u5220\u9664\u7248\u672c\u8bb0\u5f55")
    @DeleteMapping(value={"/{id}"})
    public ReturnResult<Boolean> delete(@PathVariable Long id) {
        return ReturnResult.ok(this.catalogService.deleteVersion(id));
    }

    @Generated
    public SoftwareVersionController(SoftwareCatalogService catalogService) {
        this.catalogService = catalogService;
    }
}

