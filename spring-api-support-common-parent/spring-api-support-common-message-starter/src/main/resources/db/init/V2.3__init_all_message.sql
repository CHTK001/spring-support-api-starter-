-- =====================================================================
-- V2.3__init_all_message.sql
-- 妯″潡 message锛氫袱鏂囦欢鍒讹紙init=缁撴瀯 / initdata=绉嶅瓙锛夛紝2026-12-17 鍚堝苟
-- 鍚堝苟鏉ユ簮锛堢増鏈崌搴忥級锛?(System.Collections.Hashtable.files -join '銆?)
-- 骞傜瓑瑕佹眰锛欳REATE TABLE IF NOT EXISTS / ADD COLUMN IF NOT EXISTS / information_schema 瀹堝崼 / INSERT IGNORE
-- =====================================================================
-- ---- 浠ヤ笅鍐呭鏉ヨ嚜 V2.1__init_all_message.sql ----
-- =====================================================================
-- V2.1__init_all_message.sql - spring-api-support-common-message-starter 全量表结构
-- 2026-12-01 合并: 原 V2.0__init_all_message.sql（建表基线）与
--   V2.1__add_message_template_columns.sql（模板渠道/外部编码/参数结构三列）
--   按原顺序并入本文件并删除原文件；换新文件名以便存量库补跑新增内容。
-- 通道: INIT 同步建表（表结构先于种子数据就位）
-- 说明: 本文件是该模块唯一的建表入口。此前分散的
--   V1.0__init_all_message.sql 已在本次收敛中并入本文件并删除。
--   本模块无种子数据，initdata 文件仅保留纯注释占位（V2.0__initdata_all_message.sql）。
-- =====================================================================
-- =====================================================================
-- V1.0__init_all_message.sql - spring-api-support-common-message-starter full DDL
-- merged from loose scripts:
--   V1.0__init_message.sql
-- =====================================================================


-- ---------------------------------------------------------------------
-- source: V1.0__init_message.sql
-- ---------------------------------------------------------------------
/*
 * 消息推送模块 - 数据库初始化脚本
 *
 * 包含表:
 *   - sys_message_provider: 消息提供商表
 *   - sys_message_template: 消息模板表
 *   - sys_message_log: 消息推送日志表
 *
 * 用于管理消息服务商配置与消息模板，提供统一的消息推送能力。
 *
 * @author CH
 * @version 1.0
 * @since 2026-08-03
 */

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =====================================================
-- 1. 消息提供商表 (sys_message_provider)
-- 用途: 管理短信、邮件、微信、钉钉等消息服务商配置
-- =====================================================
CREATE TABLE IF NOT EXISTS `sys_message_provider` (

    `sys_message_provider_id` int NOT NULL AUTO_INCREMENT COMMENT '提供商ID - 主键自增',
    `sys_message_provider_code` varchar(255) NULL DEFAULT NULL COMMENT '提供商编码 - 唯一标识，如 aliyun/tencent/smtp',
    `sys_message_provider_name` varchar(255) NULL DEFAULT NULL COMMENT '提供商名称 - 显示名称',
    `sys_message_provider_type` varchar(64) NULL DEFAULT NULL COMMENT '提供商类型 - EMAIL/SMS/WECHAT/DINGDING/FEISHU等',
    `sys_message_provider_vender` varchar(128) NULL DEFAULT NULL COMMENT '厂家编码 - 适配的扩展厂家标识',
    `sys_message_provider_app_id` varchar(255) NULL DEFAULT NULL COMMENT '应用ID - 用于API认证',
    `sys_message_provider_app_secret` varchar(255) NULL DEFAULT NULL COMMENT '应用密钥 - 用于API认证',
    `sys_message_provider_sign` varchar(255) NULL DEFAULT NULL COMMENT '签名 - 短信/接口签名',
    `sys_message_provider_endpoint` varchar(255) NULL DEFAULT NULL COMMENT '端点地址 - API服务端点URL',
    `sys_message_provider_api_address` varchar(255) NULL DEFAULT NULL COMMENT 'API地址 - 接口服务基础地址',
    `sys_message_provider_smtp_host` varchar(255) NULL DEFAULT NULL COMMENT 'SMTP主机 - 邮件服务器主机地址',
    `sys_message_provider_smtp_port` int NULL DEFAULT NULL COMMENT 'SMTP端口 - 邮件服务器端口号',
    `sys_message_provider_smtp_password` varchar(255) NULL DEFAULT NULL COMMENT 'SMTP密码 - 邮件服务器授权码',
    `sys_message_provider_smtp_from` varchar(255) NULL DEFAULT NULL COMMENT 'SMTP发件人 - 发件人邮箱地址',
    `sys_message_provider_webhook_url` varchar(512) NULL DEFAULT NULL COMMENT 'Webhook地址 - 用于钉钉、飞书等机器人',
    `sys_message_provider_delete` int NULL DEFAULT 0 COMMENT '是否删除 - 0:未删除, 1:已删除',
    `sys_message_provider_status` int NULL DEFAULT 1 COMMENT '是否启用 - 0:禁用, 1:启用',
    `sys_message_provider_interval` int NULL DEFAULT 1 COMMENT '重复消息间隔 - 分钟，间隔内同一接收人相同模板/内容不重复发送，默认1分钟，0表示不限制',
    `sys_message_provider_sort` int NULL DEFAULT 0 COMMENT '排序号 - 列表显示顺序',
    `sys_message_provider_remark` varchar(255) NULL DEFAULT NULL COMMENT '描述 - 提供商用途说明',
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_message_provider_id`),
    UNIQUE KEY `uk_provider_code` (`sys_message_provider_code`),
    KEY `idx_provider_type` (`sys_message_provider_type`),
    KEY `idx_provider_status` (`sys_message_provider_status`)
) ENGINE=InnoDB;

-- =====================================================
-- 2. 消息模板表 (sys_message_template)
-- 用途: 管理各渠道消息模板，支持变量替换与内容/回调配置
-- =====================================================
CREATE TABLE IF NOT EXISTS `sys_message_template` (

    `sys_message_template_id` int NOT NULL AUTO_INCREMENT COMMENT '模板ID - 主键自增',
    `sys_message_provider_id` int NULL DEFAULT NULL COMMENT '提供商ID - 关联消息提供商',
    `sys_message_template_code` varchar(255) NULL DEFAULT NULL COMMENT '模板编码 - 唯一标识',
    `sys_message_template_name` varchar(255) NULL DEFAULT NULL COMMENT '模板名称',
    `sys_message_template_title` varchar(255) NULL DEFAULT NULL COMMENT '模板标题(支持变量)',
    `sys_message_template_type` varchar(64) NULL DEFAULT NULL COMMENT '模板类型 - EMAIL/SMS/WECHAT/DINGDING/FEISHU',
    `sys_message_channel` varchar(64) NULL DEFAULT NULL COMMENT '消息渠道',
    `sys_message_external_code` varchar(255) NULL DEFAULT NULL COMMENT '外部渠道模板编码',
    `sys_message_param_schema` varchar(255) NULL DEFAULT NULL COMMENT '参数结构定义(JSON Schema)',
    `sys_message_template_variables` varchar(1024) NULL DEFAULT NULL COMMENT '变量清单 - 逗号分隔，前端下拉/校验用',
    `sys_message_template_category` int NULL DEFAULT NULL COMMENT '模板分类',
    `sys_message_template_content` text NULL COMMENT '模板内容 - 模板内容，变量用${var}表示',
    `sys_message_template_callback_url` varchar(512) NULL DEFAULT NULL COMMENT '回调地址 - 邮件状态回调URL',
    `sys_message_template_delete` int NULL DEFAULT 0 COMMENT '是否删除 - 0:未删除, 1:已删除',
    `sys_message_template_status` int NULL DEFAULT 1 COMMENT '是否启用 - 0:禁用, 1:启用',
    `sys_message_template_sort` int NULL DEFAULT 0 COMMENT '模板优先级',
    `sys_message_template_default` int NULL DEFAULT 0 COMMENT '是否默认 - 0:否, 1:是',
    `sys_message_template_remark` varchar(512) NULL DEFAULT NULL COMMENT '备注说明',
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_message_template_id`),
    KEY `idx_template_provider` (`sys_message_provider_id`),
    KEY `idx_template_code` (`sys_message_template_code`),
    KEY `idx_template_status` (`sys_message_template_status`)
) ENGINE=InnoDB;

