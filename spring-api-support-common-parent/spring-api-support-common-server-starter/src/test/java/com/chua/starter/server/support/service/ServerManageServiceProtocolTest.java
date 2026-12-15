package com.chua.starter.server.support.service;

import com.chua.starter.server.support.server.model.ServerFilterDescriptor;
import com.chua.starter.server.support.server.model.ServerNodePrecheckVO;
import com.chua.starter.server.support.server.model.ServerNodeRequest;
import com.chua.starter.server.support.server.model.ServerNodeTemplateVO;
import com.chua.starter.server.support.server.model.ServerProtocolMetaVO;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ServerNodeRules} 纯规则门户测试（不构造服务、不依赖 mapper/registry）。
 *
 * <p>协议目录经 {@link ServerNodeRules#protocolCatalog()} 的公开面断言：SPI 动态发现协议的
 * 默认端口（Modbus 系 502、FTP/FTPS 控制端口 21）、目录无重复别名、每项 engines 至少含
 * 默认引擎。本机类路径装配了 modbus starter 时才断言 Modbus 三项存在；未装配时只断言
 * 已出现的 FTP 项端口正确，不伪造缺失项。</p>
 */
class ServerManageServiceProtocolTest {

    private static Map<String, ServerProtocolMetaVO> catalog() {
        List<ServerProtocolMetaVO> protocols = ServerNodeRules.protocolCatalog();
        assertNotNull(protocols, "protocolCatalog() 必须返回目录，不得为空");
        return protocols.stream().collect(Collectors.toMap(
                ServerProtocolMetaVO::alias, Function.identity(), (a, b) -> a));
    }

    @Test
    void catalogHasNoDuplicateAliases() {
        List<ServerProtocolMetaVO> protocols = ServerNodeRules.protocolCatalog();
        long distinct = protocols.stream().map(ServerProtocolMetaVO::alias).distinct().count();
        assertEquals(protocols.size(), distinct, "协议目录别名不得重复，实际 " + protocols);
    }

    @Test
    void ftpFamilyDefaultsToControlPort21() {
        Map<String, ServerProtocolMetaVO> byAlias = catalog();
        for (String alias : new String[]{"ftp", "ftps"}) {
            ServerProtocolMetaVO meta = byAlias.get(alias);
            assertNotNull(meta, "目录必须含 " + alias + "，实际别名 " + byAlias.keySet());
            assertEquals(21, meta.defaultPort(), alias + " 默认端口必须为控制端口 21");
        }
    }

    @Test
    void modbusFamilyDefaultsTo502WhenAssembled() {
        Map<String, ServerProtocolMetaVO> byAlias = catalog();
        boolean assembled = byAlias.containsKey("modbus") || byAlias.containsKey("modbus-tcp");
        if (!assembled) {
            return;
        }
        for (String alias : new String[]{"modbus", "modbus-tcp", "modbus-udp"}) {
            ServerProtocolMetaVO meta = byAlias.get(alias);
            assertNotNull(meta, "已装配 modbus 时目录必须含 " + alias);
            assertEquals(502, meta.defaultPort(), alias + " 默认端口必须为标准端口 502");
        }
    }

    @Test
    void everyItemCarriesEngine() {
        for (ServerProtocolMetaVO meta : catalog().values()) {
            assertTrue(meta.engines() != null && !meta.engines().isEmpty()
                            && meta.engines().contains(meta.defaultEngine()),
                    "每项 engines 必须至少含默认引擎，实际 " + meta);
        }
    }

    /** 预检纯校验：空名走 ERROR 而非抛错，归一化监听地址为 0.0.0.0，ok=false */
    @Test
    void precheckBlankNameIsErrorNotException() {
        ServerNodeRequest req = new ServerNodeRequest();
        req.setProtocol("http");
        req.setEngine("jdk");
        req.setHost("0.0.0.0");
        req.setPort(0);
        ServerNodePrecheckVO vo = ServerNodeRules.validate(req);
        assertNotNull(vo, "validate 必须恒返结论对象");
        assertFalse(vo.ok(), "空名预检必须不可保存");
        assertEquals("0.0.0.0", vo.resolvedHost());
        assertTrue(vo.issues().stream().anyMatch(i -> "ERROR".equals(i.level()) && "name".equals(i.field())),
                "空名必须回 name 级 ERROR，实际 " + vo.issues());
    }

    /** 预检纯校验：代理类缺后端地址/端口走 ERROR，字段键与前端表单对齐 */
    @Test
    void precheckProxyMissingBackendIsError() {
        ServerNodeRequest req = new ServerNodeRequest();
        req.setName("proxy-check-" + System.nanoTime());
        req.setProtocol("http-proxy");
        req.setEngine("jdk");
        req.setHost("0.0.0.0");
        req.setPort(0);
        ServerNodePrecheckVO vo = ServerNodeRules.validate(req);
        assertNotNull(vo, "validate 必须恒返结论对象");
        assertFalse(vo.ok(), "代理类缺后端地址预检必须不可保存");
        assertTrue(vo.issues().stream().anyMatch(i -> "backendHost".equals(i.field())), "应含 backendHost 错误，实际 " + vo.issues());
        assertTrue(vo.issues().stream().anyMatch(i -> "backendPort".equals(i.field())), "应含 backendPort 错误，实际 " + vo.issues());
    }

    /** 模板：每项 enabled=0 且无明文敏感值，套用后默认停止态 */
    @Test
    void templatesAreStoppedAndSecretFree() {
        List<ServerNodeTemplateVO.Template> templates = ServerNodeRules.templateList();
        assertFalse(templates.isEmpty(), "模板清单不得为空");
        for (ServerNodeTemplateVO.Template t : templates) {
            assertEquals(0, t.request().getEnabled(), "模板 " + t.id() + " 必须默认停止态");
            for (Map.Entry<String, Object> e : t.request().getConfig().entrySet()) {
                if (ServerNodeTemplateVO.isSensitiveKey(e.getKey())) {
                    assertTrue(e.getValue() == null || String.valueOf(e.getValue()).isBlank(),
                            "敏感键 " + e.getKey() + " 不得预置明文，实际 " + e.getValue());
                }
            }
        }
    }

    /** 导出掩码：深拷贝掩码敏感键，不改原对象 */
    @Test
    void maskedCopyMasksSensitiveKeys() {
        ServerNodeRequest src = new ServerNodeRequest();
        src.setName("mask-check");
        src.setProtocol("frp");
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("token", "abcd1234efgh");
        config.put("backendHost", "127.0.0.1");
        src.setConfig(config);
        src.setFilters(List.of(new ServerFilterDescriptor("f1", "", 1, true, Map.of("apiSecret", "supersecretvalue"))));
        ServerNodeRequest copy = ServerNodeTemplateVO.maskedCopy(src);
        assertTrue(String.valueOf(copy.getConfig().get("token")).contains("*"), "token 必须掩码，实际 " + copy.getConfig().get("token"));
        assertEquals("127.0.0.1", copy.getConfig().get("backendHost"));
        assertTrue(copy.getFilters().get(0).params().get("apiSecret").contains("*"), "过滤器敏感参数必须掩码");
        assertEquals("abcd1234efgh", src.getConfig().get("token"), "原对象不得被改动");
    }

    /** 批量 ID 去重：保持顺序、去重、钳制上限 200 */
    @Test
    void batchDedupeKeepsOrderAndCapsAt200() {
        assertEquals(List.of(), ServerNodeRules.dedupeIds(null));
        assertEquals(List.of(), ServerNodeRules.dedupeIds(List.of()));
        assertEquals(List.of(3L, 1L, 2L), ServerNodeRules.dedupeIds(
                java.util.Arrays.asList(3L, 1L, 3L, null, 2L, 1L)));
        java.util.List<Long> many = new java.util.ArrayList<>();
        for (long i = 1; i <= 250; i++) {
            many.add(i);
        }
        assertEquals(200, ServerNodeRules.dedupeIds(many).size(), "批量上限必须钳制为 200");
        assertEquals(ServerNodeRules.MAX_BATCH_IDS, 200);
    }

    /** 端口探活：刚释放的端口探活通过，已占用端口探活失败返回原因 */
    @Test
    void probeBindDetectsOccupiedPort() throws Exception {
        int freePort;
        try (var probe = new java.net.ServerSocket(0)) {
            freePort = probe.getLocalPort();
        }
        assertNull(ServerNodeRules.probeBind("127.0.0.1", freePort), "刚释放的端口探活应通过");
        try (var held = new java.net.ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))) {
            String fail = ServerNodeRules.probeBind("127.0.0.1", held.getLocalPort());
            assertNotNull(fail, "被占用端口探活必须返回失败原因");
        }
    }
}
