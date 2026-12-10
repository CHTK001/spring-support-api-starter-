package com.chua.starter.software.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.software.dto.SoftwareSettingView;
import com.chua.starter.software.service.SoftwareSettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value={"/ms/software/settings"})
@Tag(name="Software Settings", description="\u8f6f\u4ef6\u914d\u7f6e\uff1a\u4e0b\u8f7d\u5668\u53c2\u6570\u4e0e\u626b\u63cf\u7b56\u7565")
@Permission(role={"ADMIN", "SUPER_ADMIN"})
public class SoftwareSettingController {
    private final SoftwareSettingService settingService;

    @Operation(summary="\u67e5\u8be2\u8f6f\u4ef6\u914d\u7f6e")
    @GetMapping
    public ReturnResult<SoftwareSettingView> get() {
        return ReturnResult.ok(new SoftwareSettingView(this.settingService.all(), this.settingService.definitions0()));
    }

    @Operation(summary="\u4fdd\u5b58\u8f6f\u4ef6\u914d\u7f6e")
    @PutMapping
    public ReturnResult<SoftwareSettingView> save(@RequestBody Map<String, String> values) {
        Map<String, String> saved = this.settingService.save(values);
        return ReturnResult.ok(new SoftwareSettingView(saved, this.settingService.definitions0()));
    }

    @Generated
    public SoftwareSettingController(SoftwareSettingService settingService) {
        this.settingService = settingService;
    }
}