-- =====================================================
-- 3. 消息推送日志表 (sys_message_log)
-- 用途: 记录消息推送历史，包含发送内容、结果、耗时等
-- =====================================================
CREATE TABLE IF NOT EXISTS `sys_message_log` (

    `sys_message_log_id` int NOT NULL AUTO_INCREMENT COMMENT '日志ID - 主键自增',
    `sys_message_log_target` varchar(255) NULL DEFAULT NULL COMMENT '接收人 - 手机号/邮箱/用户ID等',
    `sys_message_template_id` int NULL DEFAULT NULL COMMENT '模板ID - 使用的模板',
    `sys_message_provider_id` int NULL DEFAULT NULL COMMENT '提供商ID - 使用的消息提供商',
    `sys_message_log_channel` varchar(64) NULL DEFAULT NULL COMMENT '渠道标识 - 实际发送渠道',
    `sys_message_log_content` longtext NULL COMMENT '发送内容 - 最终发送的消息内容',
    `sys_message_log_param` longtext NULL COMMENT '模板参数 - JSON格式的模板变量',
    `sys_message_cost` decimal(10, 2) NULL DEFAULT NULL COMMENT '耗时 - 发送耗时(毫秒)',
    `sys_message_code` varchar(64) NULL DEFAULT NULL COMMENT '返回码 - SUCCESS/FAILURE',
    `sys_message_message` text NULL COMMENT '返回消息 - 错误信息',
    `sys_message_log_subject` varchar(512) NULL DEFAULT NULL COMMENT '消息主题 - 邮件标题等',
    `sys_message_log_message_id` varchar(255) NULL DEFAULT NULL COMMENT '消息ID - 服务商返回的消息标识',
    `sys_message_batch_id` varchar(64) NULL DEFAULT NULL COMMENT '批次号 - 同一次发送请求的接收人共享',
    `sys_message_track_token` varchar(64) NULL DEFAULT NULL COMMENT '追踪标识 - 邮件阅读追踪token，用于回写已读状态',
    `sys_message_read_status` int NULL DEFAULT 0 COMMENT '已读状态 - 0:未读, 1:已读',
    `sys_message_read_time` datetime NULL DEFAULT NULL COMMENT '已读时间 - 收件人打开邮件触发追踪的时间',
    `sys_message_log_delete` int NULL DEFAULT 0 COMMENT '是否删除 - 0:未删除, 1:已删除',
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_message_log_id`),
    KEY `idx_log_target` (`sys_message_log_target`),
    KEY `idx_log_template` (`sys_message_template_id`),
    KEY `idx_log_provider` (`sys_message_provider_id`),
    KEY `idx_log_create_time` (`create_time`),
    KEY `idx_log_track_token` (`sys_message_track_token`),
    KEY `idx_log_batch` (`sys_message_batch_id`)
) ENGINE=InnoDB;

-- =====================================================================
-- 以下并入原 V2.1__add_message_template_columns.sql（模板渠道/外部编码/参数结构）
-- 只补三列可空字段，不转换模板类型、不搬运数据，也不触及 account 的渠道模板表。
-- =====================================================================
ALTER TABLE `sys_message_template` ADD COLUMN IF NOT EXISTS `sys_message_channel` varchar(64) NULL DEFAULT NULL COMMENT '消息渠道';
ALTER TABLE `sys_message_template` ADD COLUMN IF NOT EXISTS `sys_message_external_code` varchar(255) NULL DEFAULT NULL COMMENT '外部渠道模板编码';
ALTER TABLE `sys_message_template` ADD COLUMN IF NOT EXISTS `sys_message_param_schema` varchar(255) NULL DEFAULT NULL COMMENT '参数结构定义(JSON Schema)';
ALTER TABLE `sys_message_template` ADD COLUMN IF NOT EXISTS `sys_message_template_variables` varchar(1024) NULL DEFAULT NULL COMMENT '变量清单 - 逗号分隔，前端下拉/校验用';

-- ---- 浠ヤ笅鍐呭鏉ヨ嚜 V2.2__init_all_message.sql ----
-- =====================================================================
-- V2.2__init_all_message.sql - spring-api-support-common-message-starter 全量表结构
-- 2026-12-01 合并: 原 V2.0__init_all_message.sql（建表基线）与
--   V2.1__add_message_template_columns.sql（模板渠道/外部编码/参数结构三列）
--   按原顺序并入本文件并删除原文件；换新文件名以便存量库补跑新增内容。
-- 通道: INIT 同步建表（表结构先于种子数据就位）
-- 说明: 本文件是该模块唯一的建表入口。此前分散的
--   V1.0__init_all_message.sql 已在本次收敛中并入本文件并删除。
--   模板库与发送日志随业务归入本模块，种子与回填在 V2.2__initdata_all_message.sql。
-- =====================================================================
-- =====================================================================
-- V1.0__init_all_message.sql - spring-api-support-common-message-starter full DDL
-- merged from loose scripts:
--   V1.0__init_message.sql
-- =====================================================================


-- ---------------------------------------------------------------------
-- source: V1.0__init_message.sql
-- ---------------------------------------------------------------------
/*
 * 消息推送模块 - 数据库初始化脚本
 *
 * 包含表:
 *   - sys_message_provider: 消息提供商表
 *   - sys_message_template: 消息模板表
 *   - sys_message_log: 消息推送日志表
 *
 * 用于管理消息服务商配置与消息模板，提供统一的消息推送能力。
 *
 * @author CH
 * @version 1.0
 * @since 2026-08-03
 */

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =====================================================
-- 1. 消息提供商表 (sys_message_provider)
-- 用途: 管理短信、邮件、微信、钉钉等消息服务商配置
-- =====================================================
CREATE TABLE IF NOT EXISTS `sys_message_provider` (

    `sys_message_provider_id` int NOT NULL AUTO_INCREMENT COMMENT '提供商ID - 主键自增',
    `sys_message_provider_code` varchar(255) NULL DEFAULT NULL COMMENT '提供商编码 - 唯一标识，如 aliyun/tencent/smtp',
    `sys_message_provider_name` varchar(255) NULL DEFAULT NULL COMMENT '提供商名称 - 显示名称',
    `sys_message_provider_type` varchar(64) NULL DEFAULT NULL COMMENT '提供商类型 - EMAIL/SMS/WECHAT/DINGDING/FEISHU等',
    `sys_message_provider_vender` varchar(128) NULL DEFAULT NULL COMMENT '厂家编码 - 适配的扩展厂家标识',
    `sys_message_provider_app_id` varchar(255) NULL DEFAULT NULL COMMENT '应用ID - 用于API认证',
    `sys_message_provider_app_secret` varchar(255) NULL DEFAULT NULL COMMENT '应用密钥 - 用于API认证',
    `sys_message_provider_sign` varchar(255) NULL DEFAULT NULL COMMENT '签名 - 短信/接口签名',
    `sys_message_provider_endpoint` varchar(255) NULL DEFAULT NULL COMMENT '端点地址 - API服务端点URL',
    `sys_message_provider_api_address` varchar(255) NULL DEFAULT NULL COMMENT 'API地址 - 接口服务基础地址',
    `sys_message_provider_smtp_host` varchar(255) NULL DEFAULT NULL COMMENT 'SMTP主机 - 邮件服务器主机地址',
    `sys_message_provider_smtp_port` int NULL DEFAULT NULL COMMENT 'SMTP端口 - 邮件服务器端口号',
    `sys_message_provider_smtp_password` varchar(255) NULL DEFAULT NULL COMMENT 'SMTP密码 - 邮件服务器授权码',
    `sys_message_provider_smtp_from` varchar(255) NULL DEFAULT NULL COMMENT 'SMTP发件人 - 发件人邮箱地址',
    `sys_message_provider_webhook_url` varchar(512) NULL DEFAULT NULL COMMENT 'Webhook地址 - 用于钉钉、飞书等机器人',
    `sys_message_provider_delete` int NULL DEFAULT 0 COMMENT '是否删除 - 0:未删除, 1:已删除',
    `sys_message_provider_status` int NULL DEFAULT 1 COMMENT '是否启用 - 0:禁用, 1:启用',
    `sys_message_provider_interval` int NULL DEFAULT 1 COMMENT '重复消息间隔 - 分钟，间隔内同一接收人相同模板/内容不重复发送，默认1分钟，0表示不限制',
    `sys_message_provider_sort` int NULL DEFAULT 0 COMMENT '排序号 - 列表显示顺序',
    `sys_message_provider_remark` varchar(255) NULL DEFAULT NULL COMMENT '描述 - 提供商用途说明',
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_message_provider_id`),
    UNIQUE KEY `uk_provider_code` (`sys_message_provider_code`),
    KEY `idx_provider_type` (`sys_message_provider_type`),
    KEY `idx_provider_status` (`sys_message_provider_status`)
) ENGINE=InnoDB;

