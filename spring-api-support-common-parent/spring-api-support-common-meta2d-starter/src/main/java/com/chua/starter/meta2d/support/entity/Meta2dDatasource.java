package com.chua.starter.meta2d.support.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.chua.starter.mybatis.pojo.SysBase;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Meta2D 数据源台账。
 *
 * <p>画布选 {@code thingsboard} 时，连接参数（地址、设备 ID、访问令牌）存本表，
 * 由 {@code meta2d_project_datasource_id} 引用；{@code local} 类型的画布不引用本表。</p>
 *
 * <p>访问令牌列 {@code meta2d_datasource_token} 落库但不回传前端：
 * 查询接口一律走 {@link #desensitized()} 返回掩码，
 * 只有数据面内部读库时才取原值，避免页面把第三方令牌带进浏览器缓存。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("meta2d_datasource")
public class Meta2dDatasource extends SysBase {

    /** 主键 */
    @TableId(value = "meta2d_datasource_id", type = IdType.ASSIGN_UUID)
    private String meta2dDatasourceId;

    /** 数据源名称 */
    @TableField("meta2d_datasource_name")
    private String meta2dDatasourceName;

    /** 类型：local（本地设备台账）/ thingsboard */
    @TableField("meta2d_datasource_type")
    private String meta2dDatasourceType;

    /** ThingsBoard 服务地址，如 http://192.168.1.10:8080 */
    @TableField("meta2d_datasource_base_url")
    private String meta2dDatasourceBaseUrl;

    /** 目标设备标识：local 为 device_info.device_info_id，thingsboard 为设备 UUID */
    @TableField("meta2d_datasource_device_id")
    private String meta2dDatasourceDeviceId;

    /**
     * ThingsBoard 用户 JWT。
     *
     * <p>必须用<b>用户令牌</b>：设备 access token 只能向服务端推送/读自身属性，
     * 既不能经 REST 读 {@code values/timeseries}，也无权调用 {@code /api/rpc/**}。
     * 读遥测与下发 RPC 共用这一列（{@code X-Authorization: Bearer <token>}），
     * 默认有效期约 2.5 小时，过期后接口回可读的 401 提示，由使用者重新获取令牌。</p>
     */
    @TableField("meta2d_datasource_token")
    private String meta2dDatasourceToken;

    /** 备注 */
    @TableField("meta2d_datasource_remark")
    private String meta2dDatasourceRemark;

    /** 状态：0 停用 / 1 启用 */
    @TableField("meta2d_datasource_status")
    private Integer meta2dDatasourceStatus;

    /**
     * 返回脱敏副本（令牌替换为掩码，保留是否已配置的标志）。
     *
     * @return 可直接下发给前端的副本
     */
    public Meta2dDatasource desensitized() {
        Meta2dDatasource copy = new Meta2dDatasource();
        copy.setMeta2dDatasourceId(meta2dDatasourceId);
        copy.setMeta2dDatasourceName(meta2dDatasourceName);
        copy.setMeta2dDatasourceType(meta2dDatasourceType);
        copy.setMeta2dDatasourceBaseUrl(meta2dDatasourceBaseUrl);
        copy.setMeta2dDatasourceDeviceId(meta2dDatasourceDeviceId);
        copy.setMeta2dDatasourceRemark(meta2dDatasourceRemark);
        copy.setMeta2dDatasourceStatus(meta2dDatasourceStatus);
        copy.setCreateTime(getCreateTime());
        copy.setUpdateTime(getUpdateTime());
        copy.setCreateName(getCreateName());
        boolean configured = meta2dDatasourceToken != null && !meta2dDatasourceToken.isBlank();
        copy.setMeta2dDatasourceToken(configured ? DESENSITIZED_TOKEN : null);
        return copy;
    }

    /** 令牌掩码；前端据此判断「已配置」而拿不到原值 */
    public static final String DESENSITIZED_TOKEN = "******";
}
