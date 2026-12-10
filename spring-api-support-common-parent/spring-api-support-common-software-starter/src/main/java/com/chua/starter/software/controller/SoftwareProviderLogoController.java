package com.chua.starter.software.controller;

import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.software.service.ProviderLogoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 提供商图标（服务端取图）。
 *
 * <p>由服务端按提供商登记的官网地址抓取 favicon 并缓存，前端用 {@code <img>} 之外的
 * 带令牌请求取回；取不到返回 404，前端回落首字母图块。</p>
 */
@RestController
@RequestMapping(value = {"/ms/software/providers"})
@Tag(name = "Software Provider Logo", description = "软件提供商图标（服务端抓取并缓存）")
@Permission(role = {"ADMIN", "SUPER_ADMIN"})
public class SoftwareProviderLogoController {

    private final ProviderLogoService logoService;

    public SoftwareProviderLogoController(ProviderLogoService logoService) {
        this.logoService = logoService;
    }

    @Operation(summary = "读取提供商图标")
    @GetMapping(value = {"/{id}/logo"})
    public ResponseEntity<byte[]> logo(@PathVariable Long id) {
        ProviderLogoService.Logo logo = this.logoService.load(id);
        if (logo == null) {
            return ResponseEntity.notFound().build();
        }
        MediaType type;
        try {
            type = MediaType.parseMediaType(logo.contentType());
        } catch (RuntimeException e) {
            type = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .contentType(type)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(12)).cachePublic())
                .body(logo.bytes());
    }
}
