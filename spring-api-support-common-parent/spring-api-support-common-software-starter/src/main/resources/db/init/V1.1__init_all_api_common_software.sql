-- =====================================================================
-- V1.1__init_all_api_common_software.sql - spring-api-support-common-software-starter 全量 DDL
-- 通道: INIT 同步建表；本文件只用通用 SQL，无动态 DDL。
-- 全部语句保持 CREATE TABLE IF NOT EXISTS / INSERT IGNORE，重复执行安全。
-- 种子数据见 V1.1__initdata_all_api_common_software.sql。
-- 版本说明: 2026-12-19 从 V1.0 递进为 V1.1 —— V1.0 同名脚本已在存量库记账，
--   补列守卫（sw_provider.provider_type 等）不会重跑；换新 script_name 让执行器在存量库重新执行整份（全幂等）。
-- =====================================================================

SET NAMES utf8;

SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------------------------
-- 软件目录：扫描与下载的根目录
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sw_directory` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `name` VARCHAR(128) NOT NULL COMMENT '目录名称',
    `path` VARCHAR(1024) NOT NULL COMMENT '绝对路径',
    `recursive` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否递归扫描子目录：默认0只扫本层（安装包按名称-版本平铺）',
    `enabled` INT NOT NULL DEFAULT 1 COMMENT '是否启用：0停用 1启用',
    `note` VARCHAR(512) NULL DEFAULT NULL COMMENT '备注',
    `last_scan_at` DATETIME NULL DEFAULT NULL COMMENT '最近一次扫描时间',
    `file_count` INT NOT NULL DEFAULT 0 COMMENT '最近一次扫描识别的安装包数量',
    `created_at` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `sw_directory_uk_path` (`path`(255))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='软件资源目录表';

-- ---------------------------------------------------------------------
-- 软件提供商：下载模板 + 版本来源 + 官网图标
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sw_provider` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `name` VARCHAR(128) NOT NULL COMMENT '软件名（匹配键）',
    `aliases` TEXT NULL COMMENT '别名列表（JSON 字符串数组）',
    `name_patterns` TEXT NULL COMMENT '名称通配符模式（JSON 字符串数组）',
    `file_patterns` TEXT NULL COMMENT '安装包文件名通配符模式（JSON 字符串数组）',
    `official_site` VARCHAR(512) NULL DEFAULT NULL COMMENT '官网地址',
    `release_page` VARCHAR(512) NULL DEFAULT NULL COMMENT '发布页 / 下载页',
    `github_repo` VARCHAR(255) NULL DEFAULT NULL COMMENT 'GitHub 仓库（owner/repo）',
    `download_url` VARCHAR(1024) NULL DEFAULT NULL COMMENT '下载直链模板（支持 {version}）',
    `version_index` VARCHAR(512) NULL DEFAULT NULL COMMENT '官方版本索引页（JSON 或 HTML）',
    `format` VARCHAR(128) NULL DEFAULT NULL COMMENT '期望包格式（逗号分隔）',
    `platform` VARCHAR(32) NULL DEFAULT 'windows' COMMENT '平台标识',
    `architecture` VARCHAR(32) NULL DEFAULT 'any' COMMENT '架构标识',
    `vendor` VARCHAR(32) NULL DEFAULT 'official' COMMENT '厂商属性：official / third-party',
    `region` VARCHAR(32) NULL DEFAULT 'intl' COMMENT '区域：cn / intl',
    `category` VARCHAR(32) NULL DEFAULT 'software' COMMENT '分类：software / library',
    `provider_type` VARCHAR(16) NOT NULL DEFAULT 'software' COMMENT '提供商类型：software 单软件 / suite 软件集（如 360软件宝库、聚合下载站）',
    `logo_url` VARCHAR(1024) NULL DEFAULT NULL COMMENT '官网图标地址（可空，由 SPI 解析）',
    `note` VARCHAR(1024) NULL DEFAULT NULL COMMENT '备注',
    `builtin` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否内置模板',
    `enabled` INT NOT NULL DEFAULT 1 COMMENT '是否启用：0停用 1启用',
    `sort` INT NOT NULL DEFAULT 0 COMMENT '排序值，小的在前',
    `created_at` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `sw_provider_uk_name` (`name`),
    INDEX `sw_provider_idx_enabled` (`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='软件下载提供商表';

-- ---------------------------------------------------------------------
-- 软件主体：一个软件在「平台 + 架构」下的一行清单
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sw_software` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `name` VARCHAR(255) NOT NULL COMMENT '软件名（归并键）',
    `display_name` VARCHAR(255) NULL DEFAULT NULL COMMENT '显示名',
    `provider_id` BIGINT NULL DEFAULT NULL COMMENT '提供商ID（可空）',
    `platform` VARCHAR(32) NOT NULL DEFAULT 'windows' COMMENT '平台标识',
    `architecture` VARCHAR(32) NOT NULL DEFAULT 'any' COMMENT '架构标识',
    `tags` TEXT NULL COMMENT '标签（JSON 字符串数组）',
    `latest_version` VARCHAR(128) NULL DEFAULT NULL COMMENT '目录内最新版本',
    `file_count` INT NOT NULL DEFAULT 0 COMMENT '目录内命中的文件数',
    `note` VARCHAR(1024) NULL DEFAULT NULL COMMENT '备注',
    `status` INT NOT NULL DEFAULT 1 COMMENT '状态：0停用 1启用',
    `created_at` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `sw_software_uk_key` (`name`, `platform`, `architecture`),
    INDEX `sw_software_idx_provider` (`provider_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='软件资源清单表';

-- ---------------------------------------------------------------------
-- 软件版本：某软件在某平台 / 架构下的一个版本
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sw_version` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `software_id` BIGINT NOT NULL COMMENT '软件ID',
    `version` VARCHAR(128) NOT NULL COMMENT '版本号',
    `tag` VARCHAR(255) NULL DEFAULT NULL COMMENT '原始发布标签',
    `download_url` VARCHAR(2048) NULL DEFAULT NULL COMMENT '下载直链',
    `file_name` VARCHAR(512) NULL DEFAULT NULL COMMENT '落盘文件名',
    `size_bytes` BIGINT NOT NULL DEFAULT -1 COMMENT '文件大小（字节），未知为 -1',
    `sha256` VARCHAR(128) NULL DEFAULT NULL COMMENT 'SHA-256',
    `published_at` VARCHAR(64) NULL DEFAULT NULL COMMENT '发布时间',
    `prerelease` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否预发布',
    `downloaded` INT NOT NULL DEFAULT 0 COMMENT '是否已下载到目录：0未下载 1已下载',
    `file_path` VARCHAR(1024) NULL DEFAULT NULL COMMENT '已下载文件路径',
    `source` VARCHAR(64) NULL DEFAULT NULL COMMENT '来源说明',
    `created_at` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `sw_version_uk_software_version` (`software_id`, `version`),
    INDEX `sw_version_idx_downloaded` (`downloaded`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='软件版本表';

-- ---------------------------------------------------------------------
-- 全局配置：键值对
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sw_setting` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `config_key` VARCHAR(128) NOT NULL COMMENT '配置键',
    `config_value` VARCHAR(1024) NULL DEFAULT NULL COMMENT '配置值',
    `value_type` VARCHAR(32) NOT NULL DEFAULT 'string' COMMENT '值类型：string / int / long / boolean',
    `description` VARCHAR(512) NULL DEFAULT NULL COMMENT '说明',
    `created_at` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `sw_setting_uk_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='软件资源全局配置表';

-- ---------------------------------------------------------------------
-- 后台任务：扫描 / 检查更新 / 下载 / 删除
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sw_job` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `type` VARCHAR(32) NOT NULL COMMENT '任务类型：scan / check / download / delete',
    `title` VARCHAR(255) NULL DEFAULT NULL COMMENT '展示标题',
    `state` VARCHAR(32) NOT NULL DEFAULT 'QUEUED' COMMENT '状态：QUEUED / RUNNING / DONE / FAILED / CANCELLED',
    `progress` INT NOT NULL DEFAULT 0 COMMENT '进度百分比（0-100），未知为 -1',
    `unit` VARCHAR(16) NOT NULL DEFAULT 'steps' COMMENT '进度单位：steps 步数 / bytes 字节 / items 条目',
    `total_steps` BIGINT NOT NULL DEFAULT -1 COMMENT '总步数（按 unit 解释，未知为 -1）',
    `done_steps` BIGINT NOT NULL DEFAULT 0 COMMENT '已完成步数（按 unit 解释）',
    `message` VARCHAR(1024) NULL DEFAULT NULL COMMENT '当前进度说明',
    `error` VARCHAR(2048) NULL DEFAULT NULL COMMENT '失败 / 取消原因',
    `params` TEXT NULL COMMENT '提交参数（JSON）',
    `result` TEXT NULL COMMENT '结果（JSON）',
    `async_task_id` VARCHAR(128) NULL DEFAULT NULL COMMENT 'asynctask 任务标识（融合后执行底座的任务号）',
    `async_trace_id` VARCHAR(128) NULL DEFAULT NULL COMMENT 'asynctask 链路标识',
    `retry_of` BIGINT NULL DEFAULT NULL COMMENT '来源任务标识（重试链）',
    `retry_round` INT NULL DEFAULT NULL COMMENT '重试轮次（首任务为1）',
    `created_at` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `started_at` DATETIME NULL DEFAULT NULL COMMENT '开始时间',
    `finished_at` DATETIME NULL DEFAULT NULL COMMENT '结束时间',
    PRIMARY KEY (`id`),
    INDEX `sw_job_idx_state` (`state`),
    INDEX `sw_job_idx_created` (`created_at`),
    INDEX `sw_job_idx_async` (`async_task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='软件资源任务表';

-- 存量库增量：融合与重试字段（information_schema 守卫，可重复执行）
SET @sw_job_async_task_id_exists = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sw_job' AND COLUMN_NAME = 'async_task_id'
);
SET @sw_job_async_task_id_sql = IF(@sw_job_async_task_id_exists = 0,
    'ALTER TABLE `sw_job` ADD COLUMN `async_task_id` VARCHAR(128) NULL DEFAULT NULL COMMENT ''asynctask 任务标识''',
    'SELECT 1');
PREPARE sw_job_async_task_id_stmt FROM @sw_job_async_task_id_sql;
EXECUTE sw_job_async_task_id_stmt;
DEALLOCATE PREPARE sw_job_async_task_id_stmt;

SET @sw_job_async_trace_id_exists = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sw_job' AND COLUMN_NAME = 'async_trace_id'
);
SET @sw_job_async_trace_id_sql = IF(@sw_job_async_trace_id_exists = 0,
    'ALTER TABLE `sw_job` ADD COLUMN `async_trace_id` VARCHAR(128) NULL DEFAULT NULL COMMENT ''asynctask 链路标识''',
    'SELECT 1');
PREPARE sw_job_async_trace_id_stmt FROM @sw_job_async_trace_id_sql;
EXECUTE sw_job_async_trace_id_stmt;
DEALLOCATE PREPARE sw_job_async_trace_id_stmt;

SET @sw_job_retry_of_exists = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sw_job' AND COLUMN_NAME = 'retry_of'
);
SET @sw_job_retry_of_sql = IF(@sw_job_retry_of_exists = 0,
    'ALTER TABLE `sw_job` ADD COLUMN `retry_of` BIGINT NULL DEFAULT NULL COMMENT ''来源任务标识（重试链）''',
    'SELECT 1');
