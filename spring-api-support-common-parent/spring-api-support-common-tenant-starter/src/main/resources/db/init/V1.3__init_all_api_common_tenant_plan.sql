-- =====================================================================
-- V1.3__init_all_api_common_tenant_plan.sql - 服务价格规格 + 租户订阅收款
--
-- 背景：一个服务可以按不同时长卖不同价（月付/季付/年付），
--       因此价格不放在 sys_service 上，而是单独一张规格表 sys_service_plan；
--       租户订阅时把所选规格的「名称 + 价格」快照进 sys_tenant_service，
--       之后调整规格价不影响已经卖出去的订阅。
--
-- 收费模式：后台管理员直接录入（线下收款），不接支付渠道；
--           sys_tenant_service_pay_channel 预留 ONLINE，当前只写 OFFLINE。
--
-- @author CH
-- @version 4.0.0
-- @since 2026-11-17
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. sys_service_plan 服务价格规格
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_service_plan` (
    `sys_service_plan_id` int NOT NULL AUTO_INCREMENT,
    `sys_service_id` int NOT NULL COMMENT '所属服务ID',
    `sys_service_plan_name` varchar(100) NULL DEFAULT NULL COMMENT '规格名称 - 如 月付/季付/年付',
    `sys_service_plan_unit` varchar(20) NULL DEFAULT 'MONTH' COMMENT '周期单位 - DAY/MONTH/YEAR',
    `sys_service_plan_quantity` int NULL DEFAULT 1 COMMENT '周期数量 - 与单位组合为有效时长',
    `sys_service_plan_price` decimal(12,2) NULL DEFAULT 0.00 COMMENT '售价',
    `sys_service_plan_origin_price` decimal(12,2) NULL DEFAULT NULL COMMENT '划线价 - 为空表示不展示',
    `sys_service_plan_status` int NULL DEFAULT 0 COMMENT '状态 - 0:启用, 1:停售',
    `sys_service_plan_sort` int NULL DEFAULT 0 COMMENT '排序',
    `sys_service_plan_delete` int NULL DEFAULT 0 COMMENT '删除标记 - 0:未删除, 1:已删除',
    `create_name` varchar(255) NULL DEFAULT NULL,
    `create_by` int NULL DEFAULT NULL,
    `create_time` datetime NULL DEFAULT NULL,
    `update_name` varchar(255) NULL DEFAULT NULL,
    `update_by` int NULL DEFAULT NULL,
    `update_time` datetime NULL DEFAULT NULL,
    PRIMARY KEY (`sys_service_plan_id`),
    KEY `idx_service_plan_service` (`sys_service_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '服务价格规格';

-- ---------------------------------------------------------------------
-- 2. sys_tenant_service 订阅快照与收款字段
--    通道: 幂等添加，MySQL 不支持 ADD COLUMN IF NOT EXISTS，
--          改用 information_schema 行计数 + PREPARE/EXECUTE 动态执行
-- ---------------------------------------------------------------------

-- 2.1 所选规格ID
SET @col_count = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_tenant_service' AND COLUMN_NAME = 'sys_tenant_service_plan_id');
SET @add_plan_id = CASE WHEN @col_count = 0 THEN 'ALTER TABLE `sys_tenant_service` ADD COLUMN `sys_tenant_service_plan_id` INT DEFAULT NULL COMMENT ''订阅规格ID（下单时的 sys_service_plan）''' ELSE 'SELECT 1' END;
PREPARE stmt_sp_plan_id FROM @add_plan_id;
EXECUTE stmt_sp_plan_id;

-- 2.2 规格名称快照
SET @col_count = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_tenant_service' AND COLUMN_NAME = 'sys_tenant_service_plan_name');
SET @add_plan_name = CASE WHEN @col_count = 0 THEN 'ALTER TABLE `sys_tenant_service` ADD COLUMN `sys_tenant_service_plan_name` VARCHAR(100) DEFAULT NULL COMMENT ''规格名称快照（下单时的规格名）''' ELSE 'SELECT 1' END;
PREPARE stmt_sp_plan_name FROM @add_plan_name;
EXECUTE stmt_sp_plan_name;

-- 2.3 规格价格快照
SET @col_count = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_tenant_service' AND COLUMN_NAME = 'sys_tenant_service_price');
SET @add_price = CASE WHEN @col_count = 0 THEN 'ALTER TABLE `sys_tenant_service` ADD COLUMN `sys_tenant_service_price` DECIMAL(12,2) DEFAULT NULL COMMENT ''规格价格快照（改价不影响已售订阅）''' ELSE 'SELECT 1' END;
PREPARE stmt_sp_price FROM @add_price;
EXECUTE stmt_sp_price;

