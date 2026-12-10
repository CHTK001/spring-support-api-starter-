-- 支付 · 全局配置新增支付宝接入参数（V3.4）
-- 存量库补列：支付宝平台默认参数（渠道未填时回落），应用私钥以密文存储
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_alipay_app_id'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_alipay_app_id` VARCHAR(64) DEFAULT NULL COMMENT ''支付宝应用APPID''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_alipay_private_key'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_alipay_private_key` VARCHAR(4096) DEFAULT NULL COMMENT ''支付宝应用私钥(密文)''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_alipay_public_key'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_alipay_public_key` VARCHAR(4096) DEFAULT NULL COMMENT ''支付宝公钥''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_alipay_sandbox'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_alipay_sandbox` TINYINT DEFAULT 0 COMMENT ''是否沙箱网关(0否 1是)''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_alipay_server_url'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_alipay_server_url` VARCHAR(255) DEFAULT NULL COMMENT ''支付宝网关地址(留空按沙箱开关解析)''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_alipay_sign_type'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_alipay_sign_type` VARCHAR(16) DEFAULT NULL COMMENT ''签名类型''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_alipay_charset'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_alipay_charset` VARCHAR(16) DEFAULT NULL COMMENT ''字符集''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_alipay_format'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_alipay_format` VARCHAR(16) DEFAULT NULL COMMENT ''报文格式''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_alipay_connect_timeout'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_alipay_connect_timeout` INT DEFAULT NULL COMMENT ''连接超时毫秒''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_alipay_read_timeout'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_alipay_read_timeout` INT DEFAULT NULL COMMENT ''读取超时毫秒''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'pay_global_config'
    AND COLUMN_NAME = 'pay_global_config_alipay_keep_alive_duration'
);
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE `pay_global_config` ADD COLUMN `pay_global_config_alipay_keep_alive_duration` BIGINT DEFAULT NULL COMMENT ''连接保活毫秒(上限60000)''',
  'SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
