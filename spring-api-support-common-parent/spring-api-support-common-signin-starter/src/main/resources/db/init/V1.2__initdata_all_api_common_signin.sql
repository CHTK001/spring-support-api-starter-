-- =====================================================================
-- V1.2__initdata_all_api_common_signin.sql
-- 模块 signin｜两文件制：init=表结构 / initdata=种子数据（2026-12-17 合并）
-- 合并来源（版本升序）：V1.0__initdata_all_api_common_signin.sql, V1.1__initdata_all_api_common_signin.sql
-- 幂等要求：CREATE TABLE IF NOT EXISTS / ADD COLUMN IF NOT EXISTS / information_schema 守卫 / INSERT IGNORE
-- =====================================================================
-- ---- 以下内容来自 V1.0__initdata_all_api_common_signin.sql ----
-- =====================================================================
-- V1.0__initdata_all_api_common_signin.sql - spring-api-support-common-signin-starter 全量种子（合并自 initdata 文件 + init 内嵌种子）
-- 通道: INITDATA 虚拟线程异步；全部幂等（INSERT IGNORE / WHERE NOT EXISTS）。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 来源: V1.0__initdata_signin.sql
-- ---------------------------------------------------------------------
-- 默认积分规则
INSERT IGNORE INTO `sign_in_points_rule` (`type`, `points`, `description`, `status`) VALUES
('DAILY_SIGN', 10, '每日签到基础积分', 1),
('STREAK_BONUS_3', 5, '连续签到3天额外奖励', 1),
('STREAK_BONUS_7', 10, '连续签到7天额外奖励', 1),
('STREAK_BONUS_30', 50, '连续签到30天额外奖励', 1);

-- ---- 以下内容来自 V1.1__initdata_all_api_common_signin.sql ----
-- =====================================================================
-- V1.1__initdata_all_api_common_signin.sql - 签到经验等级默认种子
-- 通道: INITDATA 异步；INSERT IGNORE 保证存量库不覆盖管理员已修改配置。
-- =====================================================================

-- 默认经验开关：1=开启
INSERT IGNORE INTO `sign_in_level_config` (`config_key`, `config_value`) VALUES
('XP_ENABLED', '1');

-- 默认等级梯子：XP 直接用累计签到积分
INSERT IGNORE INTO `sign_in_level_rule` (`level_no`, `xp_threshold`, `title`, `status`) VALUES
(1, 0, '初来乍到', 1),
(2, 50, '常来常往', 1),
(3, 150, '熟客', 1),
(4, 400, '老友', 1),
(5, 800, '知己', 1),
(6, 1500, '铁杆', 1);

