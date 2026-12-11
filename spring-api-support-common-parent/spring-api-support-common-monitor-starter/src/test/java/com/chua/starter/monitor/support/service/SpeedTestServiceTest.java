package com.chua.starter.monitor.support.service;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.monitor.support.entity.MsMonitorConfig;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestCapabilityVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestReportVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestSettingsVO;
import com.chua.starter.monitor.support.model.speedtest.SpeedTestTargetVO;
import com.chua.starter.monitor.support.service.impl.SpeedTestServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 网络测速门户测试。
 *
 * <p>被测对象是调用方真正使用的门户类型 {@link SpeedTestService}（Controller 只注入它），
 * 由本测试在公共 API 层面覆盖其内部协作者（CSV 解析、地址校验、条数上限、配置读写）。</p>
 *
 * <p>替身口径：只替换外部不可控依赖——{@link MonitorConfigService} 用内存 Map 顶替数据库，
 * Redis 传 {@code null}（实现已按「Redis 不可用只降级不阻断」处理），
 * 本地 CSV 用例落 {@link TempDir} 的真实文件。native 测速不在本测试范围（需要原生库与网络）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
class SpeedTestServiceTest {

    /**
     * 内存配置替身：只实现门户用到的方法，其余抛 Unsupported。
     */
    private static final class InMemoryConfig implements MonitorConfigService {

        private final Map<String, String> values = new HashMap<>();

        @Override
        public ReturnResult<MsMonitorConfig> findByKey(String key) {
            String v = values.get(key);
            if (v == null) {
                return ReturnResult.ok(null);
            }
            MsMonitorConfig e = new MsMonitorConfig();
            e.setMonitorConfigKey(key);
            e.setMonitorConfigValue(v);
            return ReturnResult.ok(e);
        }

        @Override
        public String getString(String key) {
            return values.get(key);
        }

        @Override
        public String getString(String key, String defaultValue) {
            String v = values.get(key);
            return v == null ? defaultValue : v;
        }

        @Override
        public int getInt(String key, int defaultValue) {
            String v = values.get(key);
            if (v == null) {
                return defaultValue;
            }
            try {
                return Integer.parseInt(v.trim());
            } catch (NumberFormatException e) {
                return defaultValue;
            }
        }

        @Override
        public long getLong(String key, long defaultValue) {
            return defaultValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defaultValue) {
            String v = values.get(key);
            return v == null ? defaultValue : Boolean.parseBoolean(v.trim());
        }

        @Override
        public ReturnResult<Map<String, String>> getAll() {
            return ReturnResult.ok(Map.copyOf(values));
        }

        @Override
        public List<MsMonitorConfig> listAll() {
            return List.of();
        }

        @Override
        public ReturnResult<MsMonitorConfig> upsert(MsMonitorConfig entity) {
            values.put(entity.getMonitorConfigKey(), entity.getMonitorConfigValue());
            return ReturnResult.ok(entity);
        }

        @Override
        public ReturnResult<Integer> upsertAll(List<MsMonitorConfig> entities) {
            entities.forEach(this::upsert);
            return ReturnResult.ok(entities.size());
        }
    }

    private InMemoryConfig config;

    private SpeedTestService service;

    /**
     * 每个用例都用干净的配置替身（不串状态）。
     */
    @BeforeEach
    void setUp() {
        config = new InMemoryConfig();
        // Redis 传 null：实现内部的缓存读写都包了 try/catch，缺失时退回实时解析
        service = new SpeedTestServiceImpl(config, null);
    }

    @Test
    @DisplayName("门户默认值：空配置时能力摘要回落到 down / per-ip / 10s / 并发 3")
    void defaultsWhenNothingConfigured() {
        ReturnResult<SpeedTestCapabilityVO> result = service.capability();
        assertTrue(result.isSuccess());
        SpeedTestCapabilityVO cap = result.getData();
        assertNotNull(cap);
        assertEquals("down", cap.direction(), "默认方向");
        assertEquals("per-ip", cap.mode(), "默认输出模式");
        assertEquals(10, cap.durationSeconds(), "默认时长 10 秒");
        assertEquals(3, cap.parallelism(), "默认并发 3");
        assertFalse(cap.internetEnabled(), "互联网目标默认关闭");
        assertEquals(0, cap.internetCount(), "未启用时互联网目标数为 0");
        assertTrue(cap.lanTargets().isEmpty(), "未配置时内网目标为空");
    }

