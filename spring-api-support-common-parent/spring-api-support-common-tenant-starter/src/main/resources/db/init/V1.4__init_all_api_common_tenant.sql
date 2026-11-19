-- =====================================================================
-- V1.4__init_all_api_common_tenant.sql - spring-api-support-common-tenant-starter 全量表结构
-- 通道: INIT 同步建表（表结构先于种子数据就位）
-- 版本递进原因: FlywayLike 按「脚本名 + 版本」记账，命中成功记录即跳过，
--   故本次把 V1.2 / V1.3 的动态补列段全部收敛为内联列定义后必须递进版本号，
--   否则存量库不会重跑、新增列与新表不会创建。
-- 迁移口径: 动态 DDL 合并成 CREATE——所有列直接内联进 CREATE TABLE，
--   不做数据字典判存、不做动态 SQL 执行；
--   本文件只用通用 SQL（CREATE TABLE IF NOT EXISTS + 内联列定义）。
-- 合并来源: V1.2__init_all_api_common_tenant.sql（sys_tenant / sys_service /
--           sys_service_module / sys_service_module_item / sys_tenant_service，
--           含 V1.1 的 6 个数据库连接列与 V1.2 的 sys_tenant_datasource_id）
--           V1.3__init_all_api_common_tenant_plan.sql（sys_service_plan /
--           sys_service_menu，及 sys_tenant_service 的订阅快照与收款列）
-- 幂等: 建表 IF NOT EXISTS，可反复执行。
-- @author CH
-- @since 4.0.0
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 租户管理表结构（与当前实体对齐）
--
-- 表清单:
--   sys_tenant              租户信息表
--   sys_service             服务产品表
--   sys_service_module      服务模块表（模块关联菜单 sys_menu_id）
--   sys_service_module_item 服务模块菜单关联表（sys_menu_id 供租户菜单推送）
--   sys_tenant_service      租户-服务订阅表
-- ---------------------------------------------------------------------


