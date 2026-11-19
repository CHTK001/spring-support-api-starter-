package com.chua.starter.system.async;

import com.chua.starter.entity.project.SysSmsLog;
import com.chua.starter.system.mapper.SysSmsLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 短信验证码日志异步写入器。
 *
 * <p>验证码发送主流程只负责组装 {@link SysSmsLog} 实体，落库交给本 bean 在
 * {@code taskExecutor} 线程池异步执行：日志写失败只告警，不拖慢 / 不影响发送结果。</p>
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
public class SmsLogAsyncWriter {

    /**
     * 短信日志映射器
     */
    private final SysSmsLogMapper sysSmsLogMapper;

    /**
     * 异步落一条短信验证码日志。
     *
     * @param entity 日志实体（调用方组装好，字段齐备）
     */
    @Async("taskExecutor")
    public void write(SysSmsLog entity) {
        if (entity == null) {
            return;
        }
        try {
            sysSmsLogMapper.insert(entity);
        } catch (Exception e) {
            log.warn("异步保存短信发送日志失败: target={}, error={}",
                    entity.getSysSmsLogTarget(), e.getMessage());
        }
    }
}
