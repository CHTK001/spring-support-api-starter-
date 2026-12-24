package com.chua.starter.ai.support.configuration.agent;

import com.chua.starter.ai.capability.agent.QueryComplexityRouter;
import com.chua.starter.ai.capability.model.EffectiveChatModelResolver;
import com.chua.starter.ai.capability.setting.GlobalSettingReader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 复杂度模型路由：真实 {@link QueryComplexityRouter}，只桩掉设置服务与模型解析器。
 *
 * @author CH
 */
class QueryComplexityRouterTest {

    private final Map<String, String> settings = new HashMap<>();
    private QueryComplexityRouter router;

    @BeforeEach
    void setUp() {
        router = new QueryComplexityRouter(settingsService(), modelResolver());
        settings.put("agent_complexity_routing", "true");
        settings.put("agent_simple_model", "p1:small");
        settings.put("agent_complex_model", "p2:big");
    }

    @Test
    void shortPromptUsesSimpleModel() {
        QueryComplexityRouter.Selection selection = router.route("p0:default", "你好", null, false, false);
        assertNotNull(selection);
        assertEquals("p1", selection.providerId());
        assertEquals("small", selection.model());
        assertFalse(selection.complex());
    }

    @Test
    void codeBlockAndKeywordUseComplexModel() {
        QueryComplexityRouter.Selection selection = router.route("p0:default",
                "帮我分析这段代码\n```java\nint a = 1;\n```", null, false, false);
        assertNotNull(selection);
        assertEquals("p2", selection.providerId());
        assertEquals("big", selection.model());
        assertTrue(selection.complex());
    }

    @Test
    void explicitModelIsNeverOverridden() {
        assertNull(router.route("p3:mine", "你好", null, false, false));
    }

    @Test
    void blankModelIsRouted() {
        QueryComplexityRouter.Selection selection = router.route(null, "你好", null, false, false);
        assertEquals("p1", selection.providerId());
        assertEquals("small", selection.model());
        assertFalse(selection.complex());

        QueryComplexityRouter.Selection blankComplex = router.route("   ", "帮我分析这段代码", null, false, false);
        assertEquals("p2", blankComplex.providerId());
        assertEquals("big", blankComplex.model());
        assertTrue(blankComplex.complex());
    }

    @Test
    void signalsUpgradeToComplex() {
        List<Map<String, Object>> history = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            history.add(Map.of("role", "user", "content", "m" + i));
        }
        assertTrue(router.route("p0:default", "继续", history, false, false).complex());
        assertTrue(router.route("p0:default", "你好", null, false, true).complex());
        assertTrue(router.route("p0:default", "你好", null, true, false).complex());
        assertTrue(router.route("p0:default", "x".repeat(200), null, false, false).complex());
    }

    @Test
    void disabledSwitchKeepsRequestModel() {
        settings.put("agent_complexity_routing", "false");
        assertNull(router.route("p0:default", "分析", null, false, false));
    }

    @Test
    void unavailableModelKeepsRequestModel() {
        settings.put("agent_complex_model", "p9:off");
        assertNull(router.route("p0:default", "分析", null, false, false));
    }

    @Test
    void missingSimpleModelKeepsRequestModel() {
        settings.put("agent_simple_model", "");
        assertNull(router.route("p0:default", "你好", null, false, false));
    }

    private static EffectiveChatModelResolver modelResolver() {
        return new EffectiveChatModelResolver() {
            @Override
            public String resolve(String explicitModel) {
                return "p0:default";
            }

            @Override
            public List<String> candidates(String explicitModel) {
                return List.of("p0:default");
            }

            @Override
            public boolean isAvailable(String modelName) {
                return modelName != null && !modelName.startsWith("p9:");
            }
        };
    }

    private GlobalSettingReader settingsService() {
        InvocationHandler handler = (proxy, method, args) -> {
            String name = method.getName();
            if ("getStr".equals(name) || "getStrDirect".equals(name)) {
                Object field = args != null && args.length > 1 ? args[1] : null;
                return field == null ? null : settings.get(String.valueOf(field));
            }
            if ("getBool".equals(name)) {
                Object field = args != null && args.length > 1 ? args[1] : null;
                String value = field == null ? null : settings.get(String.valueOf(field));
                if (value == null) {
                    return args != null && args.length > 2 ? args[2] : Boolean.FALSE;
                }
                return Boolean.parseBoolean(value);
            }
            return defaultValue(method.getReturnType(), args);
        };
        return (GlobalSettingReader) Proxy.newProxyInstance(
                QueryComplexityRouterTest.class.getClassLoader(),
                new Class<?>[]{GlobalSettingReader.class}, handler);
    }

    private static Object defaultValue(Class<?> type, Object[] args) {
        if (Optional.class.equals(type)) {
            return Optional.empty();
        }
        if (List.class.equals(type)) {
            return new ArrayList<>();
        }
        if (Map.class.equals(type)) {
            return new LinkedHashMap<>();
        }
        if (boolean.class.equals(type)) {
            return false;
        }
        if (long.class.equals(type)) {
            return 0L;
        }
        if (double.class.equals(type)) {
            return 0D;
        }
        if (type.isPrimitive() && !void.class.equals(type)) {
            return 0;
        }
        return null;
    }
}
