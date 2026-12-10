-- 支付 · 全局配置新增金额明文开关（V3.3）
-- 存量库补列：金额是否始终明文展示（0 脱敏 / 1 明文），默认 0 与前端默认一致
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_amount_always_visible'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_amount_always_visible` TINYINT DEFAULT 0 COMMENT ''金额是否始终明文展示(0脱敏 1明文)''',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
