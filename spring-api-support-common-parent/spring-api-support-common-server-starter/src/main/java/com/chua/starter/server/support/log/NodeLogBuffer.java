package com.chua.starter.server.support.log;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 服务节点实时日志的进程内环形缓冲。
 *
 * <p>每个节点一条独立队列（默认最多 {@value #MAX_LINES} 行），带单调递增序号，
 * 前端用 {@code since=<上一帧最大序号>} 做增量拉取，只取新增行，不重复拉全量。</p>
 *
 * <p>有界是硬约束：日志是观测数据，不能因为节点被刷爆而拖垮宿主内存。
 * 落盘与跨实例聚合不在本类职责内（需要持久化的场景由宿主另行接入）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public final class NodeLogBuffer {

    /**
     * 单节点保留的最大行数
     */
    public static final int MAX_LINES = 800;

    private static final Map<Long, State> STATES = new ConcurrentHashMap<>();

    private NodeLogBuffer() {
    }

    /**
     * 追加一行日志。
     *
     * @param nodeId 节点标识
     * @param level  级别，空按 INFO
     * @param text   文本，空忽略
     */
    public static void append(long nodeId, String level, String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        State state = state(nodeId);
        synchronized (state) {
            long seq = state.seq.incrementAndGet();
            state.lines.addLast(new NodeLogLine(seq, System.currentTimeMillis(),
                    level == null || level.isEmpty() ? "INFO" : level, text));
            while (state.lines.size() > MAX_LINES) {
                state.lines.pollFirst();
            }
        }
    }

    /**
     * 增量读取。
     *
     * @param nodeId   节点标识
     * @param sinceSeq 只返回序号大于该值的行（首帧传 0）
     * @param limit    本次最多返回多少行（超出按最新的 limit 行截取）
     * @return 日志行（按序号升序）
     */
    public static List<NodeLogLine> read(long nodeId, long sinceSeq, int limit) {
        State state = STATES.get(nodeId);
        if (state == null) {
            return List.of();
        }
        int cap = limit <= 0 ? MAX_LINES : Math.min(limit, MAX_LINES);
        List<NodeLogLine> result = new ArrayList<>();
        synchronized (state) {
            for (NodeLogLine line : state.lines) {
                if (line.seq() > sinceSeq) {
                    result.add(line);
                }
            }
        }
        if (result.size() > cap) {
            return new ArrayList<>(result.subList(result.size() - cap, result.size()));
        }
        return result;
    }

    /**
     * 当前最大序号（首帧可用它判断是否有新行）。
     *
     * @param nodeId 节点标识
     * @return 最大序号，无记录为 0
     */
    public static long lastSeq(long nodeId) {
        State state = STATES.get(nodeId);
        return state == null ? 0L : state.seq.get();
    }

    /**
     * 清空某节点的日志（序号继续递增，前端游标不回退）。
     *
     * @param nodeId 节点标识
     */
    public static void clear(long nodeId) {
        State state = STATES.get(nodeId);
        if (state == null) {
            return;
        }
        synchronized (state) {
            state.lines.clear();
        }
    }

    /**
     * 节点删除后回收其缓冲。
     *
     * @param nodeId 节点标识
     */
    public static void drop(long nodeId) {
        STATES.remove(nodeId);
    }

    private static State state(long nodeId) {
        return STATES.computeIfAbsent(nodeId, key -> new State());
    }

    /**
     * 单节点状态：环形行队列 + 序号。
     */
    private static final class State {
        private final Deque<NodeLogLine> lines = new ArrayDeque<>(MAX_LINES);
        private final AtomicLong seq = new AtomicLong();
    }
}
