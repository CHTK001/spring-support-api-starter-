package com.chua.starter.album.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 照片元数据实体：一条照片记录 = 一个文件引用 + 拍摄时间 + 标签 + AI 标注状态。
 *
 * <p>文件本体不上本表（由宿主 {@code /v2/file/upload} 承载），本表只存
 * {@code fileKey/fileUrl} 引用；{@code tags}（手动）与 {@code aiTags}（AI 标注）
 * 均为 JSON 数组文本。按 {@code owner + shootTime + uploadTime} 索引支持按日期分组。</p>
 *
 * @since 4.0.0.52
 */
@Data
@TableName("sys_album_photo")
public class SysAlbumPhoto {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long albumId;

    /** 归属用户ID(sys_user) */
    private Long owner;

    /** 文件 key（/v2/file/upload 返回） */
    private String fileKey;

    /** 文件 url（/v2/file/view） */
    private String fileUrl;

    /** 拍摄时间（按日期分组依据） */
    private LocalDateTime shootTime;

    private LocalDateTime uploadTime;

    /** 手动标签 JSON 数组 */
    private String tags;

    /** AI 标注标签 JSON 数组 */
    private String aiTags;

    /** 标注状态：NONE/PENDING/DONE/FAILED */
    private String aiStatus;

    /** AI 标注所用模型 */
    private String aiModel;

    private LocalDateTime createTime;
}