-- =====================================================
-- 2. 消息模板表 (sys_message_template)
-- 用途: 管理各渠道消息模板，支持变量替换与内容/回调配置
-- =====================================================
CREATE TABLE IF NOT EXISTS `sys_message_template` (

    `sys_message_template_id` int NOT NULL AUTO_INCREMENT COMMENT '模板ID - 主键自增',
    `sys_message_provider_id` int NULL DEFAULT NULL COMMENT '提供商ID - 关联消息提供商',
    `sys_message_template_code` varchar(255) NULL DEFAULT NULL COMMENT '模板编码 - 唯一标识',
    `sys_message_template_name` varchar(255) NULL DEFAULT NULL COMMENT '模板名称',
    `sys_message_template_title` varchar(255) NULL DEFAULT NULL COMMENT '模板标题(支持变量)',
    `sys_message_template_type` varchar(64) NULL DEFAULT NULL COMMENT '模板类型 - EMAIL/SMS/WECHAT/DINGDING/FEISHU',
    `sys_message_channel` varchar(64) NULL DEFAULT NULL COMMENT '消息渠道',
    `sys_message_external_code` varchar(255) NULL DEFAULT NULL COMMENT '外部渠道模板编码',
    `sys_message_param_schema` varchar(255) NULL DEFAULT NULL COMMENT '参数结构定义(JSON Schema)',
    `sys_message_template_variables` varchar(1024) NULL DEFAULT NULL COMMENT '变量清单 - 逗号分隔，前端下拉/校验用',
    `sys_message_template_category` int NULL DEFAULT NULL COMMENT '模板分类',
    `sys_message_template_content` text NULL COMMENT '模板内容 - 模板内容，变量用${var}表示',
    `sys_message_template_callback_url` varchar(512) NULL DEFAULT NULL COMMENT '回调地址 - 邮件状态回调URL',
    `sys_message_template_delete` int NULL DEFAULT 0 COMMENT '是否删除 - 0:未删除, 1:已删除',
    `sys_message_template_status` int NULL DEFAULT 1 COMMENT '是否启用 - 0:禁用, 1:启用',
    `sys_message_template_sort` int NULL DEFAULT 0 COMMENT '模板优先级',
    `sys_message_template_default` int NULL DEFAULT 0 COMMENT '是否默认 - 0:否, 1:是',
    `sys_message_template_remark` varchar(512) NULL DEFAULT NULL COMMENT '备注说明',
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_message_template_id`),
    UNIQUE KEY `uk_template_channel_code` (`sys_message_channel`, `sys_message_template_code`),
    KEY `idx_template_provider` (`sys_message_provider_id`),
    KEY `idx_template_code` (`sys_message_template_code`),
    KEY `idx_template_status` (`sys_message_template_status`)
) ENGINE=InnoDB;

-- =====================================================
-- 3. 消息推送日志表 (sys_message_log)
-- 用途: 记录消息推送历史，包含发送内容、结果、耗时等
-- =====================================================
CREATE TABLE IF NOT EXISTS `sys_message_log` (

    `sys_message_log_id` int NOT NULL AUTO_INCREMENT COMMENT '日志ID - 主键自增',
    `sys_message_log_target` varchar(255) NULL DEFAULT NULL COMMENT '接收人 - 手机号/邮箱/用户ID等',
    `sys_message_template_id` int NULL DEFAULT NULL COMMENT '模板ID - 使用的模板',
    `sys_message_provider_id` int NULL DEFAULT NULL COMMENT '提供商ID - 使用的消息提供商',
    `sys_message_log_channel` varchar(64) NULL DEFAULT NULL COMMENT '渠道标识 - 实际发送渠道',
    `sys_message_log_content` longtext NULL COMMENT '发送内容 - 最终发送的消息内容',
    `sys_message_log_param` longtext NULL COMMENT '模板参数 - JSON格式的模板变量',
    `sys_message_cost` decimal(10, 2) NULL DEFAULT NULL COMMENT '耗时 - 发送耗时(毫秒)',
    `sys_message_code` varchar(64) NULL DEFAULT NULL COMMENT '返回码 - SUCCESS/FAILURE',
    `sys_message_message` text NULL COMMENT '返回消息 - 错误信息',
    `sys_message_log_subject` varchar(512) NULL DEFAULT NULL COMMENT '消息主题 - 邮件标题等',
    `sys_message_log_message_id` varchar(255) NULL DEFAULT NULL COMMENT '消息ID - 服务商返回的消息标识',
    `sys_message_batch_id` varchar(64) NULL DEFAULT NULL COMMENT '批次号 - 同一次发送请求的接收人共享',
    `sys_message_track_token` varchar(64) NULL DEFAULT NULL COMMENT '追踪标识 - 邮件阅读追踪token，用于回写已读状态',
    `sys_message_read_status` int NULL DEFAULT 0 COMMENT '已读状态 - 0:未读, 1:已读',
    `sys_message_read_time` datetime NULL DEFAULT NULL COMMENT '已读时间 - 收件人打开邮件触发追踪的时间',
    `sys_message_log_delete` int NULL DEFAULT 0 COMMENT '是否删除 - 0:未删除, 1:已删除',
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_message_log_id`),
    KEY `idx_log_target` (`sys_message_log_target`),
    KEY `idx_log_template` (`sys_message_template_id`),
    KEY `idx_log_provider` (`sys_message_provider_id`),
    KEY `idx_log_create_time` (`create_time`),
    KEY `idx_log_track_token` (`sys_message_track_token`),
    KEY `idx_log_batch` (`sys_message_batch_id`)
) ENGINE=InnoDB;

