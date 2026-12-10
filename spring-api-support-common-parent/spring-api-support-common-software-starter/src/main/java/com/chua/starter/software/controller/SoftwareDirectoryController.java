package com.chua.starter.software.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.software.entity.SwDirectory;
import com.chua.starter.software.entity.SwJob;
import com.chua.starter.software.service.SoftwareDirectoryService;
import com.chua.starter.software.service.SoftwareJobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value={"/ms/software/directories"})
@Tag(name="Software Directories", description="\u8f6f\u4ef6\u8d44\u6e90\u76ee\u5f55\uff1a\u914d\u7f6e\u3001\u63a2\u6d4b\u4e0e\u626b\u63cf")
@Permission(role={"ADMIN", "SUPER_ADMIN"})
public class SoftwareDirectoryController {
    private final SoftwareDirectoryService directoryService;
    private final SoftwareJobService jobService;

    @Operation(summary="\u5217\u51fa\u5168\u90e8\u8f6f\u4ef6\u76ee\u5f55")
    @GetMapping
    public ReturnResult<List<SwDirectory>> list() {
        return ReturnResult.ok(this.directoryService.list());
    }

    @Operation(summary="\u67e5\u8be2\u8f6f\u4ef6\u76ee\u5f55")
    @GetMapping(value={"/{id}"})
    public ReturnResult<SwDirectory> get(@PathVariable Long id) {
        return ReturnResult.ok(this.directoryService.get(id));
    }

    @Operation(summary="\u65b0\u5efa\u8f6f\u4ef6\u76ee\u5f55")
    @PostMapping
    public ReturnResult<SwDirectory> create(@RequestBody SwDirectory form) {
        return ReturnResult.ok(this.directoryService.create(form));
    }

    @Operation(summary="\u66f4\u65b0\u8f6f\u4ef6\u76ee\u5f55")
    @PutMapping(value={"/{id}"})
    public ReturnResult<SwDirectory> update(@PathVariable Long id, @RequestBody SwDirectory form) {
        return ReturnResult.ok(this.directoryService.update(id, form));
    }

    @Operation(summary="\u5220\u9664\u8f6f\u4ef6\u76ee\u5f55")
    @DeleteMapping(value={"/{id}"})
    public ReturnResult<Boolean> delete(@PathVariable Long id) {
        return ReturnResult.ok(this.directoryService.delete(id));
    }

    @Operation(summary="\u63a2\u6d4b\u76ee\u5f55\u53ef\u8bfb\u6027\u4e0e\u5b89\u88c5\u5305\u6570\u91cf")
    @GetMapping(value={"/{id}/probe"})
    public ReturnResult<Map<String, Object>> probe(@PathVariable Long id) throws IOException {
        return ReturnResult.ok(this.directoryService.probe(id));
    }

    @Operation(summary="\u626b\u63cf\u6307\u5b9a\u76ee\u5f55")
    @PostMapping(value={"/{id}/scan"})
    public ReturnResult<SwJob> scan(@PathVariable Long id) {
        return ReturnResult.ok(this.directoryService.scanAsync(this.jobService, id));
    }

    @Operation(summary="\u626b\u63cf\u5168\u90e8\u5df2\u542f\u7528\u76ee\u5f55")
    @PostMapping(value={"/scan-all"})
    public ReturnResult<SwJob> scanAll() {
        return ReturnResult.ok(this.directoryService.scanAllAsync(this.jobService));
    }

    @Generated
    public SoftwareDirectoryController(SoftwareDirectoryService directoryService, SoftwareJobService jobService) {
        this.directoryService = directoryService;
        this.jobService = jobService;
    }
}