PREPARE sw_job_retry_of_stmt FROM @sw_job_retry_of_sql;
EXECUTE sw_job_retry_of_stmt;
DEALLOCATE PREPARE sw_job_retry_of_stmt;

SET @sw_job_retry_round_exists = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sw_job' AND COLUMN_NAME = 'retry_round'
);
SET @sw_job_retry_round_sql = IF(@sw_job_retry_round_exists = 0,
    'ALTER TABLE `sw_job` ADD COLUMN `retry_round` INT NULL DEFAULT NULL COMMENT ''重试轮次（首任务为1）''',
    'SELECT 1');
PREPARE sw_job_retry_round_stmt FROM @sw_job_retry_round_sql;
EXECUTE sw_job_retry_round_stmt;
DEALLOCATE PREPARE sw_job_retry_round_stmt;

-- 存量库增量：提供商类型（单软件 / 软件集），information_schema 守卫，可重复执行
SET @sw_provider_type_exists = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sw_provider' AND COLUMN_NAME = 'provider_type'
);
SET @sw_provider_type_sql = IF(@sw_provider_type_exists = 0,
    'ALTER TABLE `sw_provider` ADD COLUMN `provider_type` VARCHAR(16) NOT NULL DEFAULT ''software'' COMMENT ''提供商类型：software 单软件 / suite 软件集''',
    'SELECT 1');
PREPARE sw_provider_type_stmt FROM @sw_provider_type_sql;
EXECUTE sw_provider_type_stmt;
DEALLOCATE PREPARE sw_provider_type_stmt;

SET FOREIGN_KEY_CHECKS = 1;
