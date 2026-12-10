package com.chua.starter.software.dto;

import com.chua.starter.software.service.SoftwareSettingService;
import java.util.List;
import java.util.Map;

public record SoftwareSettingView(Map<String, String> values, List<SoftwareSettingService.SettingDef> items) {
    public SoftwareSettingView {
        values = values == null ? Map.of() : Map.copyOf(values);
        items = items == null ? List.of() : List.copyOf(items);
    }
}

