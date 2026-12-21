package com.chua.starter.meta2d.support.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.chua.starter.mybatis.pojo.SysBase;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Meta2D 图元数据绑定。
 *
 * <p>一条记录 = 画布上一个图元（{@code meta2d_binding_pen_id}）绑一个数据点。</p>
 *
 * <p>两种绑定方向共用同一张表，用 {@code meta2d_binding_mode} 区分：</p>
 * <ul>
 *   <li>{@code telemetry} 遥测读：把数据点的最新值写进图元的文本/属性；</li>
 *   <li>{@code rpc} 控制写：点击图元向目标下发命令，参数模板在 {@code meta2d_binding_payload}。</li>
 * </ul>
 *
 * <p>{@code meta2d_binding_key} 存数据点标识：本地台账为设备指标 key
 * （{@code DeviceMetricLatest#deviceMetricKey}），ThingsBoard 为遥测键名（如 {@code temperature}）。
 * {@code meta2d_binding_property} 决定写进哪个图元字段（{@code text} / {@code textColor} /
 * {@code progress} / {@code image} 等），由前端属性面板选择。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("meta2d_binding")
public class Meta2dBinding extends SysBase {

    /** 主键 */
    @TableId(value = "meta2d_binding_id", type = IdType.ASSIGN_UUID)
    private String meta2dBindingId;

    /** 所属工程 */
    @TableField("meta2d_binding_project_id")
    private String meta2dBindingProjectId;

    /** 图元 ID（画布内唯一） */
    @TableField("meta2d_binding_pen_id")
    private String meta2dBindingPenId;

    /** 图元显示名（改名后图元 ID 不变，便于列表辨识） */
    @TableField("meta2d_binding_pen_name")
    private String meta2dBindingPenName;

    /** 绑定模式：telemetry / rpc */
    @TableField("meta2d_binding_mode")
    private String meta2dBindingMode;

    /** 数据点标识：本地指标 key 或 ThingsBoard 遥测键 */
    @TableField("meta2d_binding_key")
    private String meta2dBindingKey;

    /** 写入的图元属性：text / textColor / progress / image 等 */
    @TableField("meta2d_binding_property")
    private String meta2dBindingProperty;

    /** 显示单位（拼在图元文本后） */
    @TableField("meta2d_binding_unit")
    private String meta2dBindingUnit;

    /**
     * 数值映射规则 JSON，形如 {@code {"min":0,"max":100,"inMin":0,"inMax":1024}}。
     *
     * <p>为空表示原值直出；{@code progress} 这类需要归一化的属性靠它换算。</p>
     */
    @TableField("meta2d_binding_mapping")
    private String meta2dBindingMapping;

    /** RPC 方法名（{@code mode=rpc} 时必填，如 {@code setState}） */
    @TableField("meta2d_binding_rpc_method")
    private String meta2dBindingRpcMethod;

    /** RPC 参数模板 JSON，值里可用 {@code ${value}} 占位运行时输入 */
    @TableField("meta2d_binding_payload")
    private String meta2dBindingPayload;

    /** 排序，同图元多绑定时按此顺序写入 */
    @TableField("meta2d_binding_sort")
    private Integer meta2dBindingSort;
}
