-- =====================================================================
-- V1.0__initdata_all_api_common_system.sql - spring-api-support-common-system-starter 全量种子
-- 通道: INITDATA 虚拟线程异步；全部幂等（INSERT IGNORE / WHERE NOT EXISTS / 带 WHERE 的 UPDATE）。
-- 版本递进原因: 合并 V1.1__initdata_monitor_endpoint_condition.sql 的
--   监控大盘菜单显示条件 UPDATE（带 WHERE，幂等）后同步递进版本号；
--   FlywayLike 按「文件名 + 版本」记账，无成功记录即执行。
-- 口径: 本文件只含幂等 DML 与注释，不含任何 DDL；
--   旧版末尾对三张 firewall 遗留表的销毁语句已移除（DDL 不允许出现在
--   initdata，遗留空表由 init 的 CREATE TABLE 保留，不影响唯一策略来源 sys_firewall_config）。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 来源: 用户域种子自 spring-api-support-system-starter 下沉
-- 建表与账号种子必须随 SysUser/SysRole/SysDept 的代码一起归口，
-- 否则嵌入本模块的宿主（如采集调度平台）没有可登录账号。
-- 账号: sa / admin / ops，口令 admin123，摘要算法 md5(明文 + salt) 见 PasswordUtils。
-- 部署时必须改密。
-- ---------------------------------------------------------------------

INSERT IGNORE INTO `sys_dept` (`sys_dept_id`, `sys_dept_name`, `sys_dept_pid`, `sys_dept_tree_id`, `sys_dept_code`, `sys_dept_sort`, `sys_dept_status`) VALUES
(1, '总部', 0, '0,1', 'ROOT', 1, 0);

INSERT IGNORE INTO `sys_role` (`sys_role_id`, `sys_role_name`, `sys_role_code`, `sys_role_in_system`, `sys_role_status`, `sys_role_sort`, `sys_role_remark`, `sys_role_hidden`) VALUES
(1, '超级管理员', 'SUPER_ADMIN', 1, 1, 1, '系统超级管理员，拥有所有权限', 0),
(2, '管理员', 'ADMIN', 1, 1, 2, '系统管理员', 0),
(3, '运维', 'OPS', 1, 1, 3, '运维人员', 0),
(4, '普通用户', 'USER', 0, 1, 4, '普通用户', 0),
(5, '部门负责人', 'DEPT_LEADER', 1, 1, 5, '负责部门及子部门账号管理', 0),
(6, '游客', 'GUEST', 1, 1, 6, '游客账号', 0);

INSERT IGNORE INTO `sys_user` (`sys_user_id`, `sys_user_username`, `sys_user_nickname`, `sys_user_password`, `sys_user_salt`, `sys_user_delete`, `sys_user_status`, `sys_user_in_system`, `sys_dept_id`) VALUES
(1, 'sa', '超级管理员', 'c466f189d277fc0e6702ec3fe5ea18d7', '123456', 0, 1, 1, 1),
(2, 'admin', '管理员', 'c466f189d277fc0e6702ec3fe5ea18d7', '123456', 0, 1, 1, 1),
(3, 'ops', '运维', 'c466f189d277fc0e6702ec3fe5ea18d7', '123456', 0, 1, 1, 1);

INSERT IGNORE INTO `sys_user_role` (`sys_user_role_id`, `sys_user_id`, `sys_role_id`) VALUES
(1, 1, 1),
(2, 2, 2),
(3, 3, 3);

