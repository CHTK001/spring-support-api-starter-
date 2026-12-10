package com.chua.starter.software.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.software.entity.SwSetting;
import com.chua.starter.software.mapper.SwSettingMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SoftwareSettingService {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareSettingService.class);
    public static final String KEY_SEGMENTED = "software.download.segmented";
    public static final String KEY_SEGMENTS = "software.download.segments";
    public static final String KEY_PART_PREFIX = "software.download.part-prefix";
    public static final String KEY_TIMEOUT_SECONDS = "software.download.timeout-seconds";
    public static final String KEY_NAME_STYLE = "software.download.name-style";
    public static final String KEY_CONNECT_TIMEOUT = "software.http.connect-timeout-seconds";
    public static final String KEY_READ_TIMEOUT = "software.http.read-timeout-seconds";
    public static final String KEY_PROXY = "software.http.proxy";
    public static final String KEY_SCAN_ON_STARTUP = "software.scan.on-startup";
    public static final String NAME_STYLE_ORIGINAL = "original";
    public static final String NAME_STYLE_PARSED = "parsed";
    private static final Map<String, SettingDef> DEFS = SoftwareSettingService.definitions();
    private final SwSettingMapper settingMapper;

    public Map<String, String> all() {
        LinkedHashMap<String, String> stored = new LinkedHashMap<String, String>();
        for (SwSetting row : this.settingMapper.selectList(Wrappers.<SwSetting>lambdaQuery().orderByAsc(SwSetting::getConfigKey))) {
            if (row.getConfigKey() == null) continue;
            stored.put(row.getConfigKey(), row.getConfigValue());
        }
        LinkedHashMap<String, String> result = new LinkedHashMap<String, String>();
        for (SettingDef def : DEFS.values()) {
            String value = (String)stored.get(def.key());
            result.put(def.key(), value == null || value.isBlank() ? def.defaultValue() : value);
        }
        return result;
    }

    public List<SettingDef> definitions0() {
        return new ArrayList<SettingDef>(DEFS.values());
    }

    public String get(String key) {
        SwSetting row = this.selectOne(key);
        if (row != null && row.getConfigValue() != null && !row.getConfigValue().isBlank()) {
            return row.getConfigValue().trim();
        }
        SettingDef def = DEFS.get(key);
        return def == null ? null : def.defaultValue();
    }

    public int getInt(String key) {
        String value = this.get(key);
        try {
            return Integer.parseInt(value == null ? "" : value.trim());
        }
        catch (NumberFormatException e) {
            SettingDef def = DEFS.get(key);
            return def == null ? 0 : Integer.parseInt(def.defaultValue());
        }
    }

    public long getLong(String key) {
        String value = this.get(key);
        try {
            return Long.parseLong(value == null ? "" : value.trim());
        }
        catch (NumberFormatException e) {
            SettingDef def = DEFS.get(key);
            return def == null ? 0L : Long.parseLong(def.defaultValue());
        }
    }

    public boolean getBoolean(String key) {
        String value = this.get(key);
        return "true".equalsIgnoreCase(value == null ? "" : value.trim()) || "1".equals(value == null ? "" : value.trim());
    }

    @Transactional(rollbackFor={Exception.class})
    public Map<String, String> save(Map<String, String> values) {
        if (values != null) {
            for (Map.Entry<String, String> entry : values.entrySet()) {
                SettingDef def = DEFS.get(entry.getKey());
                if (def == null) continue;
                String normalized = def.normalize(entry.getValue());
                SwSetting row = this.selectOne(def.key());
                if (row == null) {
                    row = new SwSetting();
                    row.setConfigKey(def.key());
                    row.setValueType(def.type());
                    row.setDescription(def.description());
                    row.setConfigValue(normalized);
                    this.settingMapper.insert(row);
                    continue;
                }
                row.setConfigValue(normalized);
                row.setValueType(def.type());
                row.setDescription(def.description());
                this.settingMapper.updateById(row);
            }
        }
        return this.all();
    }

    private SwSetting selectOne(String key) {
        return (SwSetting)this.settingMapper.selectOne((Wrappers.<SwSetting>lambdaQuery().eq(SwSetting::getConfigKey, (Object)key)).last("limit 1"));
    }

    private static Map<String, SettingDef> definitions() {
        LinkedHashMap<String, SettingDef> defs = new LinkedHashMap<String, SettingDef>();
        SoftwareSettingService.register(defs, new SettingDef(KEY_SEGMENTED, "\u5206\u7247\u4e0b\u8f7d", "boolean", "true", "\u5f00\u542f\u540e\u670d\u52a1\u7aef\u652f\u6301 Range \u65f6\u6309\u5206\u7247\u5e76\u53d1\u4e0b\u8f7d\uff1b\u4e0d\u652f\u6301 Range \u81ea\u52a8\u56de\u843d\u5355\u7ebf\u7a0b", "download", 0L, 0L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_SEGMENTS, "\u5206\u7247\u6570\u91cf", "int", "6", "\u5206\u7247\u5e76\u53d1\u7684\u7ebf\u7a0b\u6570\uff0c\u8303\u56f4 1-32", "download", 1L, 32L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_PART_PREFIX, "\u5206\u7247\u4e34\u65f6\u524d\u7f00", "string", "temp_", "\u5206\u7247\u4e34\u65f6\u6587\u4ef6\u524d\u7f00\uff0c\u4e0e\u6700\u7ec8\u6587\u4ef6\u540d\u62fc\u6210 <\u524d\u7f00><\u6587\u4ef6\u540d>.part<N>", "download", 0L, 0L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_TIMEOUT_SECONDS, "\u4e0b\u8f7d\u8d85\u65f6\uff08\u79d2\uff09", "int", "600", "\u5355\u4e2a\u6587\u4ef6\u7684\u603b\u4e0b\u8f7d\u65f6\u957f\u4e0a\u9650\uff0c\u8d85\u65f6\u4efb\u52a1\u6309\u5931\u8d25\u7ed3\u675f", "download", 30L, 86400L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_NAME_STYLE, "\u843d\u76d8\u547d\u540d\u98ce\u683c", "enum", NAME_STYLE_ORIGINAL, "original \u4fdd\u7559\u8fdc\u7a0b\u6587\u4ef6\u540d\uff1bparsed \u6309\u76ee\u5f55\u7ea6\u5b9a\u91cd\u547d\u540d\u4e3a <\u540d\u79f0>-<\u7248\u672c>-<\u5e73\u53f0>-<\u67b6\u6784>", "download", 0L, 0L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_CONNECT_TIMEOUT, "\u8fde\u63a5\u8d85\u65f6\uff08\u79d2\uff09", "int", "15", "HTTP \u5efa\u8fde\u8d85\u65f6", "http", 1L, 300L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_READ_TIMEOUT, "\u8bfb\u53d6\u8d85\u65f6\uff08\u79d2\uff09", "int", "30", "\u5355\u6b21\u8bf7\u6c42\u8bfb\u53d6\u8d85\u65f6", "http", 1L, 3600L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_PROXY, "HTTP \u4ee3\u7406", "string", "", "\u5f62\u5982 127.0.0.1:7897\uff0c\u7559\u7a7a\u8868\u793a\u76f4\u8fde", "http", 0L, 0L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_SCAN_ON_STARTUP, "\u542f\u52a8\u65f6\u626b\u63cf\u76ee\u5f55", "boolean", "false", "\u670d\u52a1\u542f\u52a8\u540e\u81ea\u52a8\u626b\u63cf\u5df2\u542f\u7528\u76ee\u5f55\uff0c\u626b\u63cf\u7ed3\u679c\u7ecf\u5168\u5c40 SSE \u63a8\u9001\u5230\u524d\u7aef", "scan", 0L, 0L));
        return defs;
    }

    private static void register(Map<String, SettingDef> defs, SettingDef def) {
        defs.put(def.key(), def);
    }

    @Generated
    public SoftwareSettingService(SwSettingMapper settingMapper) {
        this.settingMapper = settingMapper;
    }

    public record SettingDef(String key, String label, String type, String defaultValue, String description, String group, long min, long max) {
        public String normalize(String raw) {
            if (raw == null) {
                return this.defaultValue;
            }
            String value = raw.trim();
            switch (this.type) {
                case "boolean": {
                    return "true".equalsIgnoreCase(value) || "1".equals(value) ? "true" : "false";
                }
                case "int": 
                case "long": {
                    long parsed;
                    try {
                        parsed = Long.parseLong(value);
                    }
                    catch (NumberFormatException e) {
                        return this.defaultValue;
                    }
                    if (this.min > 0L && parsed < this.min) {
                        parsed = this.min;
                    }
                    if (this.max > 0L && parsed > this.max) {
                        parsed = this.max;
                    }
                    return String.valueOf(parsed);
                }
                case "enum": {
                    if (SoftwareSettingService.KEY_NAME_STYLE.equals(this.key)) {
                        return SoftwareSettingService.NAME_STYLE_PARSED.equalsIgnoreCase(value) ? SoftwareSettingService.NAME_STYLE_PARSED : SoftwareSettingService.NAME_STYLE_ORIGINAL;
                    }
                    return value.isEmpty() ? this.defaultValue : value;
                }
            }
            return value;
        }
    }
}

