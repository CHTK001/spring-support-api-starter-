package com.chua.starter.server.support.service;

import com.chua.starter.server.support.server.model.ServerProtocolMetaVO;
import com.chua.starter.server.support.service.impl.ServerManageServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ServerManageService} 协议目录门户测试（经 {@code protocols()} 公开面）。
 *
 * <p>断言 SPI 动态发现协议的默认端口：Modbus 系三别名标准端口 502、FTP/FTPS 控制端口 21，
 * 以及目录内无重复别名、每项 {@code engines} 至少含默认引擎。本机类路径装配了
 * modbus starter（monitor 宿主带入）时才断言 Modbus 三项存在；未装配时只断言
 * 已出现的 FTP 项端口正确，不伪造缺失项。</p>
 */
class ServerManageServiceProtocolTest {

    private static Map<String, ServerProtocolMetaVO> catalog() {
        ServerManageServiceImpl service = new ServerManageServiceImpl(null, null, null, null);
        List<ServerProtocolMetaVO> protocols = service.protocols().getData();
        assertNotNull(protocols, "protocols() 必须返回目录，不得为空");
        return protocols.stream().collect(Collectors.toMap(
                ServerProtocolMetaVO::alias, Function.identity(), (a, b) -> a));
    }

    @Test
    void catalogHasNoDuplicateAliases() {
        ServerManageServiceImpl service = new ServerManageServiceImpl(null, null, null, null);
        List<ServerProtocolMetaVO> protocols = service.protocols().getData();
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
}