-- ---------------------------------------------------------------------
-- 策略配置归一：sys_firewall_ip_blackwhite / sys_firewall_rate_limit_rule / sys_firewall_account_blackwhite
--               → sys_firewall_config（统一策略配置表，一行 = 一条配置）
--
-- 三张旧表由 sys_firewall_config 取代，数据按 type 判别列归位：
--   sys_firewall_ip_blackwhite      → type='IP'         biz_key=sys_ip_ip
--   sys_firewall_rate_limit_rule    → type='RATE_LIMIT' biz_key=target, dimension=dimension
--   sys_firewall_account_blackwhite → type='ACCOUNT'    biz_key=account
--
-- 【语义归一，务必注意】IP 表与账号表的取值方向是相反的，不能直接搬：
--   IP     : sys_ip_type   0=白名单 1=黑名单   → list_type 2=白名单 1=黑名单
--            sys_ip_status 0=启用   1=禁用     → status   1=启用   0=禁用
--   ACCOUNT: type          1=黑名单 2=白名单   → list_type 同向，直搬
--            status        1=启用   0=禁用     → status   同向，直搬
-- 漏掉这一步会让黑白名单与启停状态整体反转，且不报错。
--
-- 说明：
-- 1) 迁移与建表分属 init / initdata 两个 Flyway 通道，init 仍会建这三张空表，
--    以保证下面的 INSERT..SELECT 在全新库中也不会因表不存在而报错。
-- 2) 旧版在本文件末尾 DROP 这三张遗留表；按「initdata 禁止 DDL」的口径，
--    DROP 已移除，遗留空表保留，sys_firewall_config 是唯一的策略配置来源。
-- 3) 开发期数据库截断重建，本段等价于「一次性搬迁」；不需要、也不应为此
--    新增 V1.x 增量脚本。改表结构一律改 V1.2__init_all 的 CREATE TABLE。
-- ---------------------------------------------------------------------

-- IP 黑白名单 → type='IP'（type/status 需反向归一）
INSERT IGNORE INTO `sys_firewall_config`
(`type`, `dimension`, `list_type`, `biz_key`, `status`, `sort`, `remark`, `create_name`, `create_by`, `create_time`, `update_name`, `update_by`, `update_time`)
SELECT 'IP', '',
       CASE WHEN `sys_ip_type` = 1 THEN 1 ELSE 2 END,
       `sys_ip_ip`,
       CASE WHEN `sys_ip_status` = 0 THEN 1 ELSE 0 END,
       0, `sys_ip_remark`,
       `create_name`, `create_by`, `create_time`, `update_name`, `update_by`, `update_time`
FROM `sys_firewall_ip_blackwhite`
WHERE `sys_ip_ip` IS NOT NULL;

-- 限流规则 → type='RATE_LIMIT'
INSERT IGNORE INTO `sys_firewall_config`
(`type`, `dimension`, `list_type`, `biz_key`, `status`, `qps`, `burst_size`, `sort`, `remark`, `create_name`, `create_by`, `create_time`, `update_name`, `update_by`, `update_time`)
SELECT 'RATE_LIMIT', `dimension`, 0, `target`, COALESCE(`enabled`, 1), `qps`, `burst_size`, 0, `remark`,
       `create_name`, `create_by`, `create_time`, `update_name`, `update_by`, `update_time`
FROM `sys_firewall_rate_limit_rule`
WHERE `target` IS NOT NULL;

-- 账号黑白名单 → type='ACCOUNT'（type/status 与目标列同向，直搬）
INSERT IGNORE INTO `sys_firewall_config`
(`type`, `dimension`, `list_type`, `biz_key`, `status`, `sort`, `remark`, `create_name`, `create_by`, `create_time`, `update_name`, `update_by`, `update_time`)
SELECT 'ACCOUNT', '', COALESCE(`type`, 1), `account`, COALESCE(`status`, 1), 0, `remark`,
       `create_name`, `create_by`, `create_time`, `update_name`, `update_by`, `update_time`
FROM `sys_firewall_account_blackwhite`
WHERE `account` IS NOT NULL;

-- 数据搬运完成；sys_firewall_config 是唯一的策略配置来源。
-- （旧版在此处 DROP 三张遗留表，按 initdata 禁止 DDL 口径已移除。）

