package com.chua.starter.system.support;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.entity.system.SysMenu;
import com.chua.starter.entity.system.SysPolicyConfig;
import com.chua.starter.system.constant.MenuShowType;
import com.chua.starter.system.mapper.SysPolicyConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 菜单动态显示条件求值器
 *
 * <p>按 {@code sys_menu_show_type} 判定一条菜单是否出现在当前用户的菜单树里，
 * 支持的条件类型见 {@link MenuShowType}。</p>
 *
 * <p><b>设计取向：宁可多显示，不要整棵树消失。</b>
 * 条件求值本身出错（SpEL 语法错、配置键缺失、功能键查不到）一律按「放行」并记 warn；
 * 只有条件<b>明确为假</b>时（类确实不在 classpath、开关确实关着、属性确实为 false）才隐藏。
 * 一个手滑的 SpEL 表达式不应该让管理员排查半天才发现菜单整片消失。</p>
 *
 * @since 4.0.0.50
 * @author CH
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MenuVisibilityEvaluator {

    /**
     * 统一策略配置映射器，用于读取 FEATURE 开关行
     */
    private final SysPolicyConfigMapper sysPolicyConfigMapper;

    /**
     * Spring 环境，用于 PROPERTY 条件
     */
    private final Environment environment;

    /**
     * SpEL 解析器
     */
    private final ExpressionParser parser = new SpelExpressionParser();

    /**
     * SpEL 表达式缓存，避免每次菜单查询都重新解析
     */
    private final Map<String, Object> expressionCache = new ConcurrentHashMap<>();

    /**
     * Spring 上下文，用于 ENDPOINT 条件的端点 Bean 探测
     */
    private final ApplicationContext applicationContext;

    /**
     * ENDPOINT 条件探测缓存：端点 Bean 集合在容器刷新后不再变化，按端点标识记一次即可
     */
    private final Map<String, Boolean> endpointVisibilityCache = new ConcurrentHashMap<>();

    /**
     * ENDPOINT 条件的默认端点：health 是 Actuator「已装配」的最低存在标志
     */
    private static final String DEFAULT_ENDPOINT_ID = "health";

    /**
     * 端点标识 → Endpoint Bean 名。多数端点 Bean 名就是「标识 + Endpoint」，
     * 少数历史命名特殊的在这里显式给出；映射不到的按「标识 + Endpoint」兜底。
     */
    private static final Map<String, String> ENDPOINT_BEAN_NAMES = Map.ofEntries(
            Map.entry("health", "healthEndpoint"),
            Map.entry("info", "infoEndpoint"),
            Map.entry("metrics", "metricsEndpoint"),
            Map.entry("env", "envEndpoint"),
            Map.entry("beans", "beansEndpoint"),
            Map.entry("loggers", "loggersEndpoint"),
            Map.entry("mappings", "mappingsEndpoint"),
            Map.entry("configprops", "configPropsEndpoint"),
            Map.entry("conditions", "conditionsReportEndpoint"),
            Map.entry("scheduledtasks", "scheduledTasksEndpoint"),
            Map.entry("threaddump", "threadDumpEndpoint"),
            Map.entry("heapdump", "heapDumpEndpoint"),
            Map.entry("shutdown", "shutdownEndpoint"),
            Map.entry("caches", "cachesEndpoint"),
            Map.entry("startup", "startupEndpoint"),
            Map.entry("httpexchanges", "httpExchangeEndpoint"),
            Map.entry("prometheus", "prometheusScrapeEndpoint"),
            Map.entry("quartz", "quartzEndpoint"),
            Map.entry("sessions", "sessionEndpoint"),
            Map.entry("auditevents", "auditEventsEndpoint"),
            Map.entry("integrationgraph", "integrationGraphEndpoint"),
            Map.entry("flyway", "flywayEndpoint"),
            Map.entry("liquibase", "liquibaseEndpoint"));

    /**
     * 判定单条菜单是否可见。
     *
     * @param menu 菜单
     * @return 是否可见
     */
    public boolean visible(SysMenu menu) {
        if (null == menu) {
            return false;
        }
        MenuShowType type = MenuShowType.of(menu.getSysMenuShowType());
        if (MenuShowType.ALWAYS == type) {
            return true;
        }
        return switch (type) {
            case CLASS -> visibleByClass(menu.getSysMenuShowValue());
            case SPEL -> visibleBySpel(menu.getSysMenuShowValue());
            case SWITCH -> visibleBySwitch(menu);
            case PROPERTY -> visibleByProperty(menu.getSysMenuShowValue());
            case ENDPOINT -> visibleByEndpoint(menu.getSysMenuShowValue());
            default -> true;
        };
    }

    /**
     * CLASS 条件：类是否在 classpath。
     *
     * @param className 类全名
     * @return 是否存在
     */
    private boolean visibleByClass(String className) {
        if (StringUtils.isBlank(className)) {
            return true;
        }
        try {
            return ClassUtils.isPresent(className.trim(), null == getClass() ? null : getClass().getClassLoader());
        } catch (Exception e) {
            log.warn("菜单 CLASS 条件求值失败，按放行处理: class={}", className, e);
            return true;
        }
    }

    /**
     * SPEL 条件：表达式求值为真才显示。
     *
     * <p>上下文暴露 {@code env}（Spring Environment），因此可写
     * {@code #env.getProperty('plugin.job.enable')} 这类表达式。</p>
     *
     * @param expression 表达式
     * @return 是否为真
     */
    private boolean visibleBySpel(String expression) {
        if (StringUtils.isBlank(expression)) {
            return true;
        }
        try {
            Object value = expressionCache.computeIfAbsent(expression.trim(), key -> {
                try {
                    return parser.parseExpression(key);
                } catch (Exception e) {
                    log.warn("菜单 SPEL 条件解析失败，将按放行处理: expression={}", key, e);
                    return Boolean.TRUE;
                }
            });
            if (value instanceof Boolean b) {
                return b;
            }
            if (value instanceof org.springframework.expression.Expression e) {
                StandardEvaluationContext ctx = new StandardEvaluationContext();
                ctx.setVariable("env", environment);
                ctx.setRootObject(environment);
                Object result = e.getValue(ctx);
                return !(result instanceof Boolean b) || b;
            }
            return true;
        } catch (Exception e) {
            log.warn("菜单 SPEL 条件求值失败，按放行处理: expression={}", expression, e);
            return true;
        }
    }

    /**
     * SWITCH 条件：与统一策略配置表里的功能开关行联动。
     *
     * <p>取值优先级：</p>
     * <ol>
     *   <li>若 {@code sys_menu_show_key} 非空，取该功能键对应行的 status</li>
     *   <li>否则取 {@code sys_menu_show_switch}：1 放行 / 0 隐藏（纯手动开关）</li>
     * </ol>
     *
     * @param menu 菜单
     * @return 是否可见
     */
    private boolean visibleBySwitch(SysMenu menu) {
        String featureKey = StringUtils.isBlank(menu.getSysMenuShowKey()) ? null : menu.getSysMenuShowKey().trim();
        if (null == featureKey) {
            return null == menu.getSysMenuShowSwitch() || menu.getSysMenuShowSwitch() == 1;
        }
        try {
            SysPolicyConfig row = sysPolicyConfigMapper.selectOne(
                    Wrappers.<SysPolicyConfig>lambdaQuery()
                            .eq(SysPolicyConfig::getType, SysPolicyConfig.TYPE_FEATURE)
                            .eq(SysPolicyConfig::getBizKey, featureKey)
                            .last("limit 1"));
            if (null == row) {
                // 库里有开关行才算联动；没有就退回菜单自身的开关值
                return null == menu.getSysMenuShowSwitch() || menu.getSysMenuShowSwitch() == 1;
            }
            return null != row.getStatus() && row.getStatus() == SysPolicyConfig.STATUS_ENABLED;
        } catch (Exception e) {
            log.warn("菜单 SWITCH 条件求值失败，按放行处理: feature={}", featureKey, e);
            return true;
        }
    }

    /**
     * PROPERTY 条件：Spring 配置项为真才显示。
     *
     * @param propertyKey 配置键
     * @return 是否为真
     */
    private boolean visibleByProperty(String propertyKey) {
        if (StringUtils.isBlank(propertyKey)) {
            return true;
        }
        try {
            String value = environment.getProperty(propertyKey.trim());
            return !"false".equalsIgnoreCase(value);
        } catch (Exception e) {
            log.warn("菜单 PROPERTY 条件求值失败，按放行处理: key={}", propertyKey, e);
            return true;
        }
    }

    /**
     * ENDPOINT 条件：Actuator 端点在本进程已装配才显示。
     *
     * <p>条件值填端点标识（如 {@code health}、{@code metrics}、{@code env}），
     * 留空默认 {@code health}。判定方式是查容器里有没有该端点的 Endpoint Bean：
     * 宿主没引 actuator 依赖、或端点被关闭（{@code management.endpoint.xx.enabled=false}）
     * 时 Bean 不存在，菜单隐藏；探测本身出错仍按放行处理。</p>
     *
     * <p>结果按端点标识缓存 —— Bean 集合在容器刷新后是静态的，不必每次菜单查询都探测。</p>
     *
     * @param endpointId 端点标识
     * @return 是否可见
     */
    private boolean visibleByEndpoint(String endpointId) {
        String id = StringUtils.isBlank(endpointId) ? DEFAULT_ENDPOINT_ID : endpointId.trim().toLowerCase();
        return endpointVisibilityCache.computeIfAbsent(id, this::probeEndpointBean);
    }

    /**
     * 探测端点 Bean 是否已装配。
     *
     * @param endpointId 端点标识（已转小写）
     * @return Bean 存在返回 true；不存在返回 false；探测异常按放行返回 true
     */
    private boolean probeEndpointBean(String endpointId) {
        try {
            String beanName = ENDPOINT_BEAN_NAMES.getOrDefault(endpointId, endpointId + "Endpoint");
            return applicationContext.containsBean(beanName);
        } catch (Exception e) {
            log.warn("菜单 ENDPOINT 条件探测失败，按放行处理: endpoint={}", endpointId, e);
            return true;
        }
    }
}
