-- 支付 · 会员套餐与开通订单（V4.1）
-- 全局配置新增会员重复购买开关；新建会员套餐 / 用户会员 / 会员开通订单三表

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_member_repeat_purchase'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_member_repeat_purchase` TINYINT(1) DEFAULT 1 COMMENT ''会员是否允许重复购买（未过期时续期叠加）：1-允许 0-不允许（未过期不可再购）''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS `pay_member_plan` (
  `pay_member_plan_id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '套餐ID',
  `pay_member_plan_merchant_id` BIGINT DEFAULT NULL COMMENT '适用商户ID（空=全部商户通用）',
  `pay_member_plan_name` VARCHAR(64) NOT NULL COMMENT '套餐名称',
  `pay_member_plan_level` INT NOT NULL DEFAULT 1 COMMENT '等级序号（数值越大等级越高）',
  `pay_member_plan_desc_text` VARCHAR(255) DEFAULT NULL COMMENT '套餐描述',
  `pay_member_plan_month_price` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '月付价（元）',
  `pay_member_plan_year_price` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '年付价（元，0=不提供年付）',
  `pay_member_plan_duration_days` INT NOT NULL DEFAULT 30 COMMENT '单次购买有效天数（按支付成功时刻起算）',
  `pay_member_plan_discount_rate` DECIMAL(6,4) NOT NULL DEFAULT 1.0000 COMMENT '商品折扣率（0.9=9折，1=无折扣，最高1）',
  `pay_member_plan_scope_type` VARCHAR(16) NOT NULL DEFAULT 'ALL' COMMENT '折扣适用范围：ALL-全部商品 / MERCHANT-指定商户 / PRODUCT-指定商品',
  `pay_member_plan_scope_ids` VARCHAR(1024) DEFAULT NULL COMMENT '适用范围ID列表（逗号分隔，ALL时忽略）',
  `pay_member_plan_channel_types` VARCHAR(255) DEFAULT NULL COMMENT '支持折扣的渠道类型逗号分隔（空=全部渠道）',
  `pay_member_plan_benefits` VARCHAR(1024) DEFAULT NULL COMMENT '权益清单（分号分隔，前端逐行展示）',
  `pay_member_plan_sort_no` INT NOT NULL DEFAULT 0 COMMENT '排序',
  `pay_member_plan_recommended` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否推荐套餐：1-是',
  `pay_member_plan_status` VARCHAR(16) NOT NULL DEFAULT 'ENABLED' COMMENT '状态：ENABLED-启用 / DISABLED-停用',
  `pay_member_plan_remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `pay_member_plan_deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `pay_member_plan_created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `pay_member_plan_updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  KEY `idx_pay_member_plan_merchant` (`pay_member_plan_merchant_id`, `pay_member_plan_status`, `pay_member_plan_deleted`),
  KEY `idx_pay_member_plan_level` (`pay_member_plan_level`)
) COMMENT='会员套餐';

CREATE TABLE IF NOT EXISTS `pay_member_user` (
  `pay_member_user_id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '用户会员ID',
  `pay_member_user_plan_id` BIGINT NOT NULL COMMENT '当前套餐ID',
  `pay_member_user_merchant_id` BIGINT NOT NULL COMMENT '归属商户ID',
  `pay_member_user_user_id` BIGINT NOT NULL COMMENT '用户ID',
  `pay_member_user_status` VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE-有效 / EXPIRED-已过期 / CANCELLED-已取消',
  `pay_member_user_start_at` DATETIME NOT NULL COMMENT '生效开始',
  `pay_member_user_expire_at` DATETIME NOT NULL COMMENT '到期时刻（时间轮按此时刻置 EXPIRED）',
  `pay_member_user_open_order_no` VARCHAR(64) DEFAULT NULL COMMENT '最近开通订单号',
  `pay_member_user_created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `pay_member_user_updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY `uk_pay_member_user` (`pay_member_user_merchant_id`, `pay_member_user_user_id`, `pay_member_user_plan_id`),
  KEY `idx_pay_member_user_expire` (`pay_member_user_status`, `pay_member_user_expire_at`)
) COMMENT='用户会员';

CREATE TABLE IF NOT EXISTS `pay_member_order` (
  `pay_member_order_id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '开通订单ID',
  `pay_member_order_order_no` VARCHAR(64) NOT NULL COMMENT '开通订单号（MO 前缀）',
  `pay_member_order_plan_id` BIGINT NOT NULL COMMENT '套餐ID',
  `pay_member_order_plan_name` VARCHAR(64) DEFAULT NULL COMMENT '套餐名称快照',
  `pay_member_order_merchant_id` BIGINT NOT NULL COMMENT '商户ID',
  `pay_member_order_user_id` BIGINT NOT NULL COMMENT '用户ID',
  `pay_member_order_billing_cycle` VARCHAR(16) NOT NULL DEFAULT 'MONTH' COMMENT '计费周期：MONTH-月付 / YEAR-年付',
  `pay_member_order_amount` DECIMAL(12,2) NOT NULL COMMENT '应付金额（元）',
  `pay_member_order_paid_amount` DECIMAL(12,2) DEFAULT NULL COMMENT '实付金额',
  `pay_member_order_currency` VARCHAR(8) NOT NULL DEFAULT 'CNY' COMMENT '币种',
  `pay_member_order_status` VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING-待支付 / PAID-已开通 / CANCELLED-已取消 / FAILED-失败',
  `pay_member_order_pay_channel_type` VARCHAR(32) DEFAULT NULL COMMENT '支付渠道类型（钱包/微信/支付宝等）',
  `pay_member_order_pay_order_no` VARCHAR(64) DEFAULT NULL COMMENT '关联支付订单号（pay_order.order_no，走现有支付链路时填写）',
  `pay_member_order_third_party_no` VARCHAR(128) DEFAULT NULL COMMENT '第三方支付单号',
  `pay_member_order_effect_start_at` DATETIME DEFAULT NULL COMMENT '本次生效开始快照',
  `pay_member_order_effect_expire_at` DATETIME DEFAULT NULL COMMENT '本次到期时刻快照',
  `pay_member_order_remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `pay_member_order_deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `pay_member_order_created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `pay_member_order_updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY `uk_pay_member_order_no` (`pay_member_order_order_no`),
  KEY `idx_pay_member_order_user` (`pay_member_order_merchant_id`, `pay_member_order_user_id`, `pay_member_order_status`),
  KEY `idx_pay_member_order_pay` (`pay_member_order_pay_order_no`)
) COMMENT='会员开通订单';
