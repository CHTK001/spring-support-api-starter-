-- ============================================================================
-- V1.1 邮件 / 短信发送收口到账号管理（存量库补丁，幂等可重复执行）
--
-- 背景：配置管理的 smtp / sms 分组不再手填凭据，改为「选择账号管理里的
-- EMAIL / SMS 账号」（smtp.accountId / sms.accountId）。V1.0 种子已就地
-- 置旧行停用，但存量库不会重跑 V1.0，因此这里做同样的两步：
--   1) 旧 smtp.* / sms.* 凭据行 status=0 停用（值不删，可回溯）；
--   2) 幂等补齐 smtp.accountId / sms.accountId 两行（唯一键
--      (sys_setting_name, sys_setting_group)，INSERT IGNORE 防重）。
-- ============================================================================

UPDATE `sys_setting` SET `sys_setting_status` = 0
 WHERE `sys_setting_group` = 'smtp' AND `sys_setting_name` IN ('host', 'port', 'from', 'username', 'password', 'auth', 'starttls', 'sslEnable', 'imapHost', 'imapPort');

UPDATE `sys_setting` SET `sys_setting_status` = 0
 WHERE `sys_setting_group` = 'sms' AND `sys_setting_name` IN ('appType', 'appId', 'appSecret', 'appSign');

INSERT IGNORE INTO `sys_setting` (`sys_setting_name`, `sys_setting_code`, `sys_setting_value`, `sys_setting_value_type`, `sys_setting_group`, `sys_setting_status`, `sys_setting_sort`, `sys_setting_collect`, `sys_setting_in_system`, `sys_setting_app_inner`, `sys_setting_admin`, `sys_setting_version`, `sys_setting_config`, `sys_setting_remark`, `create_name`, `create_by`, `create_time`, `update_time`, `update_name`, `update_by`) VALUES ('accountId', 'smtp.accountId', '', 'String', 'smtp', 1, 0, 0, 1, 1, 0, 1, NULL, '邮件账号（来自账号管理的 EMAIL 账号）', 'sa', 1, NOW(), NOW(), 'sa', 1);

INSERT IGNORE INTO `sys_setting` (`sys_setting_name`, `sys_setting_code`, `sys_setting_value`, `sys_setting_value_type`, `sys_setting_group`, `sys_setting_status`, `sys_setting_sort`, `sys_setting_collect`, `sys_setting_in_system`, `sys_setting_app_inner`, `sys_setting_admin`, `sys_setting_version`, `sys_setting_config`, `sys_setting_remark`, `create_name`, `create_by`, `create_time`, `update_time`, `update_name`, `update_by`) VALUES ('accountId', 'sms.accountId', '', 'String', 'sms', 1, 0, 0, 1, 1, 0, 1, NULL, '短信账号（来自账号管理的 SMS 账号）', 'sa', 1, NOW(), NOW(), 'sa', 1);