-- ---------------------------------------------------------------------
-- 监控大盘（sys_menu_id = 103，system/monitor/server/index）改为
-- 「Actuator 端点已装配才显示」（合并自 V1.1__initdata_monitor_endpoint_condition.sql）：
--   sys_menu_show_type  = ENDPOINT
--   sys_menu_show_value = health（Spring Boot Actuator 的 HealthEndpoint Bean）
--
-- 宿主未引入 actuator 依赖（或 health 端点被显式关闭）时，该菜单从用户
-- 菜单树里隐藏；判定逻辑见本模块 MenuVisibilityEvaluator#visibleByEndpoint
-- （按端点 Bean 名探测并缓存）。
-- Redis监控 / 缓存监控 / 策略任务不依赖 actuator，保持 ALWAYS。
--
-- 放置说明：菜单域（SysMenuController/Service/MenuVisibilityEvaluator）
-- 在 common-system-starter，且本模块在 monitor/system 等宿主的 classpath 上，
-- 迁移放在这里才能被所有宿主的迁移器扫到。
-- 幂等：带 WHERE 的 UPDATE，重复执行结果不变。
-- 对应的列定义（sys_menu_show_type / sys_menu_show_value）已内联进
-- V1.5__init_all_api_common_system.sql 的 CREATE TABLE sys_menu。
-- ---------------------------------------------------------------------

UPDATE sys_menu
SET sys_menu_show_type  = 'ENDPOINT',
    sys_menu_show_value = 'health'
WHERE sys_menu_id = 103;

-- ============================================================
-- V6.3 壁纸目录种子数据（内置 6 套）
--
-- 全部是 CSS 渐变 / 图案，不依赖图片资源：
-- 一套位图壁纸动辄数 MB，塞进发行包不划算；渐变的任意分辨率都不糊，
-- 也方便部署侧后续在库里换成照片（kind 改 image、填 url 即可）。
--
-- 幂等：按 code 判重，重复执行不会插入第二份。
-- 与前端 builtinWallpapers.ts 的兜底清单保持一致。
-- ============================================================

INSERT IGNORE INTO `sys_wallpaper` (`sys_wallpaper_code`, `sys_wallpaper_name`, `sys_wallpaper_group`, `sys_wallpaper_kind`, `sys_wallpaper_css`, `sys_wallpaper_css_dark`, `sys_wallpaper_tile`, `sys_wallpaper_opacity`, `sys_wallpaper_blur`, `sys_wallpaper_dim`, `sys_wallpaper_sort`, `sys_wallpaper_status`)
SELECT 'paper', '素纸', '素雅', 'css', 'repeating-linear-gradient(0deg, rgba(120,96,64,0.045) 0 1px, transparent 1px 28px), linear-gradient(180deg, #fbf8f2 0%, #f3ede1 100%)', 'repeating-linear-gradient(0deg, rgba(255,255,255,0.05) 0 1px, transparent 1px 28px), linear-gradient(180deg, #1b1a18 0%, #121110 100%)', 'none', 1.00, 0, 0.00, 10, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_wallpaper` WHERE `sys_wallpaper_code` = 'paper');

INSERT IGNORE INTO `sys_wallpaper` (`sys_wallpaper_code`, `sys_wallpaper_name`, `sys_wallpaper_group`, `sys_wallpaper_kind`, `sys_wallpaper_css`, `sys_wallpaper_css_dark`, `sys_wallpaper_tile`, `sys_wallpaper_opacity`, `sys_wallpaper_blur`, `sys_wallpaper_dim`, `sys_wallpaper_sort`, `sys_wallpaper_status`)
SELECT 'bamboo', '青竹', '雅致', 'css', 'repeating-linear-gradient(94deg, rgba(74,124,89,0.10) 0 2px, transparent 2px 46px), radial-gradient(120% 90% at 12% 0%, #eaf4ea 0%, #dcecdf 45%, #cfe4d5 100%)', 'repeating-linear-gradient(94deg, rgba(140,200,160,0.10) 0 2px, transparent 2px 46px), radial-gradient(120% 90% at 12% 0%, #10201a 0%, #0c1712 55%, #091210 100%)', 'none', 1.00, 0, 0.00, 20, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_wallpaper` WHERE `sys_wallpaper_code` = 'bamboo');

