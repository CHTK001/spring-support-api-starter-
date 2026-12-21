package com.chua.starter.software.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.software.dto.DownloadRequest;
import com.chua.starter.software.entity.SwJob;
import com.chua.starter.software.entity.SwProvider;
import com.chua.starter.software.entity.SwVersion;
import com.chua.starter.software.service.SoftwareLibraryService;import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 动态库管理：库目录配置（默认当前操作系统 lib）、本机动态库查询与在线库下载。
 */
@RestController
@RequestMapping(value={"/ms/software/libraries"})
@Tag(name="Software Libraries", description="\u52a8\u6001\u5e93\u7ba1\u7406\uff1a\u5e93\u76ee\u5f55\u914d\u7f6e\u3001\u672c\u673a\u52a8\u6001\u5e93\u67e5\u8be2\u4e0e\u5728\u7ebf\u5e93\u4e0b\u8f7d")
@Permission(role={"ADMIN", "SUPER_ADMIN"})
public class SoftwareLibraryController {
    private final SoftwareLibraryService libraryService;

    @Operation(summary="\u67e5\u8be2\u52a8\u6001\u5e93\u914d\u7f6e\uff08\u9ed8\u8ba4\u6307\u5411\u5f53\u524d\u64cd\u4f5c\u7cfb\u7edf lib\uff09")
    @GetMapping
    public ReturnResult<SoftwareLibraryService.LibraryConfigView> config() {
        return ReturnResult.ok(this.libraryService.config());
    }

    @Operation(summary="\u4fdd\u5b58\u52a8\u6001\u5e93\u76ee\u5f55\uff08\u7a7a\u4e32=\u81ea\u52a8\u6307\u5411\u5f53\u524d\u64cd\u4f5c\u7cfb\u7edf lib\uff09")
    @PutMapping
    public ReturnResult<SoftwareLibraryService.LibraryConfigView> save(@RequestBody Map<String, String> body) {
        String dir = body == null ? null : body.get("dir");
        return ReturnResult.ok(this.libraryService.setDir(dir));
    }

    @Operation(summary="\u626b\u63cf\u672c\u673a\u52a8\u6001\u5e93")
    @GetMapping(value={"/local"})
    public ReturnResult<List<SoftwareLibraryService.LocalLibrary>> local(@RequestParam(required=false) String keyword) {
        return ReturnResult.ok(this.libraryService.scanLocal(keyword));
    }

    @Operation(summary="\u5217\u51fa\u53ef\u4e0b\u8f7d\u7684\u5728\u7ebf\u52a8\u6001\u5e93")
    @GetMapping(value={"/online"})
    public ReturnResult<List<SwProvider>> online(@RequestParam(required=false) String keyword) {
        return ReturnResult.ok(this.libraryService.listOnline(keyword));
    }

    @Operation(summary="\u5217\u51fa\u4e00\u4e2a\u52a8\u6001\u5e93\u63d0\u4f9b\u5546\u7684\u7248\u672c\u6e05\u5355\uff08\u542b\u4e0b\u8f7d\u72b6\u6001\uff09")
    @GetMapping(value={"/{providerId}/versions"})
    public ReturnResult<List<SwVersion>> versions(@PathVariable Long providerId) {
        return ReturnResult.ok(this.libraryService.listProviderVersions(providerId));
    }

    @Operation(summary="\u4e0b\u8f7d\u52a8\u6001\u5e93\u5230\u914d\u7f6e\u7684\u5e93\u76ee\u5f55")
    @PostMapping(value={"/download"})
    public ReturnResult<SwJob> download(@RequestBody DownloadRequest request) {
        return ReturnResult.ok(this.libraryService.download(request.versionIds()));
    }

    @Generated
    public SoftwareLibraryController(SoftwareLibraryService libraryService) {
        this.libraryService = libraryService;
    }
}
