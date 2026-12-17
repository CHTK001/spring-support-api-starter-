-- =====================================================================
-- V1.0__init_all_api_common_signin.sql
-- 模块 signin｜两文件制：init=表结构 / initdata=种子数据（2026-12-17 合并）
-- 合并来源（版本升序）：V1.0__init_all_api_common_signin.sql, V1.1__init_all_api_common_signin.sql
-- 幂等要求：CREATE TABLE IF NOT EXISTS / ADD COLUMN IF NOT EXISTS / information_schema 守卫 / INSERT IGNORE
-- =====================================================================
-- ---- 以下内容来自 V1.0__init_all_api_common_signin.sql ----
-- =====================================================================
-- V1.0__init_all_api_common_signin.sql - spring-api-support-common-signin-starter 全量 DDL（合并自 1 个文件）
-- 通道: INIT 同步建表；本文件只用通用 SQL，无动态 DDL。
-- 种子数据见 V1.0__initdata_all_api_common_signin.sql（虚拟线程异步，不阻塞启动）。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 来源: V1.0__init_signin.sql
-- ---------------------------------------------------------------------
SET NAMES utf8;

SET FOREIGN_KEY_CHECKS = 0;


CREATE TABLE IF NOT EXISTS `sign_in_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `sign_date` DATE NOT NULL COMMENT '签到日期',
    `points` INT NOT NULL DEFAULT 0 COMMENT '本次签到获得积分',
    `streak` INT NOT NULL DEFAULT 1 COMMENT '连续签到天数',
    `create_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `sign_in_record_uk_user_sign_date` (`user_id`, `sign_date`),
    INDEX `sign_in_record_idx_user_id` (`user_id`),
    INDEX `sign_in_record_idx_sign_date` (`sign_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='签到记录表';


CREATE TABLE IF NOT EXISTS `sign_in_points_rule` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `type` VARCHAR(64) NOT NULL COMMENT '规则类型：DAILY_SIGN / STREAK_BONUS_3 / STREAK_BONUS_7 / STREAK_BONUS_30',
    `points` INT NOT NULL COMMENT '奖励积分',
    `description` VARCHAR(256) NULL DEFAULT NULL COMMENT '规则描述',
    `status` INT NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
    `create_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `sign_in_points_rule_uk_type` (`type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='签到积分规则表';


CREATE TABLE IF NOT EXISTS `sign_in_points_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `sign_in_record_id` BIGINT NOT NULL COMMENT '关联签到记录ID',
    `rule_id` BIGINT NOT NULL COMMENT '关联积分规则ID',
    `points` INT NOT NULL COMMENT '本次积分',
    `create_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `sign_in_points_record_idx_user_id` (`user_id`),
    INDEX `sign_in_points_record_idx_sign_in_record_id` (`sign_in_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='签到积分流水表';

-- 默认积分规则种子数据已拆分至 V1.0__initdata_all_api_common_signin.sql（异步执行，不阻塞启动）

SET FOREIGN_KEY_CHECKS = 1;

-- ---- 以下内容来自 V1.1__init_all_api_common_signin.sql ----
-- =====================================================================
-- V1.1__init_all_api_common_signin.sql - spring-api-support-common-signin-starter 等级增量 DDL
-- 通道: INIT 同步建表；存量库按文件名 + 版本补跑，本文件全部幂等。
-- =====================================================================

CREATE TABLE IF NOT EXISTS `sign_in_level_rule` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `level_no` INT NOT NULL COMMENT '等级序号，从1开始',
    `xp_threshold` INT NOT NULL COMMENT '进入该等级所需累计经验（XP=累计签到积分）',
    `title` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '等级称号',
    `status` INT NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
    `create_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `sign_in_level_rule_uk_level_no` (`level_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='签到经验等级规则表';


CREATE TABLE IF NOT EXISTS `sign_in_level_config` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `config_key` VARCHAR(64) NOT NULL COMMENT '配置键',
    `config_value` VARCHAR(255) NULL DEFAULT NULL COMMENT '配置值',
    `create_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `sign_in_level_config_uk_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='签到经验等级配置表';


CREATE TABLE IF NOT EXISTS `sign_in_config_audit` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `operator_id` BIGINT NULL DEFAULT NULL COMMENT '操作人用户ID（宿主鉴权解析）',
    `operator_name` VARCHAR(64) NULL DEFAULT NULL COMMENT '操作人用户名/昵称',
    `action` VARCHAR(32) NOT NULL COMMENT '动作：LEVEL_CONFIG / POINTS_RULE',
    `target_id` BIGINT NULL DEFAULT NULL COMMENT '目标规则ID（积分规则时有值，等级配置时为空）',
    `before_json` TEXT NULL COMMENT '变更前快照JSON',
    `after_json` TEXT NULL COMMENT '变更后快照JSON',
    `create_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `sign_in_config_audit_idx_action_time` (`action`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='签到配置审计表（修改人+前后值）';

