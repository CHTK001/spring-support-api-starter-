package com.chua.starter.payment.rpc;

import com.chua.common.support.reflection.ReflectUtils;
import com.chua.starter.common.support.user.UserOption;
import com.chua.starter.common.support.user.UserQuery;
import com.chua.starter.oauth.client.support.user.UserResume;
import com.chua.payment.support.entity.PaymentRpcAuditLog;
import com.chua.payment.support.mapper.PaymentRpcAuditLogMapper;
import com.chua.common.support.network.rpc.RpcCallContext;
import com.chua.starter.oauth.client.support.execute.AuthClientExecute;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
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

    /**
     * 账号模块的 AppKey 台账服务（AK/SK 验签用，运行时可选）
     */
    private static final String APP_KEY_SERVICE = "com.chua.starter.account.manage.service.SysAccountAppKeyService";

    /**
     * AK/SK 调用头
     */
    private static final String HEADER_APP_KEY = "X-RPC-AppKey";

    /**
     * AK/SK 时间戳头（毫秒）
     */
    private static final String HEADER_TIMESTAMP = "X-RPC-Timestamp";

    /**
     * AK/SK 签名头（HMAC-SHA256 十六进制小写）
     */
    private static final String HEADER_SIGN = "X-RPC-Sign";

    /**
     * 时钟偏移上限（毫秒）
     */
    private static final long MAX_SKEW_MILLIS = 300_000L;

    private final ApplicationContext applicationContext;
    private final ObjectProvider<UserQuery> userQuery;
    private final ObjectProvider<PaymentRpcAuditLogMapper> auditLogMapper;

    /**
     * 累计审计写库失败/丢弃数
     */
    private final AtomicLong droppedAuditWrites = new AtomicLong();

    /**
     * 审计落库单线程守护池（有界队列 2048，满了直接丢弃并计数）
     */
    private final ThreadPoolExecutor auditWriter = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(2048), runnable -> {
                Thread thread = new Thread(runnable, "payment-rpc-audit");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.DiscardPolicy());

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
     * @param applicationContext 宿主上下文（按类名取可选的账号模块服务）
     * @param userQuery          用户查询契约（system 等装配）
     * @param auditLogMapper     审计记录映射（支付模块装配；缺失时只记日志）
     */
    public RpcAuthGateway(ApplicationContext applicationContext,
                          ObjectProvider<UserQuery> userQuery,
                          ObjectProvider<PaymentRpcAuditLogMapper> auditLogMapper) {
        this.applicationContext = applicationContext;
        this.userQuery = userQuery;
        this.auditLogMapper = auditLogMapper;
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

        // AK/SK：三方首选（密钥不上线，只传签名）
        String appKey = context == null ? null : context.header(HEADER_APP_KEY);
        if (appKey != null && !appKey.isBlank()) {
            try {
                RpcPrincipal akPrincipal = viaAppKeySignature(context, remoteIp);
                enforceRateLimit(akPrincipal);
                return akPrincipal;
            } catch (RpcAuthException error) {
                rejectedCalls.incrementAndGet();
                audit("authenticate", appKey, "INVALID_AKSK", 0);
                throw error;
            }
        }

        String token = readToken(context);
        if (token == null) {
            rejectedCalls.incrementAndGet();
            audit("authenticate", "-", "NO_TOKEN", 0);
            throw new RpcAuthException("缺少 X-RPC-Token（平台访问令牌 / AppKey JWT）或 X-RPC-AppKey + X-RPC-Timestamp + X-RPC-Sign");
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
     * @param outcome 结果（OK / 方法内异常 / 鉴权失败码）
     * @param millis  耗时
     */
    public void audit(String method, String subject, String outcome, long millis) {
        record(subject, null, null, method, outcome, millis);
    }

    /**
     * 记录一次带调用身份的调用（补 userId 与令牌类型）。
     *
     * @param principal 调用身份（可空）
     * @param method    方法名
     * @param outcome   结果
     * @param millis    耗时
     */
    public void audit(RpcPrincipal principal, String method, String outcome, long millis) {
        record(principal == null ? "-" : principal.subject(),
                principal == null ? null : principal.userId(),
                principal == null ? null : principal.tokenKind(),
                method, outcome, millis);
    }

    /**
     * 记录审计：内存环形缓冲 + 结构化日志 + 异步落库。
     *
     * @param subject   主体
     * @param userId    用户标识
     * @param tokenKind 令牌类型
     * @param method    方法名
     * @param outcome   结果
     * @param millis    耗时
     */
    private void record(String subject, Long userId, String tokenKind, String method, String outcome, long millis) {
        totalCalls.incrementAndGet();
        String line = subject + " " + method + " " + outcome + " " + millis + "ms";
        synchronized (recent) {
            recent.addFirst(line);
            while (recent.size() > AUDIT_RING) {
                recent.removeLast();
            }
        }
        log.info("[payment-rpc] audit subject={} method={} outcome={} cost={}ms", subject, method, outcome, millis);
        persist(subject, userId, tokenKind, method, outcome, millis);
    }

    /**
     * 异步落库（单线程守护池 + 有界队列；队列满丢弃并计数，绝不阻塞 RPC 线程）。
     *
     * @param subject   主体
     * @param userId    用户标识
     * @param tokenKind 令牌类型
     * @param method    方法名
     * @param outcome   结果
     * @param millis    耗时
     */
    private void persist(String subject, Long userId, String tokenKind, String method, String outcome, long millis) {
        RpcCallContext context = RpcCallContext.current();
        String remoteAddress = context == null ? null : context.remoteAddress();
        try {
            auditWriter.execute(() -> {
                try {
                    PaymentRpcAuditLogMapper mapper = auditLogMapper.getIfAvailable();
                    if (mapper == null) {
                        return;
                    }
                    PaymentRpcAuditLog entity = new PaymentRpcAuditLog();
                    entity.setSubject(subject);
                    entity.setUserId(userId);
                    entity.setTokenKind(tokenKind);
                    entity.setMethod(method);
                    entity.setOutcome(outcome);
                    entity.setCostMs((int) Math.min(Integer.MAX_VALUE, Math.max(0L, millis)));
                    entity.setRemoteAddress(remoteAddress);
                    entity.setCreatedAt(LocalDateTime.now());
                    mapper.insert(entity);
                } catch (RuntimeException error) {
                    droppedAuditWrites.incrementAndGet();
                    log.warn("[payment-rpc] 审计落库失败: {}", error.getMessage());
                }
            });
        } catch (RejectedExecutionException ignored) {
            droppedAuditWrites.incrementAndGet();
        }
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
                    "droppedAuditWrites", droppedAuditWrites.get(),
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
     * AK/SK 签名令牌：`X-RPC-AppKey` + `X-RPC-Timestamp` + `X-RPC-Sign`。
     *
     * <p>签名 = HMAC-SHA256(secret, appKey + "\n" + timestamp + "\n" + serviceName)，十六进制小写；
     * 密钥只在服务端取（账号模块的 AppKey 台账），不上线传输。</p>
     *
     * @param context  调用上下文
     * @param remoteIp 调用方地址
     * @return 调用身份
     */
    private RpcPrincipal viaAppKeySignature(RpcCallContext context, String remoteIp) {
        String appKey = context.header(HEADER_APP_KEY);
        String timestamp = context.header(HEADER_TIMESTAMP);
        String sign = context.header(HEADER_SIGN);
        if (timestamp == null || sign == null) {
            throw new RpcAuthException("AK/SK 调用缺少 X-RPC-Timestamp 或 X-RPC-Sign");
        }
        long sentAt;
        try {
            sentAt = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException error) {
            throw new RpcAuthException("X-RPC-Timestamp 必须是毫秒时间戳");
        }
        if (Math.abs(System.currentTimeMillis() - sentAt) > MAX_SKEW_MILLIS) {
            throw new RpcAuthException("请求时间戳超出 ±5 分钟，请校准时钟后重试");
        }

        Class<?> serviceType = ReflectUtils.forName(APP_KEY_SERVICE);
        Object appKeyService = serviceType == null ? null
                : applicationContext.getBeanProvider(serviceType).getIfAvailable();
        if (appKeyService == null) {
            throw new RpcAuthException("当前宿主未装配 AppKey 台账（账号模块），不接受 AK/SK 调用");
        }
        Object key = call(appKeyService, "getByAppKey", appKey);
        if (key == null) {
            throw new RpcAuthException("AppKey 不存在");
        }
        Object usable = call(appKeyService, "isUsable", key, remoteIp);
        if (!Boolean.TRUE.equals(usable)) {
            throw new RpcAuthException("AppKey 已停用、已过期或来源 IP 不在白名单");
        }
        Object secretValue = call(appKeyService, "revealSecret", key);
        String secret = secretValue == null ? null : String.valueOf(secretValue);
        if (secret == null || secret.isBlank()) {
            throw new RpcAuthException("AppKey 缺少可用密钥");
        }
        String expected = hmacHex(secret, appKey + "\n" + timestamp.trim() + "\n" + context.serviceName());
        if (!constantTimeEquals(expected, sign.trim().toLowerCase())) {
            throw new RpcAuthException("X-RPC-Sign 校验失败");
        }
        enforceCallLimit(appKeyService, appKey, secret, remoteIp);
        Object ownerValue = call(key, "getOwner");
        String owner = ownerValue == null ? null : String.valueOf(ownerValue);
        Long userId = resolveUserId(owner);
        return new RpcPrincipal(userId, owner, "appkey-aksk");
    }

    /**
     * 计入 AppKey 的调用额度（{@code callLimit} / {@code callCount}）。
     *
     * <p>AK/SK 路径早先只做验签，没有走账号模块的计数入口，导致「额度用尽」的 Key
     * 仍能无限调用（2026-12-19 实测复现）。这里复用账号模块的
     * {@code SysAccountAppKeyService#authenticate(appKey, secret, remoteIp)}：
     * 它按库内真实 {@code callCount} 判定上限并原子累加，与平台其它 AppKey 调用同口径。</p>
     *
     * <p>用 JDK 反射而不是直接依赖接口：账号模块是运行时可选依赖。</p>
     *
     * @param appKeyService 账号模块 AppKey 台账服务
     * @param appKey        AppKey
     * @param secret        已校验通过的明文密钥（仅本地参与比对，不上线）
     * @param remoteIp      调用方地址
     */
    private void enforceCallLimit(Object appKeyService, String appKey, String secret, String remoteIp) {
        Object allowed = call(appKeyService, "authenticate", appKey, secret, remoteIp);
        if (!Boolean.TRUE.equals(allowed)) {
            throw new RpcAuthException("AppKey 调用次数已达上限（callLimit），请在管理端重置或轮换密钥");
        }
    }

    /**
     * 按方法名反射调用（可选依赖，缺失时按业务拒绝而不是启动失败）。
     *
     * <p>这里用 JDK 反射而不是 {@code ReflectUtils}：部署版的 utils-common 可能早于
     * {@code ReflectUtils.invoke(Object, String, Object...)} 这批重载，按它调用会
     * {@code NoSuchMethodError}（2026-12-19 实测）。</p>
     *
     * @param target 目标对象
     * @param name   方法名
     * @param args   参数
     * @return 返回值
     */
    private static Object call(Object target, String name, Object... args) {
        if (target == null) {
            return null;
        }
        Object[] actual = args == null ? new Object[0] : args;
        for (java.lang.reflect.Method method : target.getClass().getMethods()) {
            if (!method.getName().equals(name) || method.getParameterCount() != actual.length) {
                continue;
            }
            Class<?>[] types = method.getParameterTypes();
            boolean assignable = true;
            for (int i = 0; i < types.length; i++) {
                if (actual[i] != null && !types[i].isInstance(actual[i])) {
                    assignable = false;
                    break;
                }
            }
            if (!assignable) {
                continue;
            }
            try {
                return method.invoke(target, actual);
            } catch (java.lang.reflect.InvocationTargetException error) {
                Throwable cause = error.getCause();
                throw new RpcAuthException(cause == null ? error.getMessage() : cause.getMessage());
            } catch (ReflectiveOperationException error) {
                throw new RpcAuthException("调用 " + name + " 失败：" + error.getMessage());
            }
        }
        throw new RpcAuthException("当前宿主能力缺少方法 " + name + "（模块版本不匹配）");
    }

    /**
     * HMAC-SHA256 十六进制摘要。
     *
     * @param secret 密钥
     * @param data   待签名文本
     * @return 小写十六进制
     */
    private static String hmacHex(String secret, String data) {
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                    "HmacSHA256"));
            byte[] digest = mac.doFinal(data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte value : digest) {
                hex.append(String.format("%02x", value));
            }
            return hex.toString();
        } catch (java.security.GeneralSecurityException error) {
            throw new RpcAuthException("签名计算失败：" + error.getMessage());
        }
    }

    /**
     * 常量时间比较，避免按字节泄漏签名。
     *
     * @param expected 期望值
     * @param actual   实际值
     * @return 是否一致
     */
    private static boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        byte[] left = expected.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] right = actual.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return java.security.MessageDigest.isEqual(left, right);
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
            principal = call(service, "verify", token, remoteIp);
        } catch (RuntimeException error) {
            throw new RpcAuthException("AppKey 令牌无效或已过期：" + error.getMessage());
        }
        if (principal == null) {
            throw new RpcAuthException("AppKey 令牌无效");
        }
        String owner = String.valueOf(call(principal, "owner"));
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
