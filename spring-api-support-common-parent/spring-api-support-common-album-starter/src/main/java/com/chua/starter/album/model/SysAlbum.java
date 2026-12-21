package com.chua.starter.album.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 相册实体：按用户归类的图片集合元数据，不含文件本体。
 *
 * <p>文件本体由宿主既有 {@code /v2/file/upload}（filesystem FileStorage）承载，
 * 本表只存 {@code coverKey/coverUrl} 引用与名称/备注/状态。</p>
 *
 * @since 4.0.0.52
 */
@Data
@TableName("sys_album")
public class SysAlbum {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 归属用户ID(sys_user) */
    private Long owner;

    /** 相册名称 */
    private String albumName;

    /** 封面文件 key（/v2/file/upload 返回） */
    private String coverKey;

    /** 封面文件 url（/v2/file/view） */
    private String coverUrl;

    /** 相册备注 */
    private String remark;

    /** 状态：1启用 0禁用 */
    private Integer status;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
