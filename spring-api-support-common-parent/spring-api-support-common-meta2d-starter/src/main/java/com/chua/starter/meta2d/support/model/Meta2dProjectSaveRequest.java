package com.chua.starter.meta2d.support.model;

import lombok.Data;

/**
 * 画布保存请求。
 *
 * <p>{@code meta2dProjectData} 是 {@code @meta2d/core} 的 {@code Meta2dData} 原样 JSON；
 * 服务端不解构图元，只读顶层 {@code pens} 数组长度回写图元数，供列表展示与体量预警。</p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Data
public class Meta2dProjectSaveRequest {

    /** 工程 ID；为空表示新建 */
    private String meta2dProjectId;

    /** 工程名称 */
    private String meta2dProjectName;

    /** 业务分类 */
    private String meta2dProjectCategory;

    /** 备注 */
    private String meta2dProjectRemark;

    /** 数据源台账 ID */
    private String meta2dProjectDatasourceId;

    /** 画布宽 */
    private Integer meta2dProjectWidth;

    /** 画布高 */
    private Integer meta2dProjectHeight;

    /** 画布 JSON（Meta2dData） */
    private String meta2dProjectData;
}
