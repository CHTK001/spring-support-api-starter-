package com.chua.starter.ai.support.service.impl;

import com.chua.starter.ai.support.entity.SysAiPricing;
import com.chua.starter.ai.support.mapper.SysAiPricingMapper;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * {@link SysAiPricingServiceImpl#saveManualPricing(SysAiPricing)} 单元测试。
 *
 * <p>不依赖数据库：用动态代理假实现 {@link SysAiPricingMapper}，捕获 insert/updateById 的实体，
 * 覆盖非 token 行免填 token 单价、billingMode/perRequestPrice 保留与归一。</p>
 *
 * @author CH
 * @since 4.0.0.56
 */
class SysAiPricingServiceImplManualPricingTest {

    /**
     * 非 token 行：不填 input/output，仅 unit price + billingMode，允许保存并原样落库（hours 归一为 hour）。
     */
    @Test
    void nonTokenRowIsAcceptedWithoutTokenPrices() throws Exception {
        AtomicReference<SysAiPricing> saved = new AtomicReference<>();
        SysAiPricingServiceImpl service = newService(saved);

        SysAiPricing input = new SysAiPricing();
        input.setProvider("probe-unit");
        input.setModel("zz-unit-probe");
        input.setCurrency("USD");
        input.setBillingMode("hours");
        input.setPerRequestPrice(0.111);

        SysAiPricing result = service.saveManualPricing(input);

        assertEquals("hour", result.getBillingMode());
        assertEquals(0.111, result.getPerRequestPrice());
        assertNull(result.getInputPricePer1k());
        assertNull(result.getOutputPricePer1k());
        assertEquals("manual", result.getSource());
        assertEquals("hour", saved.get().getBillingMode());
        assertEquals(0.111, saved.get().getPerRequestPrice());
    }

    /**
     * 按秒行：seconds 归一为 second。
     */
    @Test
    void secondModeIsNormalized() throws Exception {
        AtomicReference<SysAiPricing> saved = new AtomicReference<>();
        SysAiPricingServiceImpl service = newService(saved);

        SysAiPricing input = new SysAiPricing();
        input.setProvider("probe-unit");
        input.setModel("zz-unit-probe-second");
        input.setBillingMode("seconds");
        input.setPerRequestPrice(0.08);

        service.saveManualPricing(input);

        assertEquals("second", saved.get().getBillingMode());
        assertEquals(0.08, saved.get().getPerRequestPrice());
    }

    /**
     * token 行仍要求 input/output 至少一项。
     */
    @Test
    void tokenRowStillRequiresTokenPrice() throws Exception {
        SysAiPricingServiceImpl service = newService(new AtomicReference<>());

        SysAiPricing input = new SysAiPricing();
        input.setProvider("probe-unit");
        input.setModel("zz-token-empty");
        input.setBillingMode("token");

        assertThrows(IllegalArgumentException.class, () -> service.saveManualPricing(input));
    }

    /**
     * 非 token 行必须提供单位价。
     */
    @Test
    void nonTokenRowRequiresUnitPrice() throws Exception {
        SysAiPricingServiceImpl service = newService(new AtomicReference<>());

        SysAiPricing input = new SysAiPricing();
        input.setProvider("probe-unit");
        input.setModel("zz-hour-empty");
        input.setBillingMode("hour");

        assertThrows(IllegalArgumentException.class, () -> service.saveManualPricing(input));
    }

    /**
     * 构造服务：Lombok 生成的全参构造，除 SysAiPricingMapper 外其余依赖传 null
     * （saveManualPricing 只用到 mapper 与日志）。
     */
    private static SysAiPricingServiceImpl newService(AtomicReference<SysAiPricing> saved) throws Exception {
        SysAiPricingMapper mapper = (SysAiPricingMapper) Proxy.newProxyInstance(
                SysAiPricingServiceImplManualPricingTest.class.getClassLoader(),
                new Class<?>[]{SysAiPricingMapper.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("insert".equals(name) || "updateById".equals(name)) {
                        saved.set((SysAiPricing) args[0]);
                        return 1;
                    }
                    if ("selectOne".equals(name)) {
                        return null;
                    }
                    Class<?> type = method.getReturnType();
                    if (type == boolean.class) {
                        return false;
                    }
                    if (type == int.class || type == long.class) {
                        return 0;
                    }
                    return null;
                });

        Constructor<?> ctor = Arrays.stream(SysAiPricingServiceImpl.class.getDeclaredConstructors())
                .max(Comparator.comparingInt(Constructor::getParameterCount))
                .orElseThrow();
        ctor.setAccessible(true);
        Object[] values = new Object[ctor.getParameterCount()];
        Class<?>[] types = ctor.getParameterTypes();
        for (int i = 0; i < types.length; i++) {
            values[i] = SysAiPricingMapper.class.equals(types[i]) ? mapper : null;
        }
        return (SysAiPricingServiceImpl) ctor.newInstance(values);
    }
}
