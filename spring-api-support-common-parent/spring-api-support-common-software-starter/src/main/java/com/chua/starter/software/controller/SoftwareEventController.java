package com.chua.starter.software.controller;

import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.annotations.ApiReturnFormatIgnore;
import com.chua.starter.software.event.SoftwareEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Generated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@ApiReturnFormatIgnore
@RestController
@RequestMapping(value={"/ms/software/events"})
@Tag(name="Software Events", description="\u8f6f\u4ef6\u8d44\u6e90\u6a21\u5757\u7edf\u4e00 SSE \u4e8b\u4ef6\u6d41")
@Permission(role={"ADMIN", "SUPER_ADMIN"})
public class SoftwareEventController {
    private final SoftwareEventService eventService;

    @Operation(summary="\u8ba2\u9605\u8f6f\u4ef6\u8d44\u6e90\u4e8b\u4ef6\u6d41\uff08GET\uff09")
    @GetMapping
    public SseEmitter subscribeByGet() {
        return this.eventService.subscribe();
    }

    @Operation(summary="\u8ba2\u9605\u8f6f\u4ef6\u8d44\u6e90\u4e8b\u4ef6\u6d41\uff08POST\uff09")
    @PostMapping
    public SseEmitter subscribeByPost() {
        return this.eventService.subscribe();
    }

    @Generated
    public SoftwareEventController(SoftwareEventService eventService) {
        this.eventService = eventService;
    }
}