    @Test
    @DisplayName("设置读写：保存后 capability 回读同一份配置（业务结论落到能力摘要）")
    void saveSettingsReflectedInCapability() {
        SpeedTestSettingsVO save = new SpeedTestSettingsVO(
                "up", "total", 30, 8,
                "192.168.50.101:5201#LAN-iperf3", false,
                "builtin", "", "CN.csv", 0);
        assertTrue(service.saveSettings(save).isSuccess());

        SpeedTestCapabilityVO cap = service.capability().getData();
        assertNotNull(cap);
        assertEquals("up", cap.direction());
        assertEquals("total", cap.mode());
        assertEquals(30, cap.durationSeconds());
        assertEquals(8, cap.parallelism());
        assertEquals(1, cap.lanTargets().size(), "内网目标应被解析为 1 条");
        assertEquals("192.168.50.101", cap.lanTargets().get(0).ip());
        assertEquals(5201, cap.lanTargets().get(0).port());
        assertEquals("LAN-iperf3", cap.lanTargets().get(0).label());
        assertEquals("LAN", cap.lanTargets().get(0).category());
    }

    @Test
    @DisplayName("设置校验：越界/非法枚举被拒，且配置不被部分写入（拒绝后仍保持原值）")
    void invalidSettingsRejectedWithoutPartialWrite() {
        // 先落一份合法配置
        assertTrue(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 15, 4, "10.0.0.1:5201#A", false,
                "builtin", "", "CN.csv", 0)).isSuccess());

        assertFalse(service.saveSettings(null).isSuccess(), "空配置");
        assertFalse(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 0, 4, "10.0.0.1:5201#A", false, "builtin", "", "CN.csv", 0)).isSuccess(),
                "时长 0");
        assertFalse(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 301, 4, "10.0.0.1:5201#A", false, "builtin", "", "CN.csv", 0)).isSuccess(),
                "时长 301");
        assertFalse(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 15, 0, "10.0.0.1:5201#A", false, "builtin", "", "CN.csv", 0)).isSuccess(),
                "并发 0");
        assertFalse(service.saveSettings(new SpeedTestSettingsVO(
                "updown", "per-ip", 15, 4, "10.0.0.1:5201#A", false, "builtin", "", "CN.csv", 0)).isSuccess(),
                "方向非法");
        assertFalse(service.saveSettings(new SpeedTestSettingsVO(
                "down", "each", 15, 4, "10.0.0.1:5201#A", false, "builtin", "", "CN.csv", 0)).isSuccess(),
                "模式非法");
        assertFalse(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 15, 4, "10.0.0.1:5201#A", false, "ftp", "", "CN.csv", 0)).isSuccess(),
                "来源非法");
        assertFalse(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 15, 4, "", false, "url", "ftp://host/a.csv", "CN.csv", 0)).isSuccess(),
                "自定义地址非 http(s)");
        assertFalse(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 15, 4, "10.0.0.1:notaport#A", false, "builtin", "", "CN.csv", 0)).isSuccess(),
                "内网目标端口非法");

        // 拒绝后配置必须保持原样（没有部分写入）
        SpeedTestCapabilityVO cap = service.capability().getData();
        assertNotNull(cap);
        assertEquals("down", cap.direction());
        assertEquals("per-ip", cap.mode());
        assertEquals(15, cap.durationSeconds());
        assertEquals(4, cap.parallelism());
        assertEquals(1, cap.lanTargets().size());
    }

    @Test
    @DisplayName("内网目标：多个目标用逗号/换行分隔都能解析，#标签可选")
    void lanTargetsAcceptMultipleSeparators() {
        assertTrue(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 10, 3,
                "192.168.50.101:5201#LAN-iperf3,\n10.0.0.2:5201#Second;172.16.0.5:5201",
                false, "builtin", "", "CN.csv", 0)).isSuccess());

        List<SpeedTestTargetVO> targets = service.targets().getData();
        assertNotNull(targets);
        assertEquals(3, targets.size(), "三个目标都应被解析");
        assertEquals("LAN-iperf3", targets.get(0).label());
        assertEquals("Second", targets.get(1).label());
        assertEquals("172.16.0.5", targets.get(2).ip(), "无标签目标用地址本身作展示");
    }

    @Test
    @DisplayName("互联网目标（本地 CSV 来源）：全部条目进入目标清单，条数上限生效")
    void internetTargetsFromLocalCsvHonoursLimit(@TempDir Path dir) throws Exception {
        Path csv = dir.resolve("nodes.csv");
        Files.writeString(csv, String.join("\n",
                "id,country_code,country,city,ip,host,port,supplier",
                "5396,CN,China,Suzhou,115.169.22.130,h1,8080,China Telecom JiangSu 5G",
                "43752,CN,China,Beijing,124.65.21.31,h2,8080,BJ Unicom",
                "59387,CN,China,NingBo,61.153.82.77,h3,8080,Zhejiang Telecom"),
                StandardCharsets.UTF_8);

        // 全部 3 条
        assertTrue(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 5, 1, "", true, "file", "", csv.toString(), 0)).isSuccess());
        List<SpeedTestTargetVO> all = service.targets().getData();
        assertNotNull(all);
        assertEquals(3, all.size(), "CSV 全部条目都应加载");
        assertEquals("Suzhou · China Telecom JiangSu 5G", all.get(0).label());
        assertEquals("INTERNET", all.get(0).category());
        assertEquals(8080, all.get(0).port());

        // 上限 2
        assertTrue(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 5, 1, "", true, "file", "", csv.toString(), 2)).isSuccess());
        assertEquals(2, service.targets().getData().size(), "上限应截断到 2 条");

        // 能力摘要的 internetCount 与目标清单一致
        assertEquals(2, service.capability().getData().internetCount());
    }

    @Test
    @DisplayName("互联网目标：本地 CSV 不存在时返回 0 条，不臆造目标也不报假数据")
    void internetTargetsMissingFileYieldsEmpty(@TempDir Path dir) {
        Path missing = dir.resolve("nope.csv");
        assertTrue(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 5, 1, "", true, "file", "", missing.toString(), 0)).isSuccess());

        assertTrue(service.targets().getData().isEmpty(), "文件缺失时目标为空");
        assertEquals(0, service.capability().getData().internetCount());
    }

    @Test
    @DisplayName("互联网目标关闭时：即使来源可用也不加载（开关是有效门禁）")
    void internetDisabledSkipsLoading(@TempDir Path dir) throws Exception {
        Path csv = dir.resolve("nodes.csv");
        Files.writeString(csv, "ip,port,city,supplier\n1.2.3.4,8080,Suzhou,Telecom\n",
                StandardCharsets.UTF_8);

        assertTrue(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 5, 1, "", false, "file", "", csv.toString(), 0)).isSuccess());

        assertTrue(service.targets().getData().isEmpty(), "关闭时不应加载互联网目标");
        assertFalse(service.capability().getData().internetEnabled());
        assertEquals(0, service.capability().getData().internetCount());
    }

    @Test
    @DisplayName("未装配 native 时拒绝发起测速：给出可安装指引，绝不返回空成功的假报告")
    void runWithoutNativeProviderIsRejected() {
        // 即便配置了目标，缺 native 实现也必须先拒绝（不能假装测出 0 吞吐）
        assertTrue(service.saveSettings(new SpeedTestSettingsVO(
                "down", "per-ip", 5, 1, "10.0.0.1:5201#A", false,
                "builtin", "", "CN.csv", 0)).isSuccess());

        ReturnResult<SpeedTestReportVO> result = service.run(null);
        assertFalse(result.isSuccess(), "缺 native 实现不应「成功」");
        assertNotNull(result.getMsg());
        // 实现给的是可安装指引文案（「内网测速需要 utils-support-native-iperf 制品…请安装后重启」），
        // 断言按「指向原生 iperf 能力」这一语义匹配，不写死某一措辞
        assertTrue(result.getMsg().contains("iperf"),
                "原因应指向原生 iperf 能力未装配，实际: " + result.getMsg());
    }
}
