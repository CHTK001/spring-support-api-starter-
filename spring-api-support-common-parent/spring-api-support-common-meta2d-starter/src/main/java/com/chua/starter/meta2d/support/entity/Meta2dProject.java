package com.chua.starter.meta2d.support.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.chua.starter.mybatis.pojo.SysBase;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Meta2D 组态画布工程。
 *
 * <p>一行即一张画布：图纸内容按 {@code @meta2d/core} 的 {@code Meta2dData} 序列化为 JSON
 * 存进 {@code meta2d_project_data}，不在服务端拆解图元。这样前端升级内核时无需同步改表，
 * 也避免服务端为了统计去理解图元语义。</p>
 *
 * <p>数据源选择落在 {@code meta2d_project_datasource_id}：指向 {@link Meta2dDatasource} 台账行，
 * 由台账行的 {@code type} 决定是本地设备台账还是 ThingsBoard。绑定明细在 {@link Meta2dBinding}。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("meta2d_project")
public class Meta2dProject extends SysBase {

    /** 主键 */
    @TableId(value = "meta2d_project_id", type = IdType.ASSIGN_UUID)
    private String meta2dProjectId;

    /** 工程名称（画布名） */
    @TableField("meta2d_project_name")
    private String meta2dProjectName;

    /** 业务分类，供列表筛选，如 scada / iot / dashboard */
    @TableField("meta2d_project_category")
    private String meta2dProjectCategory;

    /** 工程说明 */
    @TableField("meta2d_project_remark")
    private String meta2dProjectRemark;

    /** 数据源类型：local（本地设备台账）/ thingsboard；冗余一份便于列表筛选 */
    @TableField("meta2d_project_datasource_type")
    private String meta2dProjectDatasourceType;

    /** 数据源台账 ID（local 与 thingsboard 都指向 meta2d_datasource 行） */
    @TableField("meta2d_project_datasource_id")
    private String meta2dProjectDatasourceId;

    /** 画布 JSON（Meta2dData 原样序列化） */
    @TableField("meta2d_project_data")
    private String meta2dProjectData;

    /** 画布宽 */
    @TableField("meta2d_project_width")
    private Integer meta2dProjectWidth;

    /** 画布高 */
    @TableField("meta2d_project_height")
    private Integer meta2dProjectHeight;

    /** 图元数量（保存时由服务端按 pens 长度回写，便于列表展示） */
    @TableField("meta2d_project_pen_count")
    private Integer meta2dProjectPenCount;

    /** 状态：0 草稿 / 1 已发布 / 2 归档 */
    @TableField("meta2d_project_status")
    private Integer meta2dProjectStatus;

    /** 已发布快照（发布时把 {@code meta2d_project_data} 复制一份，编辑不影响线上画面） */
    @TableField("meta2d_project_published_data")
    private String meta2dProjectPublishedData;

    /** 已发布快照版本号，每次发布自增 */
    @TableField("meta2d_project_publish_version")
    private Integer meta2dProjectPublishVersion;
}
