-- =====================================================================
-- V1.0__init_all_api_common_album.sql - spring-api-support-common-album-starter 全量 DDL
-- 通道: INIT 同步建表；本文件只用可移植子集（无 ENGINE/反引号，索引独立建，唯一约束标准）。
-- 种子数据见 V1.0__initdata_all_api_common_album.sql（虚拟线程异步，不阻塞启动）。
-- 两表：sys_album 相册 / sys_album_photo 照片元数据。
-- 文件本体不上本表：file_key/file_url 由宿主既有 /v2/file/upload（filesystem FileStorage）返回。
-- 唯一索引独立建以便 H2/PG/MariaDB 通用；重复列/重复索引错误由语句级 continueOnError 吞掉。
-- =====================================================================
SET NAMES utf8;
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE IF NOT EXISTS sys_album (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    owner BIGINT NOT NULL COMMENT '归属用户ID(sys_user)',
    album_name VARCHAR(64) NOT NULL COMMENT '相册名称',
    cover_key VARCHAR(512) NULL DEFAULT NULL COMMENT '封面文件key(/v2/file/upload返回)',
    cover_url VARCHAR(1024) NULL DEFAULT NULL COMMENT '封面文件url(/v2/file/view)',
    remark VARCHAR(256) NULL DEFAULT NULL COMMENT '相册备注',
    status INT NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
    create_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id)
) COMMENT='相册表';

CREATE INDEX IF NOT EXISTS album_idx_owner ON sys_album (owner);

CREATE TABLE IF NOT EXISTS sys_album_photo (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    album_id BIGINT NOT NULL COMMENT '相册ID',
    owner BIGINT NOT NULL COMMENT '归属用户ID(sys_user)',
    file_key VARCHAR(512) NOT NULL COMMENT '文件key(/v2/file/upload返回)',
    file_url VARCHAR(1024) NULL DEFAULT NULL COMMENT '文件url(/v2/file/view)',
    shoot_time DATETIME NULL DEFAULT NULL COMMENT '拍摄时间（按日期分组依据）',
    upload_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    tags VARCHAR(2048) NULL DEFAULT NULL COMMENT '手动标签 JSON数组',
    ai_tags VARCHAR(2048) NULL DEFAULT NULL COMMENT 'AI标注标签 JSON数组',
    ai_status VARCHAR(16) NOT NULL DEFAULT 'NONE' COMMENT 'AI标注状态：NONE未标注/PENDING标注中/DONE已标注/FAILED失败',
    ai_model VARCHAR(128) NULL DEFAULT NULL COMMENT 'AI标注所用模型',
    create_time DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    CONSTRAINT uk_album_photo_album_key UNIQUE (album_id, file_key)
) COMMENT='照片元数据表';

CREATE INDEX IF NOT EXISTS album_photo_idx_owner_shoot ON sys_album_photo (owner, shoot_time, upload_time);
CREATE INDEX IF NOT EXISTS album_photo_idx_album ON sys_album_photo (album_id);

SET FOREIGN_KEY_CHECKS = 1;
