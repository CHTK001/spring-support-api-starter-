package com.chua.starter.ai.support.manage.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link ModelPriceOverviewService} 计费单位单元测试。
 *
 * <p>服务依赖 Mapper，本测试通过反射直接驱动内部聚合模型（ModelGroup / Quote / PricingDetail），
 * 覆盖：hour/second 归一、非 token 报价不进 minPrice/band、cheapest 按单位比较。</p>
 *
 * @author CH
 * @since 4.0.0.56
 */
class ModelPriceOverviewServiceTest {

    /**
     * 内部类前缀。
     */
    private static final String NESTED = "com.chua.starter.ai.support.manage.service.ModelPriceOverviewService$";

    /**
     * 归一：登记表写法 hour/hours/asr → hour，second/seconds/video → second，其余小写透传。
     */
    @Test
    void normalizeBillingModeAcceptsRegisterUnits() throws Exception {
        Class<?> service = com.chua.common.support.reflection.ReflectUtils.loadClass("com.chua.starter.ai.support.manage.service.ModelPriceOverviewService");
        Method normalize = service.getDeclaredMethod("normalizeBillingMode", String.class);
        normalize.setAccessible(true);

        assertEquals("hour", normalize.invoke(null, "hour"));
        assertEquals("hour", normalize.invoke(null, "hours"));
        assertEquals("hour", normalize.invoke(null, "ASR"));
        assertEquals("second", normalize.invoke(null, "second"));
        assertEquals("second", normalize.invoke(null, "seconds"));
        assertEquals("second", normalize.invoke(null, "video"));
        assertEquals("image", normalize.invoke(null, "IMAGE"));
        assertEquals("token", normalize.invoke(null, "token"));
        assertNull(normalize.invoke(null, (Object) null));
    }

    /**
     * 按小时报价即使带了 input/output 也不进入 minPrice / maxPrice / band。
     */
    @Test
    void hourQuoteStaysOutOfTokenComparison() throws Exception {
        Object group = newGroup("probe-hour");
        merge(group, "GROQ", bd("100"), bd("200"), null, null, "pricing:manual", detail("hour", "0.111"));

        Map<String, Object> map = toMap(group);
        assertNull(map.get("minPrice"));
        assertNull(map.get("maxPrice"));
        assertNull(map.get("band"));

        Map<String, Object> quote = firstQuote(map);
        assertNull(quote.get("price"));
        assertEquals("hour", quote.get("billingMode"));
        assertEquals(0, bd("0.111").compareTo((BigDecimal) quote.get("perRequestPrice")));
        assertEquals(Boolean.TRUE, quote.get("cheapest"));
    }

    /**
     * token + hour 混合模型：minPrice / band 只由 token 报价决定，hour 报价仍可独立标最低。
     */
    @Test
    void tokenMinPriceIgnoresHourQuote() throws Exception {
        Object group = newGroup("probe-mixed");
        merge(group, "TOKEN-PROVIDER", bd("2"), bd("4"), null, null, "metrics", null);
        merge(group, "GROQ", null, null, null, null, "pricing:manual", detail("hour", "0.111"));

        Map<String, Object> map = toMap(group);
        assertEquals(0, bd("4").compareTo((BigDecimal) map.get("minPrice")));
        assertEquals(0, bd("4").compareTo((BigDecimal) map.get("maxPrice")));
        assertNotNull(map.get("band"));

        Map<String, Object> tokenQuote = quoteOf(map, "TOKEN-PROVIDER");
        Map<String, Object> hourQuote = quoteOf(map, "GROQ");
        assertEquals("token", tokenQuote.get("billingMode"));
        assertEquals("hour", hourQuote.get("billingMode"));
        assertEquals(Boolean.TRUE, tokenQuote.get("cheapest"));
        assertEquals(Boolean.TRUE, hourQuote.get("cheapest"));
    }

