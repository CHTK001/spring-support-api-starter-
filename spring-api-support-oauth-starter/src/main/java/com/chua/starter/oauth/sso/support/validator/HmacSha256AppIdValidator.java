package com.chua.starter.oauth.sso.support.validator;

import com.chua.common.support.lang.datasource.kv.KvEngine;
import com.chua.common.support.spi.annotations.Spi;
import com.chua.common.support.utils.MapUtils;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.account.manage.service.SysAccountAppKeyService;
import com.chua.starter.account.manage.store.SysAccountAppKey;
import com.chua.starter.oauth.client.support.entity.AppRequestSignature;
import com.chua.starter.oauth.sso.support.information.OauthAuthInformation;
import com.chua.starter.oauth.sso.support.properties.AuthServerProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;

/**
 * 显式 sign 模式：完整业务请求 HMAC、五分钟时窗和跨实例 nonce 核销。
 * @author CH
 */
@Spi("hmac-sha256")
public class HmacSha256AppIdValidator implements AppIdValidator {
    /** 时钟偏差与未来请求的接受上限。 */
    private static final long WINDOW_MILLIS = 300_000;

    @Override
    public ValidationResult validate(OauthAuthInformation information, SysAccountAppKey appKey) {
        SysAccountAppKeyService service = information.getApplicationContext()
                .getBean(SysAccountAppKeyService.class);
        String secret = service.revealSecret(appKey);
        if (appKey == null || StringUtils.isBlank(secret)) {
            return ValidationResult.failure("应用密钥不可用");
        }
        try {
            String time = value(information, "x-time");
            String nonce = value(information, "x-random");
            String supplied = value(information, "x-sign");
            long now = System.currentTimeMillis();
            long timestamp = Long.parseLong(time);
            // 先比较边界，避免 Math.abs(now - timestamp) 的 long 溢出。
            if (timestamp < now - WINDOW_MILLIS || timestamp > now + WINDOW_MILLIS) {
                return ValidationResult.failure("请求时间戳过期");
            }
            if (supplied == null || !supplied.matches("[a-fA-F0-9]{64}")) {
                return ValidationResult.failure("签名格式错误");
            }
            String expected = AppRequestSignature.sign(appKey.getAppKey(), secret,
                    value(information, "requestMethod"), value(information, "requestPath"),
                    value(information, "requestQuery"), value(information, "requestBody"), time, nonce);
            if (!MessageDigest.isEqual(HexFormat.of().parseHex(expected), HexFormat.of().parseHex(supplied))) {
                return ValidationResult.failure("签名验证失败");
            }
            var context = information.getApplicationContext();
            String engineName = context.getBean(AuthServerProperties.class).getSignKvEngine();
            KvEngine engine = StringUtils.isBlank(engineName) ? context.getBean(KvEngine.class)
                    : context.getBean(engineName, KvEngine.class);
            if (!engine.supportsTtl() || !engine.supportsCompareAndSet()) {
                return ValidationResult.failure("签名存储必须支持 TTL 和原子比较更新");
            }
            String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(
                    (appKey.getAppKey() + ":" + nonce).getBytes(StandardCharsets.UTF_8)));
            // 未来时间戳也需保留到其可接受时窗结束，禁止过早释放 nonce。
            boolean reserved = engine.compareAndSet("oauth:app-sign:" + digest, null, "used",
                    Duration.ofMillis(timestamp + WINDOW_MILLIS - now + 1));
            return reserved ? ValidationResult.success() : ValidationResult.failure("请求已使用");
        } catch (Exception exception) {
            return ValidationResult.failure("签名参数或防重放存储不可用");
        }
    }

    /** @param information 请求信息 @param name 字段名 @return 认证信封优先的字段值 */
    private String value(OauthAuthInformation information, String name) {
        String value = MapUtils.getString(information.getBodyData(), name);
        return value != null ? value : information.getRequestHeaderValue(name);
    }

    @Override
    public boolean supports(String appId) {
        return true;
    }
}
