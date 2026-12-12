/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.fasterxml.jackson.databind.JsonNode
 *  com.fasterxml.jackson.databind.ObjectMapper
 */
package com.chua.starter.server.support.util;

import com.chua.starter.server.support.model.BatteryRowVO;
import com.chua.starter.server.support.model.CredentialVO;
import com.chua.starter.server.support.model.DiskIoRowVO;
import com.chua.starter.server.support.model.GpuRowVO;
import com.chua.starter.server.support.model.HandleRowVO;
import com.chua.starter.server.support.model.MappingRowVO;
import com.chua.starter.server.support.model.MemoryModuleRowVO;
import com.chua.starter.server.support.model.ModuleRowVO;
import com.chua.starter.server.support.model.ProcessDetailVO;
import com.chua.starter.server.support.model.ProcessStackVO;
import com.chua.starter.server.support.model.SensorRowVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;

public final class SysInformerMapper {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private SysInformerMapper() {
    }

    public static JsonNode data(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            JsonNode root = MAPPER.readTree(raw);
            if (root == null || !root.path("ok").asBoolean(false)) {
                return null;
            }
            return root.path("data");
        }
        catch (Exception e) {
            return null;
        }
    }

    public static String errorOf(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            JsonNode root = MAPPER.readTree(raw);
            if (root == null || root.path("ok").asBoolean(false)) {
                return null;
            }
            JsonNode error = root.get("error");
            return error == null || error.isNull() ? null : error.asText();
        }
        catch (Exception e) {
            return null;
        }
    }

    public static ProcessDetailVO processDetail(String raw) {
        JsonNode data = SysInformerMapper.data(raw);
        if (data == null || !data.isObject()) {
            return null;
        }
        return new ProcessDetailVO(data.path("pid").asInt(), SysInformerMapper.integer(data, "ppid"), SysInformerMapper.text(data, "name"), SysInformerMapper.integer(data, "session_id"), SysInformerMapper.text(data, "user"), SysInformerMapper.integer(data, "uid"), SysInformerMapper.integer(data, "gid"), SysInformerMapper.text(data, "status"), SysInformerMapper.integer(data, "priority"), SysInformerMapper.text(data, "priority_class"), SysInformerMapper.number(data, "start_time_ms"), SysInformerMapper.number(data, "run_time_sec"), SysInformerMapper.bool(data, "is_wow64"), SysInformerMapper.bool(data, "is_elevated"), SysInformerMapper.bool(data, "is_protected"), SysInformerMapper.decimal(data, "cpu_usage"), SysInformerMapper.number(data, "rss"), SysInformerMapper.number(data, "virtual_memory"), SysInformerMapper.number(data, "private_bytes"), SysInformerMapper.number(data, "shared_bytes"), SysInformerMapper.integer(data, "thread_count"), SysInformerMapper.integer(data, "handle_count"), SysInformerMapper.number(data, "io_read_bytes"), SysInformerMapper.number(data, "io_written_bytes"), SysInformerMapper.number(data, "io_read_count"), SysInformerMapper.number(data, "io_write_count"), SysInformerMapper.text(data, "command_line"), SysInformerMapper.texts(data, "args"), SysInformerMapper.text(data, "exe_path"), SysInformerMapper.text(data, "cwd"));
    }

    public static List<ModuleRowVO> modules(String raw) {
        ArrayList<ModuleRowVO> rows = new ArrayList<ModuleRowVO>();
        JsonNode data = SysInformerMapper.data(raw);
        if (data == null || !data.isArray()) {
            return rows;
        }
        for (JsonNode node : data) {
            rows.add(new ModuleRowVO(SysInformerMapper.text(node, "name"), SysInformerMapper.text(node, "path"), SysInformerMapper.text(node, "base_address"), SysInformerMapper.number(node, "size"), SysInformerMapper.text(node, "version"), SysInformerMapper.text(node, "company"), SysInformerMapper.text(node, "description")));
        }
        return rows;
    }

    public static List<HandleRowVO> handles(String raw) {
        ArrayList<HandleRowVO> rows = new ArrayList<HandleRowVO>();
        JsonNode data = SysInformerMapper.data(raw);
        if (data == null || !data.isArray()) {
            return rows;
        }
        for (JsonNode node : data) {
            rows.add(new HandleRowVO(SysInformerMapper.text(node, "id"), SysInformerMapper.text(node, "kind"), SysInformerMapper.text(node, "name"), SysInformerMapper.text(node, "access"), SysInformerMapper.integer(node, "ref_count")));
        }
        return rows;
    }

    public static List<GpuRowVO> gpus(String raw) {
        ArrayList<GpuRowVO> rows = new ArrayList<GpuRowVO>();
        JsonNode data = SysInformerMapper.data(raw);
        if (data == null || !data.isArray()) {
            return rows;
        }
        for (JsonNode node : data) {
            rows.add(new GpuRowVO(SysInformerMapper.text(node, "vendor"), SysInformerMapper.text(node, "name"), SysInformerMapper.number(node, "memory_total"), SysInformerMapper.number(node, "memory_used"), SysInformerMapper.decimal(node, "usage"), SysInformerMapper.decimal(node, "temperature_c"), SysInformerMapper.decimal(node, "power_w"), SysInformerMapper.text(node, "driver_version")));
        }
        return rows;
    }

    public static List<SensorRowVO> sensors(String raw) {
        ArrayList<SensorRowVO> rows = new ArrayList<SensorRowVO>();
        JsonNode data = SysInformerMapper.data(raw);
        if (data == null || !data.isArray()) {
            return rows;
        }
        for (JsonNode node : data) {
            rows.add(new SensorRowVO(SysInformerMapper.text(node, "name"), SysInformerMapper.text(node, "kind"), SysInformerMapper.decimal(node, "value"), SysInformerMapper.text(node, "unit")));
        }
        return rows;
    }

    public static List<MappingRowVO> mappings(String raw) {
        ArrayList<MappingRowVO> rows = new ArrayList<MappingRowVO>();
        JsonNode data = SysInformerMapper.data(raw);
        if (data == null || !data.isArray()) {
            return rows;
        }
        for (JsonNode node : data) {
            rows.add(new MappingRowVO(SysInformerMapper.text(node, "base_address"), SysInformerMapper.number(node, "size"), SysInformerMapper.text(node, "protection"), SysInformerMapper.text(node, "kind"), SysInformerMapper.text(node, "path")));
        }
        return rows;
    }

    public static CredentialVO credential(String raw) {
        JsonNode data = SysInformerMapper.data(raw);
        if (data == null || !data.isObject()) {
            return null;
        }
        ArrayList<String> privileges = new ArrayList<String>();
        for (JsonNode item : data.path("privileges")) {
            String name = SysInformerMapper.text(item, "name");
            String state = SysInformerMapper.text(item, "state");
            if (name == null) {
                continue;
            }
            privileges.add((String)(state == null ? name : name + "=" + state));
        }
        return new CredentialVO(SysInformerMapper.text(data, "owner"), SysInformerMapper.text(data, "token_type"), SysInformerMapper.text(data, "impersonation_level"), SysInformerMapper.text(data, "integrity_level"), SysInformerMapper.bool(data, "elevated"), SysInformerMapper.texts(data, "groups"), privileges, SysInformerMapper.texts(data, "capabilities"), SysInformerMapper.text(data, "seccomp"), SysInformerMapper.bool(data, "no_new_privs"), SysInformerMapper.text(data, "security_label"), SysInformerMapper.texts(data, "entitlements"));
    }

    public static List<MemoryModuleRowVO> memoryModules(String raw) {
        ArrayList<MemoryModuleRowVO> rows = new ArrayList<MemoryModuleRowVO>();
        JsonNode data = SysInformerMapper.data(raw);
        if (data == null || !data.isArray()) {
            return rows;
        }
        for (JsonNode node : data) {
            rows.add(new MemoryModuleRowVO(SysInformerMapper.text(node, "slot"), SysInformerMapper.number(node, "capacity"), SysInformerMapper.text(node, "memory_type"), SysInformerMapper.integer(node, "speed_mhz"), SysInformerMapper.text(node, "manufacturer"), SysInformerMapper.text(node, "serial")));
        }
        return rows;
    }

    public static List<DiskIoRowVO> diskIo(String raw) {
        ArrayList<DiskIoRowVO> rows = new ArrayList<DiskIoRowVO>();
        JsonNode data = SysInformerMapper.data(raw);
        if (data == null || !data.isArray()) {
            return rows;
        }
        for (JsonNode node : data) {
            rows.add(new DiskIoRowVO(SysInformerMapper.text(node, "name"), SysInformerMapper.number(node, "read_bytes"), SysInformerMapper.number(node, "written_bytes"), SysInformerMapper.number(node, "read_count"), SysInformerMapper.number(node, "write_count"), SysInformerMapper.number(node, "queue_depth")));
        }
        return rows;
    }

    public static List<BatteryRowVO> batteries(String raw) {
        ArrayList<BatteryRowVO> rows = new ArrayList<BatteryRowVO>();
        JsonNode data = SysInformerMapper.data(raw);
        if (data == null || !data.isArray()) {
            return rows;
        }
        for (JsonNode node : data) {
            rows.add(new BatteryRowVO(SysInformerMapper.text(node, "name"), SysInformerMapper.decimal(node, "percentage"), SysInformerMapper.text(node, "state"), SysInformerMapper.number(node, "time_to_empty_sec"), SysInformerMapper.number(node, "time_to_full_sec")));
        }
        return rows;
    }

    public static ProcessStackVO stackTrace(String raw) {
        JsonNode root;
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            root = MAPPER.readTree(raw);
        }
        catch (Exception e) {
            return null;
        }
        if (root == null) {
            return null;
        }
        boolean ok = root.path("ok").asBoolean(false);
        JsonNode data = root.path("data");
        if (!ok || data == null || !data.isObject()) {
            JsonNode error = root.get("error");
            String reason = error == null || error.isNull() ? "调用栈不可用（平台未给出原因）" : error.asText();
            int failPid = 0;
            if (data != null && data.isObject() && data.hasNonNull("pid")) {
                failPid = data.path("pid").asInt();
            }
            return new ProcessStackVO(failPid, null, false, List.of(), reason);
        }
        ArrayList<ProcessStackVO.StackFrameVO> frames = new ArrayList<ProcessStackVO.StackFrameVO>();
        JsonNode list = data.path("frames");
        if (list.isArray()) {
            for (JsonNode node : list) {
                frames.add(new ProcessStackVO.StackFrameVO(SysInformerMapper.text(node, "address"), SysInformerMapper.text(node, "module"), SysInformerMapper.text(node, "module_offset"), SysInformerMapper.text(node, "symbol")));
            }
        }
        return new ProcessStackVO(data.path("pid").asInt(), SysInformerMapper.number(data, "tid"), SysInformerMapper.bool(data, "kernel") != null && SysInformerMapper.bool(data, "kernel") != false, frames, SysInformerMapper.text(data, "error"));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static Integer integer(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : Integer.valueOf(value.asInt());
    }

    private static Long number(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : Long.valueOf(value.asLong());
    }

    private static Double decimal(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : Double.valueOf(value.asDouble());
    }

    private static Boolean bool(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : Boolean.valueOf(value.asBoolean());
    }

    private static List<String> texts(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isArray()) {
            return List.of();
        }
        ArrayList<String> result = new ArrayList<String>(value.size());
        for (JsonNode item : value) {
            result.add(item.asText());
        }
        return result;
    }
}

