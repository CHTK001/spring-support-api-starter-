-- ============================================================
-- 支付 · 商品域与统计时间轮（V4.2，2026-12-17 恢复）
--   pay_product                 商品主数据
--   pay_product_merchant        商品可售商户关系
--   pay_product_ext             商品扩展：单位/图片/添加人/负责人/审核/售卖统计
--   pay_product_discount_rule   商品多时段折扣规则
--   pay_order_item              订单明细快照（历史库已建，此处补齐新库形态）
--   pay_coupon_template_scope   优惠券模板适用范围（同上）
--   pay_stat_config             支付统计时间轮配置 + 种子
-- 全部 CREATE TABLE IF NOT EXISTS / INSERT IGNORE，存量库安全、可反复执行。
-- ============================================================

CREATE TABLE IF NOT EXISTS `pay_product` (
  `pay_product_id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '商品ID',
  `pay_product_no` VARCHAR(64) NOT NULL UNIQUE COMMENT '商品编码',
  `pay_product_name` VARCHAR(128) NOT NULL COMMENT '商品名称',
  `pay_product_description` VARCHAR(500) DEFAULT NULL COMMENT '商品描述',
  `pay_product_unit_price` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '售价',
  `pay_product_discount_rate` DECIMAL(6,4) NOT NULL DEFAULT 1.0000 COMMENT '折扣率:1为无折扣 0.9为九折',
  `pay_product_status` VARCHAR(16) NOT NULL DEFAULT 'ENABLED' COMMENT '状态:ENABLED/DISABLED',
  `pay_product_deleted` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `pay_product_version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `pay_product_created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `pay_product_updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  INDEX `idx_pay_product_status` (`pay_product_status`),
  INDEX `idx_pay_product_deleted` (`pay_product_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品主数据表';

CREATE TABLE IF NOT EXISTS `pay_product_merchant` (
  `pay_product_merchant_id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
  `pay_product_merchant_product_id` BIGINT NOT NULL COMMENT '商品ID',
  `pay_product_merchant_merchant_id` BIGINT NOT NULL COMMENT '商户ID',
  UNIQUE KEY `uk_pay_product_merchant` (`pay_product_merchant_product_id`, `pay_product_merchant_merchant_id`),
  INDEX `idx_pay_product_merchant_merchant` (`pay_product_merchant_merchant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品可售商户关系表';

CREATE TABLE IF NOT EXISTS `pay_product_ext` (
  `pay_product_ext_product_id` BIGINT PRIMARY KEY COMMENT '商品ID（与 pay_product 一对一）',
  `pay_product_ext_unit` VARCHAR(16) NOT NULL DEFAULT '件' COMMENT '计量单位',
  `pay_product_ext_images` TEXT DEFAULT NULL COMMENT '商品图片URL列表（JSON 数组）',
  `pay_product_ext_creator_id` BIGINT DEFAULT NULL COMMENT '添加人ID',
  `pay_product_ext_creator_name` VARCHAR(128) DEFAULT NULL COMMENT '添加人名称',
  `pay_product_ext_owner_id` BIGINT DEFAULT NULL COMMENT '商户负责人ID',
  `pay_product_ext_owner_name` VARCHAR(128) DEFAULT NULL COMMENT '商户负责人名称',
  `pay_product_ext_audit_status` VARCHAR(16) NOT NULL DEFAULT 'APPROVED' COMMENT '审核状态:PENDING/APPROVED/REJECTED',
  `pay_product_ext_auditor` VARCHAR(128) DEFAULT NULL COMMENT '审核人',
  `pay_product_ext_audit_remark` VARCHAR(255) DEFAULT NULL COMMENT '审核备注',
  `pay_product_ext_audited_at` DATETIME DEFAULT NULL COMMENT '审核时间',
  `pay_product_ext_sale_count` INT NOT NULL DEFAULT 0 COMMENT '累计售卖数量',
  `pay_product_ext_sale_amount` DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '累计售卖总额',
  `pay_product_ext_created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `pay_product_ext_updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  INDEX `idx_pay_product_ext_audit` (`pay_product_ext_audit_status`),
  INDEX `idx_pay_product_ext_creator` (`pay_product_ext_creator_id`),
  INDEX `idx_pay_product_ext_owner` (`pay_product_ext_owner_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品扩展信息表';

CREATE TABLE IF NOT EXISTS `pay_product_discount_rule` (
  `pay_product_discount_rule_id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '规则ID',
  `pay_product_discount_rule_product_id` BIGINT NOT NULL COMMENT '商品ID',
  `pay_product_discount_rule_name` VARCHAR(64) DEFAULT NULL COMMENT '时段名称',
  `pay_product_discount_rule_start_time` DATETIME NOT NULL COMMENT '折扣开始时间',
  `pay_product_discount_rule_end_time` DATETIME NOT NULL COMMENT '折扣结束时间',
  `pay_product_discount_rule_discount_rate` DECIMAL(6,4) NOT NULL DEFAULT 1.0000 COMMENT '折扣率:1为无折扣 0.9为九折',
  `pay_product_discount_rule_status` VARCHAR(16) NOT NULL DEFAULT 'ENABLED' COMMENT '状态:ENABLED/DISABLED',
  `pay_product_discount_rule_created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `pay_product_discount_rule_updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  INDEX `idx_ppdr_product` (`pay_product_discount_rule_product_id`),
  INDEX `idx_ppdr_window` (`pay_product_discount_rule_start_time`, `pay_product_discount_rule_end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品多时段折扣规则表';

CREATE TABLE IF NOT EXISTS `pay_order_item` (
  `pay_order_item_id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '明细ID',
  `pay_order_item_order_id` BIGINT NOT NULL COMMENT '订单ID',
  `pay_order_item_order_no` VARCHAR(64) NOT NULL COMMENT '订单号',
  `pay_order_item_product_id` BIGINT DEFAULT NULL COMMENT '商品ID，三方补录可为空',
  `pay_order_item_product_no` VARCHAR(64) DEFAULT NULL COMMENT '商品编码',
  `pay_order_item_product_name` VARCHAR(128) NOT NULL COMMENT '商品名称快照',
  `pay_order_item_unit_price` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '成交单价',
  `pay_order_item_quantity` INT NOT NULL DEFAULT 1 COMMENT '数量',
  `pay_order_item_line_amount` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '行金额',
  `pay_order_item_discount_amount` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '行商品折扣',
  `pay_order_item_source` VARCHAR(16) NOT NULL DEFAULT 'INTERNAL' COMMENT '来源:INTERNAL/THIRD_PARTY',
  `pay_order_item_created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  INDEX `idx_pay_order_item_order` (`pay_order_item_order_id`),
  INDEX `idx_pay_order_item_no` (`pay_order_item_order_no`),
  INDEX `idx_pay_order_item_product` (`pay_order_item_product_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单明细快照表';

CREATE TABLE IF NOT EXISTS `pay_coupon_template_scope` (
  `pay_coupon_template_scope_id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
  `pay_coupon_template_scope_template_id` BIGINT NOT NULL COMMENT '模板ID',
  `pay_coupon_template_scope_type` VARCHAR(16) NOT NULL COMMENT '范围类型:PRODUCT/MERCHANT',
  `pay_coupon_template_scope_target_id` BIGINT NOT NULL COMMENT '范围对象ID',
  UNIQUE KEY `uk_pay_coupon_template_scope` (`pay_coupon_template_scope_template_id`, `pay_coupon_template_scope_type`, `pay_coupon_template_scope_target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券模板适用范围表';

-- ---------------------------------------------------------------------
-- 支付统计时间轮配置：按菜单配置指标集合、统计窗口与重算周期。
-- 指标键以英文逗号分隔，取值见 PaymentStatMetricCatalog；配置行由
-- PaymentStatService 启动时加载并按 intervalSeconds 周期重算。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `pay_stat_config` (
  `pay_stat_config_id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
  `pay_stat_config_menu_key` VARCHAR(64) NOT NULL COMMENT '菜单标识',
  `pay_stat_config_metric_keys` TEXT DEFAULT NULL COMMENT '指标键集合(英文逗号分隔)',
  `pay_stat_config_window_type` VARCHAR(32) NOT NULL DEFAULT 'TODAY' COMMENT '统计窗口:TODAY/LAST_7_DAYS/ALL',
  `pay_stat_config_interval_seconds` INT NOT NULL DEFAULT 60 COMMENT '重算周期(秒)',
  `pay_stat_config_enabled` TINYINT NOT NULL DEFAULT 1 COMMENT '启用状态:0停用 1启用',
  `pay_stat_config_remark` VARCHAR(255) DEFAULT NULL COMMENT '备注',
  `pay_stat_config_created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `pay_stat_config_updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY `uk_pay_stat_config_menu_key` (`pay_stat_config_menu_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='支付统计时间轮配置表';

INSERT IGNORE INTO `pay_stat_config`
  (`pay_stat_config_menu_key`, `pay_stat_config_metric_keys`, `pay_stat_config_window_type`, `pay_stat_config_interval_seconds`, `pay_stat_config_enabled`, `pay_stat_config_remark`)
VALUES
  ('payment-orders', 'orderTotal,paidCount,paidAmount,pendingCount,refundedAmount,closedCount', 'TODAY', 60, 1, '支付订单顶部摘要'),
  ('transactions', 'transactionTotal,successCount,failedCount,processingCount,amountTotal', 'TODAY', 60, 1, '交易流水顶部摘要'),
  ('refunds', 'refundTotal,refundedCount,processingCount,failedCount,refundedAmount', 'TODAY', 60, 1, '退款单顶部摘要'),
  ('withdrawals', 'withdrawTotal,pendingCount,approvedCount,rejectedCount,amountTotal', 'TODAY', 60, 1, '提现审批顶部摘要'),
  ('wallet-logs', 'logTotal,incomeCount,outcomeCount,incomeAmount,outcomeAmount', 'TODAY', 60, 1, '钱包流水顶部摘要'),
  ('wallet-orders', 'orderTotal,successCount,processingCount,failedCount,amountTotal', 'TODAY', 60, 1, '钱包订单顶部摘要'),
  ('wallet-accounts', 'accountTotal,normalCount,frozenCount,balanceTotal,frozenAmount', 'TODAY', 60, 1, '钱包账户顶部摘要'),
  ('products', 'productTotal,enabledCount,disabledCount', 'TODAY', 60, 1, '商品管理顶部摘要'),
  ('reconciliation', 'statementTotal,matchedCount,diffCount,failedCount,diffAmount', 'TODAY', 60, 1, '对账单顶部摘要'),
  ('coupons', 'couponTotal,unusedCount,usedCount,expiredCount,discountAmount', 'TODAY', 60, 1, '优惠券顶部摘要'),
  ('profit-sharing', 'sharingTotal,succeededCount,processingCount,failedCount,sharingAmount', 'TODAY', 60, 1, '分账单顶部摘要'),
  ('merchant', 'merchantTotal,activeCount,pendingCount,inactiveCount,configuredCount', 'TODAY', 60, 1, '商户顶部摘要');
