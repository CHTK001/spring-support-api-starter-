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
