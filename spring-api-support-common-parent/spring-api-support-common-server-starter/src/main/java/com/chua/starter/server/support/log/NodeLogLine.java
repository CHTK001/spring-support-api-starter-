package com.chua.starter.server.support.log;

/**
 * 节点实时日志行（不可变）。
 *
 * @param seq   节点内单调递增序号，前端用它做增量拉取游标
 * @param ts    毫秒时间戳
 * @param level 级别：{@code INFO} / {@code WARN} / {@code ERROR}
 * @param text  单行文本（方法/路径/状态/耗时等）
 * @author CH
 * @since 4.0.0.51
 */
public record NodeLogLine(long seq, long ts, String level, String text) {
}
