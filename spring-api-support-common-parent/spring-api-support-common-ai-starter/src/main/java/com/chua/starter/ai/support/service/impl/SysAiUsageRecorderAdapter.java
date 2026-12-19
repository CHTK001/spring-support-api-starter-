package com.chua.starter.ai.support.service.impl;

import com.chua.starter.ai.capability.usage.UsageRecorder;
import com.chua.starter.ai.support.service.SysAiUsageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * {@link UsageRecorder} 的业务实现：把能力侧的一次用量交给 {@link SysAiUsageService} 落库与计费。
 *
 * <p>能力模块只声明「记一笔」，用量表、价格快照、模型别名与统计都在业务侧；
 * 记录失败只告警，不影响已经生成的回复。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysAiUsageRecorderAdapter implements UsageRecorder {

    private final SysAiUsageService usageService;

    @Override
    public void record(UsageRecord record) {
        if (record == null) {
            return;
        }
        try {
            usageService.record(record.groupName(),
                    record.provider(),
                    record.model(),
                    record.callType(),
                    record.usage(),
                    record.requestId(),
                    record.userId(),
                    record.source());
        } catch (Exception e) {
            log.warn("[UsageRecorder] 记录用量失败 provider={}, model={}: {}",
                    record.provider(), record.model(), e.getMessage());
        }
    }
}
