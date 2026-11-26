// [P3C A20 豁免] A20/A30/A31: 含日志/界面/SQL 字符串字面量等非业务魔法值场景，豁免。
package com.chua.starter.system.listener;

import com.chua.common.support.network.server.filter.security.BotSniffGuard;
import com.chua.starter.common.support.api.sniff.BotSniffEvent;
import com.chua.starter.common.support.logger.SysLoggerInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * 嗅探判定日志监听器
 *
 * <p>spring-common 只做嗅探判定与拦截、不落库；本模块把判定结论翻译成系统日志事件
 * {@link SysLoggerInfo}，由既有系统日志服务异步/同步写入 {@code sys_log}，
 * 运维即可在「操作日志」里查到被挑战或拒绝的请求。</p>
 *
 * <p><b>只记录挑战与拒绝</b>：放行的请求量极大，逐条落库没有价值。</p>
 *
 * <p>采用同步监听（默认）：在发布线程、当前请求仍有效时执行，
 * 因此系统日志服务可继续读取请求上下文补齐操作人与 UA。</p>
 *
 * @since 4.0.0.60
 * @author CH
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BotSniffLogListener {

    /**
     * 日志模块名
     */
    private static final String LOG_MODULE = "安全防护";

    /**
     * 日志观察点
     */
    private static final String LOG_WATCH = "FILTER";

    /**
     * 日志状态：成功
     */
    private static final int LOG_STATUS_SUCCESS = 1;

    /**
     * 日志状态：失败
     */
    private static final int LOG_STATUS_FAILED = 0;

    /**
     * 判定档位缺省值（引擎未给出时使用）
     */
    private static final String VERDICT_UNKNOWN = "UNKNOWN";

    private final ApplicationEventPublisher publisher;

    /**
     * 处理嗅探判定事件。
     *
     * @param event 嗅探判定事件
     */
    @EventListener
    public void onSniff(BotSniffEvent event) {
        if (null == event || !(event.challenged() || event.blocked())) {
            return;
        }
        try {
            publisher.publishEvent(toLoggerInfo(event));
        } catch (Exception e) {
            log.warn("[sniff] 嗅探日志落库失败 path={} error={}", event.getPath(), e.getMessage());
        }
    }

    /**
     * 把嗅探判定翻译成系统日志事件。
     *
     * @param event 嗅探判定事件
     * @return 系统日志事件
     */
    private SysLoggerInfo toLoggerInfo(BotSniffEvent event) {
        boolean blocked = event.blocked();
        String decisionText = blocked ? "拦截" : "挑战";
        SysLoggerInfo info = new SysLoggerInfo(this);
        info.setCreateTime(new Date(event.getTimestamp()));
        info.setLogName("BOT-" + decisionText);
        info.setLogModule(LOG_MODULE);
        info.setLogWatch(LOG_WATCH);
        info.setLogCode(blocked ? "BOT_SNIFF_BLOCK" : "BOT_SNIFF_CHALLENGE");
        info.setLogStatus(blocked ? LOG_STATUS_FAILED : LOG_STATUS_SUCCESS);
        info.setLogCost(0L);
        info.setMethodName(event.getMethod());
        info.setLogMapping(event.getPath());
        info.setClientIp(event.getClientIp());
        info.setUa(event.getUserAgent());
        info.setLogContent(buildContent(event, decisionText));
        return info;
    }

    /**
     * 组装日志内容（含判定档位、得分与原因，便于回溯误伤）。
     *
     * @param event        嗅探判定事件
     * @param decisionText 结论文案
     * @return 日志内容
     */
    private static String buildContent(BotSniffEvent event, String decisionText) {
        String verdict = null == event.getVerdict() ? VERDICT_UNKNOWN : event.getVerdict();
        return "嗅探" + decisionText
                + "｜" + nullSafe(event.getMethod()) + " " + nullSafe(event.getPath())
                + "｜判定=" + verdict
                + "｜得分=" + event.getScore()
                + "｜原因=" + nullSafe(event.getReason());
    }

    /**
     * null 安全的字符串取值。
     *
     * @param value 原始值
     * @return 非 null 字符串
     */
    private static String nullSafe(String value) {
        return null == value ? "-" : value;
    }
}
