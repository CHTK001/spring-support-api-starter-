package com.chua.starter.tenant.server.provision.vo;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/**
 * 租户创建任务快照
 *
 * <p>替代 {@code TenantProvisionTask#toMap()} 原先拼装的 {@code Map}，组件顺序沿用原
 * {@code put} 顺序：taskId / tenantId / tenantName / tenantUsername / status /
 * percentage / currentKey / currentTitle / currentDescription / message /
 * cancellable / finished / createTime / finishTime / steps / details。</p>
 *
 * <p>任务快照同时承担两种用途：① 作为 {@code /status} 与套接字的对外数据；② 作为
 * Redis 中跨节点共享的 JSON 快照。持久化/套接字侧仍需动态信封（额外附加
 * {@code ownerNode}、{@code heartbeatTime}、{@code module}、{@code event}、
 * {@code timestamp}），因此本 record 提供 {@link #toMap()} / {@link #fromMap(Map)}
 * 两个序列化适配方法，Map 仅作为 JSON 边界存在，业务侧一律使用 record。</p>
 *
 * @param taskId             任务标识
 * @param tenantId           租户标识，保存记录后才有值
 * @param tenantName         租户名称
 * @param tenantUsername     租户登录账号
 * @param status             任务状态枚举名：RUNNING / SUCCESS / FAILED / CANCELLED
 * @param percentage         进度百分比，0-99，完成后为 100
 * @param currentKey         当前步骤标识
 * @param currentTitle       当前步骤标题
 * @param currentDescription 当前步骤说明
 * @param message            结束时的汇总信息
 * @param cancellable        当前是否可取消（已结束或已请求取消时为 false）
 * @param finished           任务是否已结束
 * @param createTime         创建时间（毫秒时间戳）
 * @param finishTime         结束时间（毫秒时间戳），未结束时为 null
 * @param steps              步骤快照列表
 * @param details            明细日志（最多 200 条）
 *
 * @since 4.0.0.51
 * @author CH
 */
public record TenantProvisionTaskVO(
        String taskId,
        String tenantId,
        String tenantName,
        String tenantUsername,
        String status,
        int percentage,
        String currentKey,
        String currentTitle,
        String currentDescription,
        String message,
        boolean cancellable,
        boolean finished,
        long createTime,
        Long finishTime,
        List<TenantProvisionStepVO> steps,
        List<String> details
) {

    /**
     * JSON 适配用序列化器；忽略快照中的节点/心跳等额外字段
     */
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * 转为持久化/套接字使用的动态信封。
     *
     * <p>仅供 Redis JSON 落盘与套接字推送使用，业务代码不应再读取该 Map。</p>
     *
     * @return 键值形式的快照
     */
    public Map<String, Object> toMap() {
        return MAPPER.convertValue(this, new TypeReference<Map<String, Object>>() {
        });
    }

    /**
     * 从持久化快照还原 record。
     *
     * <p>快照中可能带有 {@code ownerNode}、{@code heartbeatTime} 等额外键，反序列化时忽略。</p>
     *
     * @param map 键值形式的快照，可为 null
     * @return 任务快照；入参为 null 时返回 null
     */
    public static TenantProvisionTaskVO fromMap(Map<String, Object> map) {
        return map == null ? null : MAPPER.convertValue(map, TenantProvisionTaskVO.class);
    }
}
