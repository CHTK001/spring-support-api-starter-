-- 支付 · 提现全局配置（V4.0）
-- 全局配置新增提现模式与全局限额；商户限额未配置时以全局值兜底
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_withdraw_mode'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_withdraw_mode` VARCHAR(16) DEFAULT ''BOTH'' COMMENT ''提现模式：CUSTOM-仅自定义额度 FULL-仅全额提现 BOTH-两者都可''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_withdraw_single_limit'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_withdraw_single_limit` DECIMAL(12,2) DEFAULT 50.00 COMMENT ''全局单笔提现上限（商户未配置限额时兜底）''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_withdraw_daily_limit'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_withdraw_daily_limit` DECIMAL(12,2) DEFAULT 200.00 COMMENT ''全局日累计提现上限（商户未配置限额时兜底）''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
