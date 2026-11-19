-- =====================================================
-- V1.2.1 饰品字典增量：6 款 APNG 动效头像挂件
--
-- 背景：V1.2 的 sys_ornament 种子只含字符挂件与昵称牌；
--       本批为生成器新产的 APNG 动效挂件（蝶影/音弦/炽焰/星核/四叶/灵珠），
--       独立成增量脚本，避免改动存量 initdata。
-- 素材：public/assets/ornaments/orn-*.apng（96×96、8 帧、索引色，实心无孔；
--       由 vue-support apps/vue-support-monitor-starter 的
--       scripts/build-avatar-frames.mjs 生成，与头像框同一生成器）。
-- 幂等：WHERE NOT EXISTS，与 V1.2 / 租户库初始化重复执行均安全。
-- 口径：acquire=default 人人可戴；effect=none（APNG 自带动效，
--       前端不再叠加 CSS 动效，reduced-motion 下浏览器自动停帧）。
-- =====================================================

INSERT INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-butterfly', '蝶影', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-butterfly.apng', NULL, '#f9a8d4', 'default', 'none', NULL, 70, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-butterfly');

INSERT INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-note', '音弦', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-note.apng', NULL, '#38bdf8', 'default', 'none', NULL, 80, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-note');

INSERT INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-flame', '炽焰', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-flame.apng', NULL, '#fb923c', 'default', 'none', NULL, 90, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-flame');

INSERT INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-starburst', '星核', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-star.apng', NULL, '#facc15', 'default', 'none', NULL, 100, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-starburst');

INSERT INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-clover', '四叶', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-clover.apng', NULL, '#4ade80', 'default', 'none', NULL, 105, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-clover');

INSERT INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-orb', '灵珠', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-orb.apng', NULL, '#a78bfa', 'default', 'none', NULL, 110, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-orb');
