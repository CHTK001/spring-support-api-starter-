package com.chua.starter.ai.support.controller;

import com.chua.starter.ai.support.entity.SysAiServiceInstance;
import com.chua.starter.ai.support.mapper.SysAiServiceAccessLogMapper;
import com.chua.starter.ai.support.mapper.SysAiServiceInstanceMapper;
import com.chua.starter.ai.support.service.RuntimeLogService;
import com.chua.starter.ai.support.service.ServiceInstanceManager;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.net.ServerSocket;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 服务实例连通测试门户测试：只断言「实例不存在 / 未运行 / 端口可达」三态业务结论。
 *
 * <p>纯单元测试，不启动 Spring、不连数据库；外部协作者（Mapper、运行态管理器）
 * 用手写替身经门户公开构造注入，端口可达用例用 {@link ServerSocket} 自证网络。
 * 内部路径选择 helper 不单独建测试类。</p>
 */
class ServiceApiControllerTest {

    /** 手写运行态管理器：只控制 isRunning，其余构造依赖传 null（本测试不触达协议面） */
    private static final class StubManager extends ServiceInstanceManager {
        private boolean running;
        StubManager(boolean running) {
            super(null, null, null, null, null, null, null, null, null);
            this.running = running;
        }
        @Override
        public boolean isRunning(String instanceId) {
            return running;
        }
    }

    private static SysAiServiceInstanceMapper mapperReturning(SysAiServiceInstance inst, String id) {
        return (SysAiServiceInstanceMapper) Proxy.newProxyInstance(
                ServiceApiControllerTest.class.getClassLoader(),
                new Class<?>[]{SysAiServiceInstanceMapper.class},
                (proxy, method, args) -> {
                    if ("selectById".equals(method.getName()) && args != null && args.length == 1
                            && id.equals(String.valueOf(args[0]))) {
                        return inst;
                    }
                    Class<?> rt = method.getReturnType();
                    if (rt == boolean.class) return false;
                    if (rt == int.class) return 0;
                    if (rt == long.class) return 0L;
                    return null;
                });
    }

    private static ServiceApiController controller(SysAiServiceInstance inst, String id, boolean running) {
        return new ServiceApiController(
                mapperReturning(inst, id),
                null,
                new StubManager(running),
                null);
    }

    private static SysAiServiceInstance instance(String id, int port) {
        SysAiServiceInstance inst = new SysAiServiceInstance();
        inst.setInstanceId(id);
        inst.setPort(port);
        inst.setModelsEnabled(0);
        inst.setPricingEnabled(0);
        return inst;
    }

    @Test
    void missingInstanceIsRejected() {
        Map<String, Object> res = controller(null, "nope", false).testInstance("nope");

        assertEquals(Boolean.FALSE, res.get("ok"));
        assertEquals("实例不存在", res.get("error"));
    }

    @Test
    void stoppedInstanceReportsNotRunning() {
        Map<String, Object> res = controller(instance("inst-1", 18790), "inst-1", false).testInstance("inst-1");

        assertEquals(Boolean.FALSE, res.get("ok"));
        assertEquals("实例未运行，请先启动", res.get("error"));
    }

    @Test
    void runningInstanceWithOpenPortIsReachable() throws IOException {
        try (ServerSocket server = new ServerSocket(0)) {
            int port = server.getLocalPort();
            Map<String, Object> res = controller(instance("inst-2", port), "inst-2", true).testInstance("inst-2");

            assertEquals(Boolean.TRUE, res.get("ok"), String.valueOf(res));
            assertTrue(res.containsKey("latencyMs"));
        }
    }

    @Test
    void runningInstanceWithClosedPortFails() {
        int port;
        try (ServerSocket server = new ServerSocket(0)) {
            port = server.getLocalPort();
        } catch (IOException e) {
            throw new AssertionError(e);
        }

        Map<String, Object> res = controller(instance("inst-3", port), "inst-3", true).testInstance("inst-3");

        assertFalse(Boolean.TRUE.equals(res.get("ok")));
        assertTrue(String.valueOf(res.get("error")).startsWith("连接失败"));
    }
}