INSERT IGNORE INTO `sys_wallpaper` (`sys_wallpaper_code`, `sys_wallpaper_name`, `sys_wallpaper_group`, `sys_wallpaper_kind`, `sys_wallpaper_css`, `sys_wallpaper_css_dark`, `sys_wallpaper_tile`, `sys_wallpaper_opacity`, `sys_wallpaper_blur`, `sys_wallpaper_dim`, `sys_wallpaper_sort`, `sys_wallpaper_status`)
SELECT 'distant-hills', '远山', '雅致', 'css', 'radial-gradient(120% 62% at 18% 100%, rgba(109,93,252,0.16) 0%, transparent 62%), radial-gradient(90% 50% at 82% 100%, rgba(47,191,113,0.14) 0%, transparent 60%), linear-gradient(180deg, #f6f7fb 0%, #eef1f8 60%, #e7ebf6 100%)', 'radial-gradient(120% 62% at 18% 100%, rgba(125,109,255,0.20) 0%, transparent 62%), radial-gradient(90% 50% at 82% 100%, rgba(47,191,113,0.16) 0%, transparent 60%), linear-gradient(180deg, #14151f 0%, #101119 60%, #0c0d14 100%)', 'none', 1.00, 0, 0.00, 30, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_wallpaper` WHERE `sys_wallpaper_code` = 'distant-hills');

INSERT IGNORE INTO `sys_wallpaper` (`sys_wallpaper_code`, `sys_wallpaper_name`, `sys_wallpaper_group`, `sys_wallpaper_kind`, `sys_wallpaper_css`, `sys_wallpaper_css_dark`, `sys_wallpaper_tile`, `sys_wallpaper_opacity`, `sys_wallpaper_blur`, `sys_wallpaper_dim`, `sys_wallpaper_sort`, `sys_wallpaper_status`)
SELECT 'ink', '墨痕', '雅致', 'css', 'radial-gradient(42% 34% at 24% 18%, rgba(31,36,48,0.10) 0%, transparent 70%), radial-gradient(38% 30% at 78% 76%, rgba(31,36,48,0.08) 0%, transparent 70%), linear-gradient(160deg, #f7f7f9 0%, #eceef3 100%)', 'radial-gradient(42% 34% at 24% 18%, rgba(255,255,255,0.06) 0%, transparent 70%), radial-gradient(38% 30% at 78% 76%, rgba(255,255,255,0.05) 0%, transparent 70%), linear-gradient(160deg, #1a1b22 0%, #111219 100%)', 'none', 1.00, 0, 0.00, 40, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_wallpaper` WHERE `sys_wallpaper_code` = 'ink');

INSERT IGNORE INTO `sys_wallpaper` (`sys_wallpaper_code`, `sys_wallpaper_name`, `sys_wallpaper_group`, `sys_wallpaper_kind`, `sys_wallpaper_css`, `sys_wallpaper_css_dark`, `sys_wallpaper_tile`, `sys_wallpaper_opacity`, `sys_wallpaper_blur`, `sys_wallpaper_dim`, `sys_wallpaper_sort`, `sys_wallpaper_status`)
SELECT 'warm-dusk', '暖霞', '暖色', 'css', 'radial-gradient(90% 70% at 80% 0%, rgba(245,165,36,0.20) 0%, transparent 60%), radial-gradient(80% 60% at 10% 10%, rgba(240,74,93,0.14) 0%, transparent 58%), linear-gradient(180deg, #fdf7f2 0%, #f7eef0 100%)', 'radial-gradient(90% 70% at 80% 0%, rgba(245,165,36,0.16) 0%, transparent 60%), radial-gradient(80% 60% at 10% 10%, rgba(240,74,93,0.12) 0%, transparent 58%), linear-gradient(180deg, #1f1913 0%, #161014 100%)', 'none', 1.00, 0, 0.00, 50, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_wallpaper` WHERE `sys_wallpaper_code` = 'warm-dusk');

INSERT IGNORE INTO `sys_wallpaper` (`sys_wallpaper_code`, `sys_wallpaper_name`, `sys_wallpaper_group`, `sys_wallpaper_kind`, `sys_wallpaper_css`, `sys_wallpaper_css_dark`, `sys_wallpaper_tile`, `sys_wallpaper_opacity`, `sys_wallpaper_blur`, `sys_wallpaper_dim`, `sys_wallpaper_sort`, `sys_wallpaper_status`)
SELECT 'starry', '星野', '夜色', 'css', 'radial-gradient(circle at 22% 28%, rgba(255,255,255,0.92) 0 1.2px, transparent 1.8px), radial-gradient(circle at 68% 62%, rgba(255,255,255,0.70) 0 1px, transparent 1.6px), radial-gradient(120% 90% at 50% 0%, #2b3a5e 0%, #182238 60%, #0b0f1a 100%)', 'radial-gradient(circle at 22% 28%, rgba(255,255,255,0.92) 0 1.2px, transparent 1.8px), radial-gradient(circle at 68% 62%, rgba(255,255,255,0.70) 0 1px, transparent 1.6px), radial-gradient(120% 90% at 50% 0%, #1a2440 0%, #0e1526 60%, #070a12 100%)', 'none', 0.95, 0, 0.25, 60, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_wallpaper` WHERE `sys_wallpaper_code` = 'starry');

