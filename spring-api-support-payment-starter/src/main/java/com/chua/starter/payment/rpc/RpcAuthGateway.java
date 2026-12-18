package com.chua.starter.payment.rpc;

import com.chua.common.support.reflection.ReflectUtils;
import com.chua.starter.common.support.user.UserOption;
import com.chua.starter.common.support.user.UserQuery;
import com.chua.starter.oauth.client.support.user.UserResume;
import com.chua.rpc.support.json.RpcCallContext;
import com.chua.starter.oauth.client.support.execute.AuthClientExecute;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 支付 RPC 的鉴权、限流与调用审计。
 *
 * <h2>令牌口径</h2>
 * <p>调用方必须在请求头带 {@code X-RPC-Token}（或 {@code Authorization: Bearer}），两种令牌都接受：</p>
 * <ol>
 *   <li><b>AppKey JWT</b>（三段式，三方）：由账号服务 {@code POST /api/accounts/app-keys/{id}/jwt}
 *       以 AppKey 换取，这里用 {@link AppKeyJwtService#verify} 验签并校验 IP 白名单，
 *       再把 {@code owner} 换成 {@code userId}（经 {@link UserQuery} 契约，未装配时拒绝）；</li>
 *   <li><b>平台访问令牌</b>（登录态，手机端）：由 OAuth 客户端 {@link AuthClientExecute#getUserResult}
 *       解析出 {@code uid}/{@code userId}。</li>
 * </ol>
 *
 * <h2>限流与审计</h2>
 * <p>按「令牌主体 + userId」做 60 秒滑动窗口限流（{@code plugin.payment.rpc.rate-limit-per-minute}，
 * 默认 120，0 表示不限）；每次调用写一条结构化审计日志并计入内存计数
 * （{@code calls/rejected/limited}），供 {@code /actuator/payment} 读取。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Component
public class RpcAuthGateway {

    /**
     * 令牌请求头
     */
    private static final String HEADER_TOKEN = "X-RPC-Token";

    /**
     * 标准授权头
     */
    private static final String HEADER_AUTHORIZATION = "Authorization";

    /**
     * Bearer 前缀
     */
    private static final String BEARER = "Bearer ";

    /**
     * 限流窗口（毫秒）
     */
    private static final long WINDOW_MILLIS = 60_000L;

    /**
     * 内存审计保留条数
     */
    private static final int AUDIT_RING = 200;

    /**
     * 账号模块的 AppKey JWT 服务（运行时可选：宿主装了账号模块才有）
     */
    private static final String APP_KEY_JWT_SERVICE = "com.chua.starter.account.manage.security.AppKeyJwtService";

    private final ApplicationContext applicationContext;
    private final ObjectProvider<UserQuery> userQuery;

    /**
     * 每分钟允许的调用次数（0 = 不限）
     */
    @Value("${plugin.payment.rpc.rate-limit-per-minute:120}")
    private int rateLimitPerMinute;

    /**
     * 主体 → 窗口内调用时间戳
     */
    private final Map<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    /**
     * 累计调用数
     */
    private final AtomicLong totalCalls = new AtomicLong();

    /**
     * 累计鉴权失败数
     */
    private final AtomicLong rejectedCalls = new AtomicLong();

    /**
     * 累计限流数
     */
    private final AtomicLong limitedCalls = new AtomicLong();

    /**
     * 最近调用（新→旧）
     */
    private final Deque<String> recent = new ArrayDeque<>();

    /**
     * 构造网关。
     *
     * @param appKeyJwtService AppKey JWT 服务（账号模块装配）
     * @param userQuery        用户查询契约（system 等装配）
     */
    public RpcAuthGateway(ApplicationContext applicationContext,
                          ObjectProvider<UserQuery> userQuery) {
        this.applicationContext = applicationContext;
        this.userQuery = userQuery;
    }

    /**
     * 解析当前 RPC 调用的身份，并做限流。
     *
     * @return 调用身份
     * @throws RpcAuthException 缺令牌、令牌无效、身份无法映射或频率超限
     */
    public RpcPrincipal authenticate() {
        RpcCallContext context = RpcCallContext.current();
        String remoteIp = context == null ? null : context.remoteAddress();
        String token = readToken(context);
        if (token == null) {
            rejectedCalls.incrementAndGet();
            audit("authenticate", "-", "NO_TOKEN", 0);
            throw new RpcAuthException("缺少 X-RPC-Token：请用平台访问令牌或 AppKey 换取的 JWT 调用");
        }

        RpcPrincipal principal;
        try {
            principal = token.chars().filter(ch -> ch == '.').count() == 2
                    ? viaAppKeyJwt(token, remoteIp)
                    : viaOauthToken(token);
        } catch (RpcAuthException error) {
            rejectedCalls.incrementAndGet();
            audit("authenticate", "-", "INVALID_TOKEN", 0);
            throw error;
        }
        enforceRateLimit(principal);
        return principal;
    }

    /**
     * 记录一次成功/失败调用。
     *
     * @param method  方法名
     * @param subject 主体
     * @param outcome 结果（OK / 方法内异常）
     * @param millis  耗时
     */
    public void audit(String method, String subject, String outcome, long millis) {
        totalCalls.incrementAndGet();
        String line = subject + " " + method + " " + outcome + " " + millis + "ms";
        synchronized (recent) {
            recent.addFirst(line);
            while (recent.size() > AUDIT_RING) {
                recent.removeLast();
            }
        }
        log.info("[payment-rpc] audit subject={} method={} outcome={} cost={}ms", subject, method, outcome, millis);
    }

    /**
     * 审计指标（供 actuator 端点读取）。
     *
     * @return 计数与最近调用
     */
    public Map<String, Object> metrics() {
        synchronized (recent) {
            return Map.of(
                    "totalCalls", totalCalls.get(),
                    "rejectedCalls", rejectedCalls.get(),
                    "limitedCalls", limitedCalls.get(),
                    "recent", List.copyOf(recent));
        }
    }

    /**
     * 读令牌：{@code X-RPC-Token} 优先，其次 {@code Authorization: Bearer}。
     *
     * @param context 调用上下文
     * @return 令牌；没有时为 null
     */
    private static String readToken(RpcCallContext context) {
        if (context == null) {
            return null;
        }
        String token = context.header(HEADER_TOKEN);
        if (token != null && !token.isBlank()) {
            return token.trim();
        }
        String authorization = context.header(HEADER_AUTHORIZATION);
        if (authorization != null && authorization.regionMatches(true, 0, BEARER, 0, BEARER.length())) {
            String bearer = authorization.substring(BEARER.length()).trim();
            return bearer.isBlank() ? null : bearer;
        }
        return null;
    }

    /**
     * AppKey JWT 令牌：验签 + IP 白名单 + owner 换 userId。
     *
     * @param token    令牌
     * @param remoteIp 调用方地址
     * @return 调用身份
     */
    private RpcPrincipal viaAppKeyJwt(String token, String remoteIp) {
        Class<?> serviceType = ReflectUtils.forName(APP_KEY_JWT_SERVICE);
        Object service = serviceType == null ? null
                : applicationContext.getBeanProvider(serviceType).getIfAvailable();
        if (service == null) {
            throw new RpcAuthException("当前宿主未装配 AppKey 校验能力（账号模块），不接受 AppKey 令牌");
        }
        Object principal;
        try {
            principal = ReflectUtils.invoke(service, "verify", token, remoteIp);
        } catch (RuntimeException error) {
            throw new RpcAuthException("AppKey 令牌无效或已过期：" + error.getMessage());
        }
        if (principal == null) {
            throw new RpcAuthException("AppKey 令牌无效");
        }
        String owner = String.valueOf(ReflectUtils.invoke(principal, "owner"));
        Long userId = resolveUserId(owner);
        return new RpcPrincipal(userId, owner, "appkey-jwt");
    }

    /**
     * 平台访问令牌：经 OAuth 客户端解析用户。
     *
     * @param token 令牌
     * @return 调用身份
     */
    private RpcPrincipal viaOauthToken(String token) {
        UserResume resume;
        try {
            resume = AuthClientExecute.INSTANCE.getUserResult(token);
        } catch (RuntimeException error) {
            throw new RpcAuthException("平台令牌校验失败：" + error.getMessage());
        }
        if (resume == null) {
            throw new RpcAuthException("平台令牌无效或已过期");
        }
        Long userId = parseUserId(resume.getUid(), resume.getUserId());
        if (userId == null) {
            throw new RpcAuthException("平台令牌未携带可用用户标识");
        }
        return new RpcPrincipal(userId, resume.getUsername(), "oauth-token");
    }

    /**
     * AppKey owner（用户名）→ userId。
     *
     * @param owner 主体
     * @return 用户标识
     */
    private Long resolveUserId(String owner) {
        if (owner == null || owner.isBlank()) {
            throw new RpcAuthException("AppKey 未绑定属主，无法确定用户身份");
        }
        Long direct = parseUserId(owner, null);
        if (direct != null) {
            return direct;
        }
        UserQuery query = userQuery.getIfAvailable();
        if (query == null) {
            throw new RpcAuthException("当前宿主未装配用户查询能力，无法把 AppKey 属主映射为用户");
        }
        List<UserOption> options = query.search(owner, 5);
        return options.stream()
                .filter(option -> owner.equalsIgnoreCase(option.username()))
                .map(UserOption::userId)
                .findFirst()
                .orElseThrow(() -> new RpcAuthException("AppKey 属主不是平台用户：" + owner));
    }

    /**
     * 解析用户标识字符串。
     *
     * @param first  候选一
     * @param second 候选二
     * @return 正整数用户标识；无法解析时为 null
     */
    private static Long parseUserId(String first, String second) {
        for (String candidate : new String[]{first, second}) {
            if (candidate == null || candidate.isBlank()) {
                continue;
            }
            try {
                long value = Long.parseLong(candidate.trim());
                return value > 0 ? value : null;
            } catch (NumberFormatException ignored) {
                // 非数字（如用户名）交给后续映射
            }
        }
        return null;
    }

    /**
     * 60 秒滑动窗口限流。
     *
     * @param principal 调用身份
     */
    private void enforceRateLimit(RpcPrincipal principal) {
        if (rateLimitPerMinute <= 0) {
            return;
        }
        String key = principal.tokenKind() + ":" + principal.subject() + ":" + principal.userId();
        long now = System.currentTimeMillis();
        Deque<Long> window = windows.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > WINDOW_MILLIS) {
                window.pollFirst();
            }
            if (window.size() >= rateLimitPerMinute) {
                limitedCalls.incrementAndGet();
                audit("authenticate", principal.subject(), "RATE_LIMITED", 0);
                throw new RpcAuthException("调用频率超限：每分钟最多 " + rateLimitPerMinute + " 次");
            }
            window.addLast(now);
        }
    }
}