-- =====================================================================
-- 以下并入原 V2.1__add_message_template_columns.sql（模板渠道/外部编码/参数结构）
-- 只补三列可空字段，不转换模板类型、不搬运数据。
-- =====================================================================
ALTER TABLE `sys_message_template` ADD COLUMN IF NOT EXISTS `sys_message_channel` varchar(64) NULL DEFAULT NULL COMMENT '消息渠道';
ALTER TABLE `sys_message_template` ADD COLUMN IF NOT EXISTS `sys_message_external_code` varchar(255) NULL DEFAULT NULL COMMENT '外部渠道模板编码';
ALTER TABLE `sys_message_template` ADD COLUMN IF NOT EXISTS `sys_message_param_schema` varchar(255) NULL DEFAULT NULL COMMENT '参数结构定义(JSON Schema)';
ALTER TABLE `sys_message_template` ADD COLUMN IF NOT EXISTS `sys_message_template_variables` varchar(1024) NULL DEFAULT NULL COMMENT '变量清单 - 逗号分隔，前端下拉/校验用';

-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS template_info (

    template_info_id VARCHAR(32) PRIMARY KEY COMMENT '模板主键 ID',
    template_info_name VARCHAR(100) NOT NULL COMMENT '模板名称',
    template_info_subtitle VARCHAR(200) COMMENT '模板副标题',
    template_info_language VARCHAR(8) NOT NULL COMMENT '模板语言：html、vue、jsx、json',
    template_info_type VARCHAR(32) NOT NULL COMMENT '模板类型：document、sms、email、label、other',
    template_info_status VARCHAR(16) DEFAULT 'draft' COMMENT '模板状态：draft、online、offline',
    template_info_content TEXT COMMENT '模板 JSON 描述（设计器产物）',
    template_info_remark VARCHAR(500) COMMENT '备注',
    template_info_creator VARCHAR(64) COMMENT '创建者',
    template_info_modifier VARCHAR(64) COMMENT '最后修改者',
    template_info_deleted TINYINT DEFAULT 0 COMMENT '软删除：0 正常、1 删除',
    template_info_created_at DATETIME COMMENT '创建时间',
    template_info_updated_at DATETIME COMMENT '更新时间',

    -- 以下三列来源扩展（原 V2.1__add_template_source.sql，已并入本文件）：
    -- 消息模板/组卷模板等非绘制模板也能进入统一模板库（pages/template）展示
    template_info_source VARCHAR(32) NOT NULL DEFAULT 'hiprint' COMMENT '来源：hiprint(绘制)/message(消息)/paper(组卷)',
    template_info_source_id VARCHAR(64) COMMENT '来源行 ID（如短信模板的 sys_message_template.id，与 template_info_id 对应）',
    template_info_provider VARCHAR(64) COMMENT '来源提供方（消息提供商 ID / 组卷归属用户 ID，与 template_info_id 对应）',

    -- 三方模板 ID（原 V2.4__add_template_source_code.sql，已并入本文件）：
    -- 固定模板（source=message/paper）内容归三方，按 ID 回查三方模板信息
    template_info_source_code VARCHAR(128) COMMENT '三方模板 ID（来源侧模板编码，如短信模板 sys_message_template_code；hiprint 自建模板为空）',

    KEY `idx_template_info_language` (`template_info_language`),
    KEY `idx_template_info_type` (`template_info_type`),
    KEY `idx_template_info_status` (`template_info_status`),
    KEY `idx_template_info_deleted` (`template_info_deleted`, `template_info_updated_at`),
    KEY `idx_template_info_creator` (`template_info_creator`),
    KEY `idx_template_info_source` (`template_info_source`),
    KEY `idx_template_info_source_id` (`template_info_source_id`),
    KEY `idx_template_info_provider` (`template_info_provider`),
    KEY `idx_template_info_source_code` (`template_info_source_code`),

    -- 模板名称 + 来源唯一（原唯一名称约束改为（名称 + 来源）唯一，避免不同来源模板同名）
    UNIQUE KEY `uk_template_info_name_source` (`template_info_name`, `template_info_source`)

) COMMENT '模板信息';

