package com.chua.starter.ai.support.manage.credit;

import com.chua.starter.datasearch.credit.model.ProviderCreditEndpoint;
import com.chua.starter.datasearch.credit.support.ProviderCreditEndpoints;
import com.chua.starter.datasearch.provider.support.ProviderRegistries;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 余额口径分流的判定：官方站点不按中转站探测。
 *
 * <p>纯 JUnit 5，不启动 Spring、不连数据库、不发任何请求。</p>
 *
 * @author CH
 */
class ProviderOfficialSiteTest {

    /**
     * 官方站点：登记表 hosts 与上游主机名一致（或为其子域）
     */
    @Test
    void officialHostIsRecognised() {
        assertTrue(ProviderRegistries.isOfficialSite("mistral", "https://api.mistral.ai/v1"),
                "mistral 的 api.mistral.ai 应在登记表 hosts 里");
        assertTrue(ProviderRegistries.isOfficialSite("groq", "https://api.groq.com/openai/v1"),
                "同一官方主机的子域也算官方站点");
        assertTrue(ProviderRegistries.isOfficialSite("deepseek", "https://api.deepseek.com"),
                "地址不带版本前缀也应命中");
    }

    /**
     * 中转 / 自建网关：主机名不在该厂商的 hosts 里
     */
    @Test
    void relayHostIsNotOfficial() {
        assertFalse(ProviderRegistries.isOfficialSite("mistral", "https://api.agnes.example/v1"),
                "换到别家域名就不是官方站点，应按中转探测");
        assertFalse(ProviderRegistries.isOfficialSite("mistral", "http://127.0.0.1:8080/v1"),
                "本机网关同样不是官方站点");
    }

    /**
     * 只选了厂商、还没填地址时按官方站点处理；主机名命中登记表时，平台标签写错也按官方站点处理
     */
    @Test
    void blankOrUnknownAddress() {
        assertTrue(ProviderRegistries.isOfficialSite("mistral", null),
                "没填上游地址时无从否定同源，按官方站点处理");
        // 平台标签不可信时以主机名为准：api.mistral.ai 就是官方站点，按中转探测只会白发请求
        assertTrue(ProviderRegistries.isOfficialSite("no-such-provider-xyz", "https://api.mistral.ai/v1"),
                "主机名命中登记表即按该厂商官方站点处理");
        assertFalse(ProviderRegistries.isOfficialSite("no-such-provider-xyz", "https://api.agnes.example/v1"),
                "主机名与登记表都不认识时按中转处理");
    }

    /**
     * 官方站点已登记的余额接口：按厂商标识与主机名都能命中，且 host/URL 与官方文档一致
     */
    @Test
    void officialVendorEndpointIsRegisteredWithHostAndUrl() {
        ProviderCreditEndpoint mistral = ProviderCreditEndpoints.find("mistral");
        assertNotNull(mistral, "mistral 应已登记官方余额接口");
        assertTrue(mistral.getHosts().contains("api.mistral.ai"),
                "hosts 应包含官方主机 api.mistral.ai");
        // 端点取 /v1/billing/budget：2026-12-04 真实 key 实测 200 且带 vibe_budget.initial_budget；
        // /v1/billing/subscription 同 key 只回 plan_name 没有 credit_balance，不能作为余额来源。
        assertEquals("https://api.mistral.ai/v1/billing/budget", mistral.getUrl(),
                "余额接口 URL 应与登记表一致（以实测可用端点为准）");
        assertNotNull(ProviderCreditEndpoints.byHost("https://api.mistral.ai/v1"),
                "按官方站点主机名应能反查到登记项");
        assertNotNull(ProviderCreditEndpoints.find("deepseek"),
                "已登记官方余额接口的厂商仍应命中（这条不能因为改口径而丢）");
    }
}
