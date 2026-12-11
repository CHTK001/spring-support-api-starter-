package com.chua.starter.ai.support.channel;

import com.chua.common.support.spi.ServiceProvider;
import com.chua.starter.common.support.channel.AccountChannelAuthManager;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link AccountChannelAuthManager} 门户测试：渠道身份与登录方式的声明契约。
 *
 * <p>门户口径：调用方经 SPI 按名取实现（21 个注册名，含若干别名），用
 * {@code channel / displayName / accountTypes / loginMethod / priority /
 * supportsCheckin / status} 使用；真正的登录与拉模型需要真实上游，本用例
 * <b>不做任何真实授权</b>。</p>
 *
 * <p>断言的是「声明自洽」：渠道标识唯一（别名除外）、展示名非空、
 * 账号类型含默认 FIXED、登录方式取值合法、{@code status(空凭据)} 要么返回
 * 明确的未登录状态、要么显式报错——不得静默返回「已登录」。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
class AccountChannelAuthManagerTest {

    /**
     * 合法的登录方式取值（与前端登录引导一一对应）。
     */
    private static final Set<String> LOGIN_METHODS = Set.of(
            "keyless", "api-key", "device-code", "browser-oauth", "browser-device", "qr-code");

    /**
     * 本 classpath 下因缺可选依赖而无法实例化/调用的实现（实测）。
     */
    private static final Set<String> DEPENDENCY_BOUND = Set.of("MAGPIE");

    /**
     * 收集可实例化的实现（名称 → 实例）。
     *
     * @return 映射
     */
    private static Map<String, AccountChannelAuthManager> available() {
        ServiceProvider<AccountChannelAuthManager> provider =
                ServiceProvider.of(AccountChannelAuthManager.class);
        Map<String, AccountChannelAuthManager> map = new HashMap<>();
        for (String name : provider.getExtensions()) {
            try {
                AccountChannelAuthManager manager = provider.getExtension(name.toLowerCase());
                if (manager != null) {
                    map.put(name, manager);
                }
            } catch (Throwable ignored) {
                // 缺依赖的实现跳过
            }
        }
        return map;
    }

    /**
     * 注册表：渠道数量与实例化率，标识与展示名非空。
     */
    @Test
    void registryExposesChannelManagers() {
        ServiceProvider<AccountChannelAuthManager> provider =
                ServiceProvider.of(AccountChannelAuthManager.class);
        Set<String> names = provider.getExtensions();
        assertTrue(names.size() >= 15,
                "至少应登记 15 个渠道（实测 21），实际 " + names.size());

        Map<String, AccountChannelAuthManager> impls = available();
        assertTrue(impls.size() >= 15,
                "至少 15 个实现应能无参实例化，实际 " + impls.size());

        for (Map.Entry<String, AccountChannelAuthManager> entry : impls.entrySet()) {
            String name = entry.getKey();
            AccountChannelAuthManager manager = entry.getValue();
            assertNotNull(manager.channel(), name + ".channel() 不得为 null");
            assertFalse(manager.channel().isBlank(), name + ".channel() 不得为空白");
            assertNotNull(manager.displayName(), name + ".displayName() 不得为 null");
            assertFalse(manager.displayName().isBlank(), name + ".displayName() 不得为空白");
        }
    }

    /**
     * 渠道标识唯一性：不同实现类不得共用同一 channel()；别名必须指向同一实现类。
     */
    @Test
    void channelIdsAreUniquePerImplementation() {
        Map<String, AccountChannelAuthManager> impls = available();
        Map<String, Class<?>> classByChannel = new HashMap<>();

        for (Map.Entry<String, AccountChannelAuthManager> entry : impls.entrySet()) {
            AccountChannelAuthManager manager = entry.getValue();
            String channel = manager.channel();
            Class<?> previous = classByChannel.putIfAbsent(channel, manager.getClass());
            if (previous != null) {
                assertEquals(previous, manager.getClass(),
                        "渠道标识 " + channel + " 被两个不同实现共用: "
                                + previous.getSimpleName() + " / "
                                + manager.getClass().getSimpleName());
            }
        }
        assertTrue(classByChannel.size() >= 15,
                "唯一渠道标识应不少于 15 个，实际 " + classByChannel.size());

        // 显式验证别名：COPILOT 与 GITHUB-COPILOT 必须是同一实现
        AccountChannelAuthManager copilot = impls.get("COPILOT");
        AccountChannelAuthManager githubCopilot = impls.get("GITHUB-COPILOT");
        if (copilot != null && githubCopilot != null) {
            assertEquals(copilot.getClass(), githubCopilot.getClass(),
                    "COPILOT 与 GITHUB-COPILOT 必须指向同一实现");
            assertEquals(copilot.channel(), githubCopilot.channel(),
                    "别名必须共享同一渠道标识");
        }
    }

