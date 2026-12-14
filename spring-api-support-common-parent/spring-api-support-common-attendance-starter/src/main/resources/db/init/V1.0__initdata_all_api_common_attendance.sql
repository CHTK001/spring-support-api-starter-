-- =====================================================================
-- V1.0__initdata_all_api_common_attendance.sql - 打卡默认规则种子
-- 通道: INITDATA 虚拟线程异步；全部幂等（INSERT IGNORE / WHERE NOT EXISTS）。
-- =====================================================================

-- 默认规则：每日两次（上班/下班），区域关闭，节假日跳过，按排班自动生成
INSERT IGNORE INTO `att_rule`
(`id`, `rule_name`, `checkin_count`, `window1_start`, `window1_end`, `window2_start`, `window2_end`,
 `window3_start`, `window3_end`, `window4_start`, `window4_end`,
 `location_enabled`, `center_lat`, `center_lng`, `radius_meters`, `skip_holiday`, `auto_schedule`, `status`)
VALUES
(1, '默认两次打卡', 2, '07:30', '09:30', '17:00', '19:00', NULL, NULL, NULL, NULL, 0, NULL, NULL, NULL, 1, 1, 1);

-- 四次打卡示例规则（默认禁用，管理员启用后生效）：上班/午休出/午休入/下班
INSERT IGNORE INTO `att_rule`
(`id`, `rule_name`, `checkin_count`, `window1_start`, `window1_end`, `window2_start`, `window2_end`,
 `window3_start`, `window3_end`, `window4_start`, `window4_end`,
 `location_enabled`, `center_lat`, `center_lng`, `radius_meters`, `skip_holiday`, `auto_schedule`, `status`)
VALUES
(2, '四次打卡示例', 4, '07:30', '09:30', '11:30', '13:00', '13:00', '14:30', '17:00', '19:00', 0, NULL, NULL, NULL, 1, 1, 0);