-- =====================================================================
-- V2.2__init_template_printer.sql - 打印机配置表
-- 通道: INIT 同步建表
-- 说明: 打印机配置由内存缓存改为落库，应用重启后默认打印机等参数不丢。
--
-- 约束: 脚本会被重复执行，一律使用 CREATE TABLE IF NOT EXISTS，
--       索引随建表语句一起创建，避免二次执行报错。
-- =====================================================================

CREATE TABLE IF NOT EXISTS template_printer (

    template_printer_id VARCHAR(32) PRIMARY KEY COMMENT '打印机主键 ID',
    template_printer_name VARCHAR(100) NOT NULL COMMENT '打印机设备名',
    template_printer_address VARCHAR(255) COMMENT '连接地址（IP / 主机名）',
    template_printer_port INT COMMENT '连接端口',
    template_printer_token VARCHAR(255) COMMENT '连接 Token',
    template_printer_username VARCHAR(64) COMMENT '连接用户',
    template_printer_type VARCHAR(64) COMMENT '打印机型号',
    template_printer_remark VARCHAR(500) COMMENT '备注',
    template_printer_default TINYINT DEFAULT 0 COMMENT '是否默认：0 否、1 是',
    template_printer_created_at DATETIME COMMENT '创建时间',
    template_printer_updated_at DATETIME COMMENT '更新时间',

    UNIQUE KEY `uk_template_printer_name` (`template_printer_name`),
    KEY `idx_template_printer_default` (`template_printer_default`)

) COMMENT '打印机配置';

