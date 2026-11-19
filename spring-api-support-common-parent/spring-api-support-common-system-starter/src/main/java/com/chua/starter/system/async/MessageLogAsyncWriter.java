package com.chua.starter.system.async;

import com.chua.starter.entity.system.SysMessageLog;
import com.chua.starter.entity.system.SysMessageRecipient;
import com.chua.starter.system.mapper.SysMessageLogMapper;
import com.chua.starter.system.mapper.SysMessageRecipientMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 消息推送日志异步写入器。
 *
 * <p>消息推送主流程只负责组装 {@link SysMessageLog} / {@link SysMessageRecipient}
 * 实体，落库交给本 bean 在 {@code taskExecutor} 线程池异步执行：
 * 日志写失败只告警，不改变发送结果。</p>
 *
 * <p>独立成 bean 是为了避开 {@code @Async} 自调用不生效的坑：
 * 调用方与写入方必须是两个 bean，注解才会被代理拦截。</p>
 *
 * @author CH
 * @since 4.0.0.59
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MessageLogAsyncWriter {

    /**
     * 消息日志映射器
     */
    private final SysMessageLogMapper sysMessageLogMapper;

    /**
     * 接收人送达记录映射器
     */
    private final SysMessageRecipientMapper sysMessageRecipientMapper;

    /**
     * 异步落一条消息发送日志。
     *
     * @param entity 日志实体（调用方组装好，字段齐备）
     */
    @Async("taskExecutor")
    public void writeLog(SysMessageLog entity) {
        if (entity == null) {
            return;
        }
        try {
            sysMessageLogMapper.insert(entity);
        } catch (Exception e) {
            log.warn("异步保存消息发送日志失败: target={}, error={}",
                    entity.getSysMessageLogTarget(), e.getMessage());
        }
    }

    /**
     * 异步落一条接收人送达记录。
     *
     * @param entity 送达记录实体
     */
    @Async("taskExecutor")
    public void writeRecipient(SysMessageRecipient entity) {
        if (entity == null) {
            return;
        }
        try {
            sysMessageRecipientMapper.insert(entity);
        } catch (Exception e) {
            log.warn("异步保存接收人送达记录失败: address={}, error={}",
                    entity.getRecipientAddress(), e.getMessage());
        }
    }
}
