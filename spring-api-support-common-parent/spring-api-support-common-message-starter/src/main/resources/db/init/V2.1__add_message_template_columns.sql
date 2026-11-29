-- 消息模板结构由 message 管理；补齐此前 20 列版本缺少的三个可空字段。
-- 不转换模板类型、不搬运模板数据，也不触及 account 的渠道模板表。
ALTER TABLE `sys_message_template` ADD COLUMN IF NOT EXISTS `sys_message_channel` varchar(64) NULL DEFAULT NULL COMMENT '消息渠道';
ALTER TABLE `sys_message_template` ADD COLUMN IF NOT EXISTS `sys_message_external_code` varchar(255) NULL DEFAULT NULL COMMENT '外部渠道模板编码';
ALTER TABLE `sys_message_template` ADD COLUMN IF NOT EXISTS `sys_message_param_schema` varchar(255) NULL DEFAULT NULL COMMENT '参数结构定义(JSON Schema)';