-- =====================================================================
-- V2.3__init_template_provider_log.sql - 提供商与调用日志表
-- 通道: INIT 同步建表
-- 说明:
--   1. template_provider 承载 pages/template 左栏「提供商轨」的数据：
--      凭据 / 端点 / 支持的模板类型 / 是否允许自定义设计 / 绑定的来源同步器。
--      模板通过 template_info.template_info_provider 归到提供商下。
--   2. template_log 承载模板的预览 / 设计 / 打印 / 同步轨迹，只做审计。
--
-- 约束: 脚本会被重复执行，一律使用 CREATE TABLE IF NOT EXISTS，
--       索引随建表语句一起创建，避免二次执行报错。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 模板提供商（一条记录 = 一条模板来源通道）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS template_provider (

    template_provider_id VARCHAR(64) PRIMARY KEY COMMENT '提供商主键 ID',
    template_provider_name VARCHAR(100) NOT NULL COMMENT '提供商名称（显示名，如「阿里云短信」）',
    template_provider_vendor VARCHAR(32) COMMENT '接入方：aliyun、tencent、self',
    template_provider_ak VARCHAR(255) COMMENT 'Access Key',
    template_provider_sk VARCHAR(255) COMMENT 'Secret Key',
    template_provider_endpoint VARCHAR(255) COMMENT '服务端点（域名或自建服务地址）',
    template_provider_types VARCHAR(200) COMMENT '支持的模板类型，逗号分隔：document、sms、email、label、other',
    template_provider_custom_design TINYINT DEFAULT 0 COMMENT '是否支持自定义模板设计：0 否、1 是',
    template_provider_status VARCHAR(16) DEFAULT 'online' COMMENT '状态：online 已启用、offline 已停用',
    template_provider_source VARCHAR(32) COMMENT '绑定的来源同步器：message、paper，空表示本地提供商',
    template_provider_last_sync_at DATETIME COMMENT '最近一次同步时间',
    template_provider_owner VARCHAR(64) COMMENT '负责人',
    template_provider_remark VARCHAR(500) COMMENT '说明',
    template_provider_created_at DATETIME COMMENT '创建时间',
    template_provider_updated_at DATETIME COMMENT '更新时间',

    UNIQUE KEY `uk_template_provider_name` (`template_provider_name`),
    KEY `idx_template_provider_status` (`template_provider_status`),
    KEY `idx_template_provider_source` (`template_provider_source`)

) COMMENT '模板提供商';

