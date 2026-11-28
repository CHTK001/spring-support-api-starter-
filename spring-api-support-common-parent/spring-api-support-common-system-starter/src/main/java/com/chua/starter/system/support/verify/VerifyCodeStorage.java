package com.chua.starter.system.support.verify;

import com.chua.common.support.lang.datasource.kv.KvEngine;
import com.chua.starter.system.properties.VerifyCodeProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/**
 * 验证码、二次认证挑战和可信签发凭证共用的存储能力检查。
 * @author CH
 */
@Component
@RequiredArgsConstructor
public class VerifyCodeStorage {
    /** 按 Bean 名选择共享存储。 */
    private final ApplicationContext applicationContext;
    /** 验证码存储配置。 */
    private final VerifyCodeProperties properties;

    /** @return 支持 TTL 与原子比较更新的配置引擎 */
    public KvEngine engine() {
        KvEngine engine = properties.kvEngine().isEmpty()
                ? applicationContext.getBean(KvEngine.class)
                : applicationContext.getBean(properties.kvEngine(), KvEngine.class);
        if (!engine.supportsTtl() || !engine.supportsCompareAndSet()) {
            throw new IllegalStateException("验证码 KV 引擎必须支持 TTL 和原子比较更新: " + properties.kvEngine());
        }
        return engine;
    }
}
