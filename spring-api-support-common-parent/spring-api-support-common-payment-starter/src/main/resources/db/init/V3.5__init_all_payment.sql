-- 支付 · 统一预支付（V3.5）
-- 订单新增预付/已消费金额；全局配置新增预支付开关与剩余阈值（默认 20%）
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pay_order'
    AND COLUMN_NAME = 'pay_order_prepay_amount'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_order` ADD COLUMN `pay_order_prepay_amount` DECIMAL(18,2) DEFAULT 0 COMMENT ''预存金额''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pay_order'
    AND COLUMN_NAME = 'pay_order_consumed_amount'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_order` ADD COLUMN `pay_order_consumed_amount` DECIMAL(18,2) DEFAULT 0 COMMENT ''已消费金额''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_prepay_enabled'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_prepay_enabled` TINYINT DEFAULT 0 COMMENT ''预支付统一流水线开关''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_prepay_remain_threshold'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_prepay_remain_threshold` DECIMAL(5,4) DEFAULT 0.2000 COMMENT ''预支付剩余阈值(低于该比例结束并退还剩余)''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
