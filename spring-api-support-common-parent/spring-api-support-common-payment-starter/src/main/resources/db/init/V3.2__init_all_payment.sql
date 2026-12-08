-- 支付 · 库存出入库记录（V3.2）
CREATE TABLE IF NOT EXISTS `pay_product_stock_log` (
  `pay_product_stock_log_id` BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '记录ID',
  `pay_product_stock_log_product_id` BIGINT NOT NULL COMMENT '商品ID',
  `pay_product_stock_log_change_type` VARCHAR(16) NOT NULL COMMENT '类型 IN/OUT/SET',
  `pay_product_stock_log_delta` DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '增减量',
  `pay_product_stock_log_before` DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '变更前数量',
  `pay_product_stock_log_after` DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '变更后数量',
  `pay_product_stock_log_reason` VARCHAR(255) DEFAULT NULL COMMENT '原因',
  `pay_product_stock_log_operator` VARCHAR(128) DEFAULT NULL COMMENT '操作人',
  `pay_product_stock_log_created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  KEY `idx_pay_product_stock_log_product` (`pay_product_stock_log_product_id`),
  KEY `idx_pay_product_stock_log_created` (`pay_product_stock_log_created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品出入库记录';