-- ---------------------------------------------------------------------
-- 模板调用日志（预览 / 设计 / 打印 / 同步）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS template_log (

    template_log_id VARCHAR(32) PRIMARY KEY COMMENT '日志主键 ID',
    template_log_template_id VARCHAR(64) COMMENT '模板 ID（同步类操作记录提供商 ID）',
    template_log_template_name VARCHAR(200) COMMENT '模板名称（同步类操作记录提供商名称）',
    template_log_action VARCHAR(16) COMMENT '操作：preview、design、print、sync',
    template_log_parameters TEXT COMMENT '调用参数（JSON 串）',
    template_log_ip VARCHAR(64) COMMENT '调用方 IP',
    template_log_operator VARCHAR(64) COMMENT '操作人',
    template_log_created_at DATETIME COMMENT '创建时间',

    KEY `idx_template_log_created_at` (`template_log_created_at`),
    KEY `idx_template_log_template` (`template_log_template_id`, `template_log_created_at`),
    KEY `idx_template_log_action` (`template_log_action`)

) COMMENT '模板调用日志';

-- =====================================================================
-- 统一发送日志：邮件与短信通道每次发送的完整轨迹，随发送编排归消息模块。
-- =====================================================================

CREATE TABLE IF NOT EXISTS sys_account_send_log (

    sys_account_send_log_id VARCHAR(32) PRIMARY KEY COMMENT '日志主键 ID（UUID）',
    sys_account_send_log_time DATETIME COMMENT '发送时间',
    sys_account_send_log_kind VARCHAR(16) COMMENT '账号种类：EMAIL / SMS',
    sys_account_send_log_account_id VARCHAR(64) COMMENT '发信账号 ID',
    sys_account_send_log_account_name VARCHAR(128) COMMENT '发信账号名称',
    sys_account_send_log_provider VARCHAR(64) COMMENT '发送通道：email / alibaba-sms / tencent-sms / baidu-sms',
    sys_account_send_log_target VARCHAR(255) COMMENT '收件人（邮箱地址 / 手机号）',
    sys_account_send_log_cc VARCHAR(512) COMMENT '抄送（仅邮件，逗号分隔）',
    sys_account_send_log_subject VARCHAR(512) COMMENT '主题（邮件）',
    sys_account_send_log_content MEDIUMTEXT COMMENT '完整正文',
    sys_account_send_log_template_code VARCHAR(128) COMMENT '模板编码',
    sys_account_send_log_success TINYINT DEFAULT 0 COMMENT '是否成功：0 失败、1 成功',
    sys_account_send_log_message_id VARCHAR(255) COMMENT '服务商消息标识',
    sys_account_send_log_error VARCHAR(2000) COMMENT '失败原因',
    sys_account_send_log_cost_ms BIGINT COMMENT '耗时（毫秒）',
    sys_account_send_log_source VARCHAR(64) COMMENT '调用来源：mailbox / system:sms-code / system:message-push',
    sys_account_send_log_created_at DATETIME COMMENT '写入时间',

    KEY `idx_account_send_log_time` (`sys_account_send_log_time`),
    KEY `idx_account_send_log_kind` (`sys_account_send_log_kind`),
    KEY `idx_account_send_log_target` (`sys_account_send_log_target`),
    KEY `idx_account_send_log_success` (`sys_account_send_log_success`),
    KEY `idx_account_send_log_account` (`sys_account_send_log_account_id`),
    KEY `idx_account_send_log_source` (`sys_account_send_log_source`)

) COMMENT '账号发送日志（邮件 / 短信通道级）';