-- ---------------------------------------------------------------------
-- 在线图片壁纸（需要联网）
-- 前端会监听网络状态：离线时这两条在面板里隐藏、图层暂时撤下，联网后自动恢复。
-- 用 Unsplash 固定图片 id，避免每次加载随机换图。
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `sys_wallpaper` (`sys_wallpaper_code`, `sys_wallpaper_name`, `sys_wallpaper_group`, `sys_wallpaper_kind`, `sys_wallpaper_css`, `sys_wallpaper_css_dark`, `sys_wallpaper_url`, `sys_wallpaper_tile`, `sys_wallpaper_opacity`, `sys_wallpaper_blur`, `sys_wallpaper_dim`, `sys_wallpaper_sort`, `sys_wallpaper_status`)
SELECT 'online-lake', '远山湖', '在线', 'image', NULL, NULL, 'https://images.unsplash.com/photo-1501785888041-af3ef285b470?w=1920&q=80&auto=format&fit=crop', 'cover', 1.00, 0, 0.15, 70, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_wallpaper` WHERE `sys_wallpaper_code` = 'online-lake');

INSERT IGNORE INTO `sys_wallpaper` (`sys_wallpaper_code`, `sys_wallpaper_name`, `sys_wallpaper_group`, `sys_wallpaper_kind`, `sys_wallpaper_css`, `sys_wallpaper_css_dark`, `sys_wallpaper_url`, `sys_wallpaper_tile`, `sys_wallpaper_opacity`, `sys_wallpaper_blur`, `sys_wallpaper_dim`, `sys_wallpaper_sort`, `sys_wallpaper_status`)
SELECT 'online-forest', '雾林', '在线', 'image', NULL, NULL, 'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?w=1920&q=80&auto=format&fit=crop', 'cover', 1.00, 0, 0.15, 80, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_wallpaper` WHERE `sys_wallpaper_code` = 'online-forest');

