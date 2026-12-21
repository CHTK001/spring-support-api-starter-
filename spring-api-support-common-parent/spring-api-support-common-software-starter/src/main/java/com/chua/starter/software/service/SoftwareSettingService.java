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
    public static final String KEY_ACCELERATOR = "software.download.accelerator";
    public static final String KEY_ACCELERATOR_BASE = "software.download.accelerator-base";
    public static final String KEY_CONNECT_TIMEOUT = "software.http.connect-timeout-seconds";
    public static final String KEY_READ_TIMEOUT = "software.http.read-timeout-seconds";
    public static final String KEY_PROXY = "software.http.proxy";
    public static final String KEY_SCAN_ON_STARTUP = "software.scan.on-startup";
    public static final String KEY_CHECK_ENABLED = "software.check.enabled";
    public static final String KEY_CHECK_INTERVAL = "software.check.interval-minutes";
    public static final String KEY_GITHUB_TOKEN = "software.github.token";
    public static final String KEY_LIBRARY_DIR = "software.library.dir";
    public static final String NAME_STYLE_ORIGINAL = "original";
    public static final String NAME_STYLE_PARSED = "parsed";
    /** 脱敏占位：回显给前端的掩码值，保存时原样带回表示不改。 */
    public static final String MASK = "********";
    private static final Map<String, SettingDef> DEFS = SoftwareSettingService.definitions();
    private final SwSettingMapper settingMapper;

    public Map<String, String> all() {
        LinkedHashMap<String, String> stored = new LinkedHashMap<String, String>();
        for (SwSetting row : this.settingMapper.selectList(Wrappers.<SwSetting>lambdaQuery().orderByAsc(SwSetting::getConfigKey))) {
            if (row.getConfigKey() == null) {
                continue;
            }
            stored.put(row.getConfigKey(), row.getConfigValue());
        }
        LinkedHashMap<String, String> result = new LinkedHashMap<String, String>();
        for (SettingDef def : DEFS.values()) {
            String value = (String)stored.get(def.key());
            String resolved = value == null || value.isBlank() ? def.defaultValue() : value;
            if (KEY_GITHUB_TOKEN.equals(def.key())) {
                resolved = resolved == null || resolved.isBlank() ? "" : MASK;
            }
            result.put(def.key(), resolved);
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
                if (def == null) {
                    continue;
                }
                if (KEY_GITHUB_TOKEN.equals(def.key()) && MASK.equals(entry.getValue() == null ? "" : entry.getValue().trim())) {
                    continue;
                }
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
        SoftwareSettingService.register(defs, new SettingDef(KEY_ACCELERATOR, "\u4e0b\u8f7d\u52a0\u901f\u8282\u70b9", "string", "", "\u7559\u7a7a\u8868\u793a\u76f4\u8fde\uff1b\u53ef\u9009 gh-proxy / gh-proxy-org / ghfast / custom\uff08\u4ec5\u52a0\u901f GitHub \u53d1\u5e03\u5305\uff1b\u5931\u8d25\u81ea\u52a8\u56de\u9000\u5230\u4e0b\u4e00\u4e2a\u8282\u70b9\uff0c\u6700\u540e\u56de\u9000\u539f\u59cb\u5730\u5740\uff09\uff1bcdn \u8868\u793a CDN \u524d\u7f00\u52a0\u901f\uff08\u4efb\u610f\u6587\u4ef6\u76f4\u94fe\uff0c\u4e0d\u9700\u8981\u767b\u5f55\uff09", "download", 0L, 0L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_ACCELERATOR_BASE, "\u81ea\u5b9a\u4e49\u52a0\u901f\u8282\u70b9\u5730\u5740", "string", "", "\u52a0\u901f\u8282\u70b9\u9009 custom \u6216 cdn \u65f6\u751f\u6548\uff1a\u5199\u524d\u7f00\uff08\u5982 https://my-mirror/\uff09\u6216\u542b {url} \u5360\u4f4d\u7b26\u7684\u6a21\u677f", "download", 0L, 0L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_CONNECT_TIMEOUT, "\u8fde\u63a5\u8d85\u65f6\uff08\u79d2\uff09", "int", "15", "HTTP \u5efa\u8fde\u8d85\u65f6", "http", 1L, 300L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_READ_TIMEOUT, "\u8bfb\u53d6\u8d85\u65f6\uff08\u79d2\uff09", "int", "30", "\u5355\u6b21\u8bf7\u6c42\u8bfb\u53d6\u8d85\u65f6", "http", 1L, 3600L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_PROXY, "HTTP \u4ee3\u7406", "string", "", "\u5f62\u5982 127.0.0.1:7897\uff0c\u7559\u7a7a\u8868\u793a\u76f4\u8fde", "http", 0L, 0L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_SCAN_ON_STARTUP, "\u542f\u52a8\u65f6\u626b\u63cf\u76ee\u5f55", "boolean", "false", "\u670d\u52a1\u542f\u52a8\u540e\u81ea\u52a8\u626b\u63cf\u5df2\u542f\u7528\u76ee\u5f55\uff0c\u626b\u63cf\u7ed3\u679c\u7ecf\u5168\u5c40 SSE \u63a8\u9001\u5230\u524d\u7aef", "scan", 0L, 0L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_CHECK_ENABLED, "\u5b9a\u65f6\u68c0\u67e5\u66f4\u65b0", "boolean", "false", "\u5f00\u542f\u540e\u7531\u540e\u7aef\u65f6\u95f4\u8f6e\u6309\u95f4\u9694\u81ea\u52a8\u68c0\u67e5\u5168\u90e8\u5df2\u542f\u7528\u63d0\u4f9b\u5546\u7684\u7248\u672c\uff1b\u5173\u95ed\u65f6\u53ea\u80fd\u624b\u52a8\u68c0\u67e5", "check", 0L, 0L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_CHECK_INTERVAL, "\u68c0\u67e5\u95f4\u9694\uff08\u5206\u949f\uff09", "int", "60", "\u5b9a\u65f6\u68c0\u67e5\u7684\u95f4\u9694\uff0c\u8303\u56f4 5-1440 \u5206\u949f", "check", 5L, 1440L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_GITHUB_TOKEN, "GitHub \u4ee4\u724c\uff08\u53ef\u9009\uff09", "string", "", "\u7559\u7a7a\u65f6\u533f\u540d\u8bbf\u95ee api.github.com\uff08\u6bcf\u5c0f\u65f6 60 \u6b21\uff09\uff1b\u586b\u5165 PAT \u53ef\u63d0\u9ad8\u5230 5000 \u6b21/\u5c0f\u65f6\uff0c\u5efa\u8bae\u53ea\u7ed9 public_repo \u53ea\u8bfb\u6743\u9650", "github", 0L, 0L));
        SoftwareSettingService.register(defs, new SettingDef(KEY_LIBRARY_DIR, "\u52a8\u6001\u5e93\u76ee\u5f55", "string", "", "\u5151\u7a7a\u81ea\u52a8\u6307\u5411\u5f53\u524d\u64cd\u4f5c\u7cfb\u7edf\u7684 lib\uff08Windows \u4e3a SystemRoot\\System32 \u7b49\uff1bLinux \u4e3a /usr/lib \u7b49\uff09\uff1b\u586b\u5199\u76ee\u5f55\u540e\uff0c\u52a8\u6001\u5e93\u4e0b\u8f7d\u843d\u76d8\u5230\u8be5\u76ee\u5f55", "library", 0L, 0L));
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