-- =====================================================================
-- 站内消息（sys_message / sys_message_recipient）
-- 业务归 message 模块：消息本体、接收人送达/已读状态、分页、统计、撤回与删除。
-- 从 common-system 的 V1.5 迁入；CREATE TABLE IF NOT EXISTS 保证存量库幂等。
-- =====================================================================

CREATE TABLE IF NOT EXISTS `sys_message` (
    `sys_message_id` int NOT NULL AUTO_INCREMENT,
    `sys_message_title` varchar(255) NULL DEFAULT NULL,
    `sys_message_content` varchar(1000) NULL DEFAULT NULL,
    `sys_message_type` varchar(255) NULL DEFAULT NULL,
    `sys_message_level` varchar(255) NULL DEFAULT NULL,
    `sys_message_channel` varchar(32) NULL DEFAULT 'PLATFORM' COMMENT '渠道类型: PLATFORM/EMAIL/SMS',
    `sys_message_sender_id` int NULL DEFAULT NULL,
    `sys_message_sender_name` varchar(255) NULL DEFAULT NULL,
    `sys_message_receiver_id` int NULL DEFAULT NULL,
    `sys_message_receiver_name` varchar(255) NULL DEFAULT NULL,
    `sys_message_read` int NULL DEFAULT NULL,
    `sys_message_read_time` datetime NULL DEFAULT NULL,
    `sys_message_send_time` datetime NULL DEFAULT NULL,
    `sys_message_expire_time` datetime NULL DEFAULT NULL,
    `sys_message_biz_type` varchar(255) NULL DEFAULT NULL,
    `sys_message_biz_id` varchar(255) NULL DEFAULT NULL,
    `sys_message_url` varchar(255) NULL DEFAULT NULL,
    `sys_message_extra` varchar(1000) NULL DEFAULT NULL,
    `sys_message_status` int NULL DEFAULT NULL,
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_message_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS `sys_message_recipient` (
    `sys_message_recipient_id` bigint NOT NULL AUTO_INCREMENT,
    `sys_message_id` bigint NULL DEFAULT NULL COMMENT '关联站内消息ID',
    `recipient_type` varchar(16) NULL DEFAULT NULL COMMENT '接收人类型: USER/EMAIL/PHONE',
    `recipient_address` varchar(255) NULL DEFAULT NULL COMMENT '接收人地址',
    `delivery_status` varchar(16) NULL DEFAULT NULL COMMENT '送达状态: SENT/FAILED',
    `read_status` varchar(16) NULL DEFAULT 'UNREAD' COMMENT '已读状态: READ/UNREAD',
    `read_time` datetime NULL DEFAULT NULL COMMENT '阅读时间',
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_message_recipient_id`),
    KEY `idx_message_recipient_msg` (`sys_message_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci;