INSERT IGNORE INTO `sys_wallpaper` (`sys_wallpaper_code`, `sys_wallpaper_name`, `sys_wallpaper_group`, `sys_wallpaper_kind`, `sys_wallpaper_css`, `sys_wallpaper_css_dark`, `sys_wallpaper_url`, `sys_wallpaper_tile`, `sys_wallpaper_opacity`, `sys_wallpaper_blur`, `sys_wallpaper_dim`, `sys_wallpaper_sort`, `sys_wallpaper_status`)
SELECT 'online-snow', '雪峰', '在线', 'image', NULL, NULL, 'https://images.unsplash.com/photo-1464822759023-fed622ff2c3b?w=1920&q=80&auto=format&fit=crop', 'cover', 1.00, 0, 0.15, 90, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_wallpaper` WHERE `sys_wallpaper_code` = 'online-snow');

-- ---------------------------------------------------------------------
-- 饰品：头像挂件（字符）+ 昵称牌（CSS 背景）
-- 只放「不依赖图片资源」的种子，部署后即可佩戴；后续限定款再补 image。
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-star', '星芒', 'avatar', 'glyph', '★', NULL, '#f59e0b', 10, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-star');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-sakura', '樱瓣', 'avatar', 'glyph', '❀', NULL, '#f472b6', 20, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-sakura');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-spark', '星辉', 'avatar', 'glyph', '✦', NULL, '#38bdf8', 30, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-spark');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-moon', '月华', 'avatar', 'glyph', '☾', NULL, '#818cf8', 40, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-moon');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'plate-gold', '鎏金', 'nameplate', 'css', NULL, 'linear-gradient(135deg, rgba(245,158,11,0.30), rgba(245,158,11,0.08))', NULL, 110, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'plate-gold');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'plate-ocean', '海盐', 'nameplate', 'css', NULL, 'linear-gradient(135deg, rgba(56,189,248,0.28), rgba(56,189,248,0.06))', NULL, 120, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'plate-ocean');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'plate-rose', '玫瑰', 'nameplate', 'css', NULL, 'linear-gradient(135deg, rgba(244,114,182,0.28), rgba(244,114,182,0.06))', NULL, 130, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'plate-rose');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'plate-ink', '墨玉', 'nameplate', 'css', NULL, 'linear-gradient(135deg, rgba(148,163,184,0.30), rgba(148,163,184,0.06))', NULL, 140, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'plate-ink');

-- 限定款与动效示例：王冠需领取，初雪/极光带动效（前端在 prefers-reduced-motion 下自动静止）
INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-crown', '王冠', 'avatar', 'image', NULL, '/assets/ornaments/crown.svg', NULL, '#f59e0b', 'limited', 'glow', NULL, 50, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-crown');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-snow', '初雪', 'avatar', 'image', NULL, '/assets/ornaments/snow.svg', NULL, '#38bdf8', 'default', 'spin', NULL, 60, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-snow');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'plate-aurora', '极光', 'nameplate', 'css', NULL, NULL, 'linear-gradient(135deg, rgba(129,140,248,0.30), rgba(56,189,248,0.10))', NULL, 'default', 'none', NULL, 150, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'plate-aurora');

-- >>>>>>> 由 V1.4 init 迁入：V1.2.1 的 6 款 APNG 动效头像挂件（幂等 NOT EXISTS） <<<<<<<

-- =====================================================
-- V1.2.1 饰品字典增量：6 款 APNG 动效头像挂件
--
-- 背景：V1.2 的 sys_ornament 种子只含字符挂件与昵称牌；
--       本批为生成器新产的 APNG 动效挂件（蝶影/音弦/炽焰/星核/四叶/灵珠）。
-- 素材：public/assets/ornaments/orn-*.apng（96×96、8 帧、索引色，实心无孔；
--       由 vue-support apps/vue-support-monitor-starter 的
--       scripts/build-avatar-frames.mjs 生成，与头像框同一生成器）。
-- 幂等：WHERE NOT EXISTS，与 V1.2 / 租户库初始化重复执行均安全。
-- 口径：acquire=default 人人可戴；effect=none（APNG 自带动效，
--       前端不再叠加 CSS 动效，reduced-motion 下浏览器自动停帧）。
-- =====================================================

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-butterfly', '蝶影', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-butterfly.apng', NULL, '#f9a8d4', 'default', 'none', NULL, 70, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-butterfly');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-note', '音弦', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-note.apng', NULL, '#38bdf8', 'default', 'none', NULL, 80, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-note');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-flame', '炽焰', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-flame.apng', NULL, '#fb923c', 'default', 'none', NULL, 90, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-flame');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-starburst', '星核', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-star.apng', NULL, '#facc15', 'default', 'none', NULL, 100, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-starburst');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-clover', '四叶', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-clover.apng', NULL, '#4ade80', 'default', 'none', NULL, 105, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-clover');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-orb', '灵珠', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-orb.apng', NULL, '#a78bfa', 'default', 'none', NULL, 110, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-orb');

