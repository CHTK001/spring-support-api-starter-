-- =====================================================
-- V1.2.2 饰品第三轮增量：锚点列 + 搭配方案云保存表
--
-- 背景：
--   1) sys_ornament 增加 sys_ornament_anchor 列：头像挂件锚点
--      （top-right/top-left/bottom-right/bottom-left，空 = 前端默认右上）；
--   2) 新增 sys_user_avatar_outfit 表：「我的搭配」云保存
--      （一套方案 = 头像框 + 饰品编码集合，随登录态跨设备漫游）。
-- 幂等：MySQL 不支持 ALTER TABLE ADD COLUMN IF NOT EXISTS，
--       改用 information_schema 行计数 + PREPARE/EXECUTE 动态添加
--       （与 tenant-starter 同口径）；建表用 CREATE TABLE IF NOT EXISTS。
-- 口径：上架时间直接读 sys_ornament.create_time，本脚本不新增时间列。
-- =====================================================

-- ---------------------------------------------------------------------
-- 1. sys_ornament.sys_ornament_anchor 头像挂件锚点
-- ---------------------------------------------------------------------
SET @col_count = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_ornament' AND COLUMN_NAME = 'sys_ornament_anchor');
SET @add_anchor = CASE WHEN @col_count = 0 THEN 'ALTER TABLE `sys_ornament` ADD COLUMN `sys_ornament_anchor` VARCHAR(16) DEFAULT NULL COMMENT ''头像挂件锚点: top-right/top-left/bottom-right/bottom-left（空 = 前端默认右上）''' ELSE 'SELECT 1' END;
PREPARE stmt_anchor FROM @add_anchor;
EXECUTE stmt_anchor;
DEALLOCATE PREPARE stmt_anchor;

-- ---------------------------------------------------------------------
-- 2. sys_user_avatar_outfit 用户头像搭配方案表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user_avatar_outfit` (
    `sys_user_avatar_outfit_id` INT NOT NULL AUTO_INCREMENT COMMENT '搭配方案ID',
    `sys_user_id` int NOT NULL COMMENT '用户ID',
    `outfit_name` varchar(64) NOT NULL COMMENT '方案名称',
    `frame_id` int DEFAULT 0 COMMENT '头像框字典ID；0=不佩戴',
    `ornament_codes` varchar(512) DEFAULT NULL COMMENT '饰品编码集合（逗号分隔，按佩戴顺序）',
    `create_name` varchar(255) DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int DEFAULT NULL COMMENT '创建人',
    `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (`sys_user_avatar_outfit_id`),
    KEY `idx_sys_user_avatar_outfit_user` (`sys_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户头像搭配方案表';
