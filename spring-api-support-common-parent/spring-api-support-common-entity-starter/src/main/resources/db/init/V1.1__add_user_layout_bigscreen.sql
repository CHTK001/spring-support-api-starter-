-- =====================================================
-- V1.1: sys_user_layout 增加大屏配置列
-- 自定义大屏（pages/bigscreen custom）的画布配置，JSON 字符串落库，
-- 与 sys_layout_layout / sys_layout_component 同款以 text 存储。
-- FlywayLike 按「文件名 + 版本」幂等，存量库补跑本文件即补列。
-- =====================================================
ALTER TABLE `sys_user_layout`
    ADD COLUMN `sys_layout_bigscreen` text NULL COMMENT '大屏配置(JSON)';