    /**
     * cheapest 按单位分别比较：按小时最低、按秒最低互不影响，也不跨单位比较。
     */
    @Test
    void cheapestIsComparedPerUnit() throws Exception {
        Object group = newGroup("probe-units");
        merge(group, "HOUR-A", null, null, null, null, "pricing:manual", detail("hour", "0.111"));
        merge(group, "HOUR-B", null, null, null, null, "pricing:manual", detail("hour", "0.200"));
        merge(group, "SECOND-C", null, null, null, null, "pricing:manual", detail("second", "0.080"));

        Map<String, Object> map = toMap(group);
        assertNull(map.get("minPrice"));
        assertNull(map.get("maxPrice"));
        assertNull(map.get("band"));

        assertEquals(Boolean.TRUE, quoteOf(map, "HOUR-A").get("cheapest"));
        assertEquals(Boolean.FALSE, quoteOf(map, "HOUR-B").get("cheapest"));
        assertEquals(Boolean.TRUE, quoteOf(map, "SECOND-C").get("cheapest"));
    }

    /**
     * 归一后的单位落到报价输出：hours → hour、seconds → second。
     */
    @Test
    void normalizedUnitIsExposedInPayload() throws Exception {
        Object group = newGroup("probe-normalized");
        merge(group, "P1", null, null, null, null, "pricing:manual", detail("hours", "1.2"));
        merge(group, "P2", null, null, null, null, "pricing:manual", detail("seconds", "0.08"));

        Map<String, Object> map = toMap(group);
        assertEquals("hour", quoteOf(map, "P1").get("billingMode"));
        assertEquals("second", quoteOf(map, "P2").get("billingMode"));
    }

    /**
     * 按秒报价同样不参与 token 比价。
     */
    @Test
    void secondQuoteStaysOutOfTokenComparison() throws Exception {
        Object group = newGroup("probe-second");
        merge(group, "XAI", bd("50"), bd("60"), null, null, "pricing:manual", detail("second", "0.08"));

        Map<String, Object> map = toMap(group);
        assertNull(map.get("minPrice"));
        assertNull(map.get("band"));
        Map<String, Object> quote = firstQuote(map);
        assertEquals("second", quote.get("billingMode"));
        assertEquals(0, bd("0.08").compareTo((BigDecimal) quote.get("perRequestPrice")));
    }

    private static BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static Object newGroup(String model) throws Exception {
        Class<?> groupClass = com.chua.common.support.reflection.ReflectUtils.loadClass(NESTED + "ModelGroup");
        Constructor<?> ctor = groupClass.getDeclaredConstructor(String.class);
        ctor.setAccessible(true);
        return ctor.newInstance(model);
    }

    private static Object detail(String mode, String price) throws Exception {
        Class<?> detailClass = com.chua.common.support.reflection.ReflectUtils.loadClass(NESTED + "PricingDetail");
        Constructor<?> ctor = detailClass.getDeclaredConstructor(String.class, BigDecimal.class, BigDecimal.class,
                String.class, JsonNode.class, JsonNode.class, JsonNode.class, JsonNode.class);
        ctor.setAccessible(true);
        return ctor.newInstance(mode, bd(price), null, null, null, null, null, null);
    }

    @SuppressWarnings("unchecked")
    private static void merge(Object group, String provider, BigDecimal input, BigDecimal output,
                              BigDecimal cacheHit, BigDecimal cacheWrite, String source, Object detail)
            throws Exception {
        Class<?> detailClass = com.chua.common.support.reflection.ReflectUtils.loadClass(NESTED + "PricingDetail");
        Method merge = group.getClass().getDeclaredMethod("merge", String.class, BigDecimal.class,
                BigDecimal.class, BigDecimal.class, BigDecimal.class, String.class, detailClass);
        merge.setAccessible(true);
        merge.invoke(group, provider, input, output, cacheHit, cacheWrite, source, detail);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> toMap(Object group) throws Exception {
        Method method = group.getClass().getDeclaredMethod("toMap");
        method.setAccessible(true);
        return (Map<String, Object>) method.invoke(group);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> firstQuote(Map<String, Object> map) {
        return ((List<Map<String, Object>>) map.get("providers")).get(0);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> quoteOf(Map<String, Object> map, String provider) {
        List<Map<String, Object>> providers = (List<Map<String, Object>>) map.get("providers");
        return providers.stream()
                .filter(item -> provider.equals(item.get("provider")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("quote not found: " + provider));
    }
}
