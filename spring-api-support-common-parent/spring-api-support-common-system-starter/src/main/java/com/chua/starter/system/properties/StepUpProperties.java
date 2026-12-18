package com.chua.starter.system.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 高危操作二次验证（step-up）配置。
 *
 * <p>命中 {@code @RequireStepUp} 的端点必须携带短期令牌（默认头 {@code X-Step-Up-Token}），
 * 令牌由 {@code POST /v2/security/step-up} 在用户完成 TOTP/SMS/EMAIL 校验后签发。开关默认关闭，
 * 需要时显式开启（灰度/回退都靠它）；关闭时拦截器整体放行。</p>
 *
 * <p>令牌是无状态 HMAC，不落库。{@link #secret} 留空时进程启动随机生成，
 * <b>多实例部署必须显式配置同一个 secret</b>，否则各节点互不认对方的令牌。</p>
 *
 * @author CH
 * @since 4.0.0.53
 */
@Data
@ConfigurationProperties(prefix = StepUpProperties.PRE)
public class StepUpProperties {

    /**
     * 配置前缀。
     */
    public static final String PRE = "plugin.security.step-up";

    /**
     * 是否启用二次验证（默认关闭；关闭时拦截器直接放行）。
     */
    private boolean enabled = false;

    /**
     * 令牌有效期（秒）。
     */
    private long ttlSeconds = 300L;

    /**
     * 令牌签名密钥；留空时启动随机生成（多实例需显式配置同一值）。
     */
    private String secret = "";

    /**
     * 携带令牌的请求头。
     */
    private String header = "X-Step-Up-Token";

    /**
     * 不参与拦截的路径（签发端点自身不需要令牌）。
     */
    private List<String> excludePaths = new ArrayList<>(List.of("/v2/security/step-up"));
}
