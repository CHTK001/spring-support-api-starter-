package com.chua.starter.system.pojo.schedule;

/**
 * 动态调度任务条目
 *
 * <p>替代 {@code DynamicScheduleRegistry#list()} 原先逐行拼装的
 * {@code Map<String, Object>}，字段名与顺序沿用原 {@code put}：key / label / cron /
 * enabled / nextTime / lastTime / lastStatus，与前端 {@code ManagedScheduleTask}
 * （pages/system/src/api/systemApi.ts）一致。</p>
 *
 * @param key        任务标识
 * @param label      任务显示名
 * @param cron       cron 表达式
 * @param enabled    是否启用
 * @param nextTime   下次执行时间，未排期时为空字符串
 * @param lastTime   上次执行时间，未执行过时为 null
 * @param lastStatus 上次执行结果，未执行过时为 null，失败时为 FAILED: 原因
 *
 * @since 4.0.0
 * @author CH
 */
public record ScheduleTaskVO(
        String key,
        String label,
        String cron,
        boolean enabled,
        String nextTime,
        String lastTime,
        String lastStatus
) {
}