CREATE TABLE IF NOT EXISTS `sys_tenant` (
    `sys_tenant_id` varchar(64) NOT NULL COMMENT '租户ID - 雪花ID即租户唯一编码',
    `sys_tenant_name` varchar(255) NULL DEFAULT NULL COMMENT '租户名称',
    `sys_tenant_username` varchar(255) NULL DEFAULT NULL COMMENT '租户登录账号',
    `sys_tenant_password` varchar(255) NULL DEFAULT NULL COMMENT '租户密码',
    `sys_tenant_sign` varchar(255) NULL DEFAULT NULL COMMENT '签名',
    `sys_tenant_corporation` varchar(255) NULL DEFAULT NULL COMMENT '公司名称',
    `sys_tenant_delete` int NULL DEFAULT 0 COMMENT '删除标记 - 0:未删除, 1:已删除',
    `sys_tenant_status` int NULL DEFAULT 0 COMMENT '状态 - 0:正常, 1:禁用',
    `sys_tenant_contact` varchar(255) NULL DEFAULT NULL COMMENT '联系人',
    `sys_tenant_phone` varchar(50) NULL DEFAULT NULL COMMENT '联系电话',
    `sys_tenant_address` varchar(500) NULL DEFAULT NULL COMMENT '联系地址',
    `sys_tenant_email` varchar(255) NULL DEFAULT NULL COMMENT '联系邮箱',
    `sys_tenant_code` varchar(100) NULL DEFAULT NULL COMMENT '租户编码(兼容)',
    `sys_tenant_gid` varchar(64) NULL DEFAULT NULL COMMENT '全局ID',
    `sys_tenant_home_url` varchar(500) NULL DEFAULT NULL COMMENT '租户首页地址',
    `sys_tenant_remark` varchar(1000) NULL DEFAULT NULL COMMENT '备注',
    `sys_tenant_host` varchar(255) NULL DEFAULT NULL COMMENT '主库地址（租户专属数据库实例地址）',
    `sys_tenant_port` int NULL DEFAULT NULL COMMENT '主库端口（租户专属数据库实例端口）',
    `sys_tenant_username_sql` varchar(255) NULL DEFAULT NULL COMMENT '主库账号（租户专属数据库登录账号）',
    `sys_tenant_password_sql` varchar(255) NULL DEFAULT NULL COMMENT '主库口令（租户专属数据库登录口令，密文落库）',
    `sys_tenant_dbname` varchar(255) NULL DEFAULT NULL COMMENT '数据库名（租户专属数据库名）',
    `sys_tenant_ip` varchar(255) NULL DEFAULT NULL COMMENT '主库IP（租户专属数据库实例 IP）',
    `sys_tenant_datasource_id` bigint NULL DEFAULT NULL COMMENT '引用的数据源实例 id，-1=平台自身实例，NULL=用自填字段',
    `create_name` varchar(255) NULL DEFAULT NULL,
    `create_by` int NULL DEFAULT NULL,
    `create_time` datetime NULL DEFAULT NULL,
    `update_name` varchar(255) NULL DEFAULT NULL,
    `update_by` int NULL DEFAULT NULL,
    `update_time` datetime NULL DEFAULT NULL,
    PRIMARY KEY (`sys_tenant_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 ;


CREATE TABLE IF NOT EXISTS `sys_service` (
    `sys_service_id` int NOT NULL AUTO_INCREMENT,
    `sys_service_name` varchar(255) NULL DEFAULT NULL COMMENT '服务名称',
    `sys_service_code` varchar(100) NULL DEFAULT NULL COMMENT '服务编码',
    `sys_service_desc` varchar(500) NULL DEFAULT NULL COMMENT '服务描述',
    `sys_service_sort` int NULL DEFAULT 0 COMMENT '排序',
    `sys_service_delete` int NULL DEFAULT 0 COMMENT '删除标记 - 0:未删除, 1:已删除',
    `sys_service_status` int NULL DEFAULT 0 COMMENT '状态 - 0:正常, 1:禁用',
    `create_name` varchar(255) NULL DEFAULT NULL,
    `create_by` int NULL DEFAULT NULL,
    `create_time` datetime NULL DEFAULT NULL,
    `update_name` varchar(255) NULL DEFAULT NULL,
    `update_by` int NULL DEFAULT NULL,
    `update_time` datetime NULL DEFAULT NULL,
    PRIMARY KEY (`sys_service_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 ;


CREATE TABLE IF NOT EXISTS `sys_service_module` (
    `sys_service_module_id` int NOT NULL AUTO_INCREMENT,
    `sys_service_module_name` varchar(255) NULL DEFAULT NULL COMMENT '模块名称',
    `sys_service_module_code` varchar(100) NULL DEFAULT NULL COMMENT '模块编码',
    `sys_service_module_desc` varchar(500) NULL DEFAULT NULL COMMENT '模块描述',
    `sys_service_module_sort` int NULL DEFAULT 0 COMMENT '排序',
    `sys_service_module_delete` int NULL DEFAULT 0 COMMENT '删除标记 - 0:未删除, 1:已删除',
    `sys_service_module_status` int NULL DEFAULT 0 COMMENT '状态 - 0:正常, 1:禁用',
    `sys_service_module_type` varchar(50) NULL DEFAULT 'SERVICE' COMMENT '类型 - API/SERVICE/FUNCTION',
    `sys_menu_id` int NULL DEFAULT NULL COMMENT '关联菜单ID - 功能模块(FUNCTION)映射到平台菜单',
    `create_name` varchar(255) NULL DEFAULT NULL,
    `create_by` int NULL DEFAULT NULL,
    `create_time` datetime NULL DEFAULT NULL,
    `update_name` varchar(255) NULL DEFAULT NULL,
    `update_by` int NULL DEFAULT NULL,
    `update_time` datetime NULL DEFAULT NULL,
    PRIMARY KEY (`sys_service_module_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 ;


CREATE TABLE IF NOT EXISTS `sys_service_module_item` (
    `sys_service_module_item_id` int NOT NULL AUTO_INCREMENT,
    `sys_service_id` int NOT NULL COMMENT '服务ID',
    `sys_service_module_id` int NOT NULL COMMENT '模块ID',
    `sys_menu_id` int NULL DEFAULT NULL COMMENT '菜单ID - 关联sys_menu表，租户菜单推送依据',
    `create_name` varchar(255) NULL DEFAULT NULL,
    `create_by` int NULL DEFAULT NULL,
    `create_time` datetime NULL DEFAULT NULL,
    `update_name` varchar(255) NULL DEFAULT NULL,
    `update_by` int NULL DEFAULT NULL,
    `update_time` datetime NULL DEFAULT NULL,
    PRIMARY KEY (`sys_service_module_item_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 ;


CREATE TABLE IF NOT EXISTS `sys_tenant_service` (
    `sys_tenant_service_id` int NOT NULL AUTO_INCREMENT,
    `sys_tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
    `sys_service_id` int NOT NULL COMMENT '服务ID',
    `sys_tenant_service_valid_time` date NULL DEFAULT NULL COMMENT '服务到期时间 - NULL表示永久有效',
    `sys_tenant_service_plan_id` int NULL DEFAULT NULL COMMENT '订阅规格ID（下单时的 sys_service_plan）',
    `sys_tenant_service_plan_name` varchar(100) NULL DEFAULT NULL COMMENT '规格名称快照（下单时的规格名）',
    `sys_tenant_service_price` decimal(12,2) NULL DEFAULT NULL COMMENT '规格价格快照（改价不影响已售订阅）',
    `sys_tenant_service_pay_amount` decimal(12,2) NULL DEFAULT NULL COMMENT '实收金额（线下收款金额，仅记账）',
    `sys_tenant_service_pay_channel` varchar(20) NULL DEFAULT 'OFFLINE' COMMENT '收款方式 - OFFLINE/ONLINE/FREE',
    `sys_tenant_service_pay_time` datetime NULL DEFAULT NULL COMMENT '收款时间',
    `sys_tenant_service_pay_remark` varchar(255) NULL DEFAULT NULL COMMENT '收款备注（流水号/发票号等）',
    `create_name` varchar(255) NULL DEFAULT NULL,
    `create_by` int NULL DEFAULT NULL,
    `create_time` datetime NULL DEFAULT NULL,
    `update_name` varchar(255) NULL DEFAULT NULL,
    `update_by` int NULL DEFAULT NULL,
    `update_time` datetime NULL DEFAULT NULL,
    PRIMARY KEY (`sys_tenant_service_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 ;

-- ---------------------------------------------------------------------
-- 2. sys_service_plan 服务价格规格
--    一个服务可以按不同时长卖不同价（月付/季付/年付），
--    价格不放在 sys_service 上，单独一张规格表；
--    租户订阅时把所选规格的「名称 + 价格」快照进 sys_tenant_service，
--    之后调整规格价不影响已经卖出去的订阅。
--    收费模式：后台管理员直接录入（线下收款），不接支付渠道；
--    sys_tenant_service_pay_channel 预留 ONLINE，当前只写 OFFLINE。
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
