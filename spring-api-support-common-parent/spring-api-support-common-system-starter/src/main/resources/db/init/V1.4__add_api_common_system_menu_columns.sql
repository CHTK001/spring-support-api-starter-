-- 菜单表由 common-system 管理。INIT 负责新建，ADD 在同步结构阶段补齐存量表。
-- 仅补缺失列；已经存在的列及菜单数据保持原状。
-- MySQL 的 IF NOT EXISTS 由 MysqlScriptConverter 展开为元数据守卫动态 SQL。
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_remind` INT NULL DEFAULT 0 COMMENT '是否脱离菜单控制 - 0:作为菜单处理, 1:只注册路由不作菜单';
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_position` varchar(20) NOT NULL DEFAULT 'standard' COMMENT '菜单位置 - standard:标准(侧边栏) top:顶部(顶栏按钮, 强制 remind=1)';
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_show_type` varchar(20) NOT NULL DEFAULT 'ALWAYS' COMMENT '动态显示条件类型: ALWAYS/CLASS/SPEL/SWITCH/PROPERTY/ENDPOINT';
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_show_value` varchar(500) NULL DEFAULT NULL COMMENT '条件值: 类全名/SpEL表达式/配置键/Actuator端点标识';
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_show_switch` INT NULL DEFAULT 1 COMMENT '开关型条件放行值: 0否 1是';
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_show_key` varchar(255) NULL DEFAULT NULL COMMENT '开关型条件联动的功能键(sys_firewall_config type=FEATURE 的 biz_key)';