    /**
     * 声明自洽：账号类型含默认 FIXED，登录方式取值合法。
     */
    @Test
    void declarationsAreSelfConsistent() {
        for (Map.Entry<String, AccountChannelAuthManager> entry : available().entrySet()) {
            String name = entry.getKey();
            AccountChannelAuthManager manager = entry.getValue();

            Set<String> types = manager.accountTypes();
            assertNotNull(types, name + ".accountTypes() 不得为 null");
            assertFalse(types.isEmpty(), name + ".accountTypes() 不得为空");
            assertTrue(types.contains("FIXED"),
                    name + " 必须支持默认的 FIXED 账号类型，实际 " + types);

            String loginMethod = manager.loginMethod();
            assertNotNull(loginMethod, name + ".loginMethod() 不得为 null");
            assertFalse(loginMethod.isBlank(), name + ".loginMethod() 不得为空白");
            assertTrue(LOGIN_METHODS.contains(loginMethod),
                    name + " 的登录方式不在约定集合内: " + loginMethod + "，允许 " + LOGIN_METHODS);

            assertTrue(manager.priority() >= 0, name + ".priority() 不得为负");
            assertEquals(manager.priority(), manager.priority(), name + ".priority() 必须稳定");
        }
    }

    /**
     * 空凭据查询状态：必须给出明确的未登录态或显式报错，不得伪造「已登录」。
     */
    @Test
    void statusWithEmptyCredentialsNeverFakesLogin() {
        int checked = 0;
        for (Map.Entry<String, AccountChannelAuthManager> entry : available().entrySet()) {
            String name = entry.getKey();
            AccountChannelAuthManager manager = entry.getValue();
            Map<String, Object> status;
            try {
                status = manager.status(Map.of());
            } catch (Throwable t) {
                // 空凭据下显式失败是可接受形态
                assertNotNull(t.getMessage(), name + ".status(空) 的失败信息不得为空");
                continue;
            }
            assertNotNull(status, name + ".status(空) 不得返回 null");
            checked++;
            // 不得在没有凭据时声称已登录（常见字段为 loggedIn / login / authenticated）
            for (String key : new String[]{"loggedIn", "login", "authenticated"}) {
                Object value = status.get(key);
                if (value instanceof Boolean bool) {
                    assertFalse(bool, name + " 在没有凭据时不得声称已登录（" + key + "=true）");
                }
            }
        }
        assertTrue(checked >= 10,
                "至少 10 个实现应能在空凭据下返回状态，实际 " + checked);
    }

    /**
     * 登录入口的存在性只能做静态断言：{@code startLogin()} 会真的发起设备码/浏览器授权，
     * 测试里不得调用（会打开浏览器或长期阻塞）。这里只断言方法在接口上可被调用方取用。
     */
    @Test
    void loginEntrypointsAreDeclared() throws Exception {
        java.lang.reflect.Method start = AccountChannelAuthManager.class.getMethod("startLogin");
        java.lang.reflect.Method poll = AccountChannelAuthManager.class.getMethod("pollLogin", Map.class);
        java.lang.reflect.Method refresh = AccountChannelAuthManager.class.getMethod("refresh", Map.class);
        assertNotNull(start, "startLogin 必须在门户上声明");
        assertNotNull(poll, "pollLogin 必须在门户上声明");
        assertNotNull(refresh, "refresh 必须在门户上声明");
        assertTrue(start.getExceptionTypes().length > 0,
                "startLogin 声明受检异常，调用方必须处理失败路径");
    }
}