-- 2.4 实收金额
SET @col_count = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_tenant_service' AND COLUMN_NAME = 'sys_tenant_service_pay_amount');
SET @add_pay_amount = CASE WHEN @col_count = 0 THEN 'ALTER TABLE `sys_tenant_service` ADD COLUMN `sys_tenant_service_pay_amount` DECIMAL(12,2) DEFAULT NULL COMMENT ''实收金额（线下收款金额，仅记账）''' ELSE 'SELECT 1' END;
PREPARE stmt_sp_pay_amount FROM @add_pay_amount;
EXECUTE stmt_sp_pay_amount;

-- 2.5 收款方式
SET @col_count = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_tenant_service' AND COLUMN_NAME = 'sys_tenant_service_pay_channel');
SET @add_pay_channel = CASE WHEN @col_count = 0 THEN 'ALTER TABLE `sys_tenant_service` ADD COLUMN `sys_tenant_service_pay_channel` VARCHAR(20) DEFAULT ''OFFLINE'' COMMENT ''收款方式 - OFFLINE/ONLINE/FREE''' ELSE 'SELECT 1' END;
PREPARE stmt_sp_pay_channel FROM @add_pay_channel;
EXECUTE stmt_sp_pay_channel;

-- 2.6 收款时间
SET @col_count = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_tenant_service' AND COLUMN_NAME = 'sys_tenant_service_pay_time');
SET @add_pay_time = CASE WHEN @col_count = 0 THEN 'ALTER TABLE `sys_tenant_service` ADD COLUMN `sys_tenant_service_pay_time` DATETIME DEFAULT NULL COMMENT ''收款时间''' ELSE 'SELECT 1' END;
PREPARE stmt_sp_pay_time FROM @add_pay_time;
EXECUTE stmt_sp_pay_time;

-- 2.7 收款备注
SET @col_count = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_tenant_service' AND COLUMN_NAME = 'sys_tenant_service_pay_remark');
SET @add_pay_remark = CASE WHEN @col_count = 0 THEN 'ALTER TABLE `sys_tenant_service` ADD COLUMN `sys_tenant_service_pay_remark` VARCHAR(255) DEFAULT NULL COMMENT ''收款备注（流水号/发票号等）''' ELSE 'SELECT 1' END;
PREPARE stmt_sp_pay_remark FROM @add_pay_remark;
EXECUTE stmt_sp_pay_remark;

-- ---------------------------------------------------------------------
-- 3. sys_service_menu 服务的菜单/按钮配置
--    服务卖的是「菜单 + 按钮」的组合；sys_service_module_item 走的是
--    「模块 → 单个菜单」老口径，这里直接按菜单粒度记录，能同时选菜单
--    和按钮（sys_menu_type = 3），租户菜单推送时与模块口径取并集。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_service_menu` (
    `sys_service_menu_id` int NOT NULL AUTO_INCREMENT,
    `sys_service_id` int NOT NULL COMMENT '服务ID',
    `sys_menu_id` int NOT NULL COMMENT '菜单ID - 可指向菜单或按钮(sys_menu_type=3)',
    `create_name` varchar(255) NULL DEFAULT NULL,
    `create_by` int NULL DEFAULT NULL,
    `create_time` datetime NULL DEFAULT NULL,
    `update_name` varchar(255) NULL DEFAULT NULL,
    `update_by` int NULL DEFAULT NULL,
    `update_time` datetime NULL DEFAULT NULL,
    PRIMARY KEY (`sys_service_menu_id`),
    KEY `idx_service_menu_service` (`sys_service_id`),
    KEY `idx_service_menu_menu` (`sys_menu_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '服务菜单/按钮配置';

-- ---------------------------------------------------------------------
-- 清理资源
-- ---------------------------------------------------------------------
DEALLOCATE PREPARE stmt_sp_plan_id;
DEALLOCATE PREPARE stmt_sp_plan_name;
DEALLOCATE PREPARE stmt_sp_price;
DEALLOCATE PREPARE stmt_sp_pay_amount;
DEALLOCATE PREPARE stmt_sp_pay_channel;
DEALLOCATE PREPARE stmt_sp_pay_time;
DEALLOCATE PREPARE stmt_sp_pay_remark;
