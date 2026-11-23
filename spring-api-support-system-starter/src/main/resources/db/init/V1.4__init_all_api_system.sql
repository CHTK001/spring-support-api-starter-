-- =====================================================================
-- V1.4__init_all_api_system.sql - spring-api-support-system-starter（Flyway 收敛版）
-- 通道: INIT 同步执行（本模块不持有业务表，无建表语句）
-- 说明: 全部建表语句已随 Mapper 归置到所在模块（表归属清单见下文 V1.0
--   原始说明）。本次收敛把 V1.0__init_all_api_system.sql（归属说明）与
--   V1.0.1__avatar_frame_dynamic_constellation.sql（头像框字典增量，
--   INSERT IGNORE 写 common-system 的 sys_avatar_frame）原样并入本文件
--   并删除原文件。
-- 版本: 取 V1.4 而非顺延的 V1.1——执行器把 INIT 按文件名升序排在 ADD 之前
--   同步执行，本文件种子依赖 common-system V1.3 建好的 sys_avatar_frame，
--   必须排在其后（V1.1 会排在 V1.3 之前导致空库首启失败）。
-- 幂等: INSERT IGNORE，与租户库初始化重复执行均安全。FlywayLike 按文件名
--   记账，新文件名对存量库会补跑一次。
-- =====================================================================

-- >>>>>>> merged from V1.0__init_all_api_system.sql <<<<<<<

-- =====================================================================
-- V1.0__init_all_api_system.sql - spring-api-support-system-starter
-- 本模块不再持有任何业务表：全部建表语句已随 Mapper 归置到其所在模块。
-- ---------------------------------------------------------------------
-- 表归属（DDL 与 Mapper 同模块，避免只嵌入 Mapper 模块的宿主缺表）：
--   spring-api-support-common-system-starter  sys_dept / sys_role / sys_user /
--                                             sys_user_role / sys_user_log / sys_menu /
--                                             sys_mini_menu / sys_feedback / sys_sms_log /
--                                             sys_wechat_user / sys_announcement /
--                                             sys_avatar_frame / sys_message /
--                                             sys_message_recipient / sys_post / sys_user_post /
--                                             sys_firewall_ip_blackwhite / sys_announcement_read /
--                                             sys_user_tripartite_bind / sys_error_log
--   spring-api-support-common-service-starter sys_setting / sys_log / sys_file_system* 等
--   spring-api-support-common-tenant-starter sys_tenant
--   spring-api-support-common-signin-starter  登录/验证码相关表
--   spring-api-support-oauth-starter         OAuth 相关表
-- 已随功能下线移除：sys_sfc（组件库）、sys_sfc_install（用户安装组件）——
--   原模块无任何 Mapper / 实体引用，34 个库中均为 0 行，故不再建表。
-- 种子数据：见 V1.0__initdata_all_api_system.sql（异步执行，不阻塞启动）。
-- 本文件保留仅为满足 flyway init 通道的模块约定，不含建表 / 改表语句。
-- =====================================================================

SET NAMES utf8;
-- >>>>>>> merged from V1.0.1__avatar_frame_dynamic_constellation.sql <<<<<<<

-- =====================================================
-- V1.0.1 头像框字典增量：灵动 111-116 + 十二星座 301-312
--
-- 背景：V1.0 的 sys_avatar_frame 种子只含 透明占位(1)/常规(101-106)/生肖(201-212)；
--       灵动（dyn-*）与星座（const-*）18 款为后续新增，独立成增量脚本——
--       本项目 Flyway（DefaultFlyway）按【文件名】记录已执行、点分版本按段数值升序，
--       新文件名对存量库会自动补跑一次；新装库在 V1.0 之后按序执行，两态都覆盖。
-- 素材：public/assets/avatar-frames/{dyn-*,const-*}.apng（中心镂空环，孔径 0.72，
--       256×256、8 帧、索引色；由 vue-support apps/vue-support-monitor-starter
--       的 scripts/build-avatar-frames.mjs 生成）。
-- 幂等：INSERT IGNORE，与 V1.0 / 租户库初始化重复执行均安全。
-- 口径：acquire=default 直接可佩戴；sort 沿用 id，保证面板分组内顺序稳定。
-- =====================================================

INSERT IGNORE INTO `sys_avatar_frame` (`sys_avatar_frame_id`, `sys_avatar_frame_name`, `sys_avatar_frame_type`, `sys_avatar_frame_image`, `sys_avatar_frame_color`, `sys_avatar_frame_desc`, `sys_avatar_frame_acquire`, `sys_avatar_frame_sort`) VALUES
(111, '极光环', 'dynamic', '/assets/avatar-frames/dyn-aurora.apng', '#5AE6D2', '极光流转·青紫辉光绕环', 'default', 111),
(112, '焰心环', 'dynamic', '/assets/avatar-frames/dyn-ember.apng', '#FF963C', '熔金裂纹·火星环绕', 'default', 112),
(113, '星环', 'dynamic', '/assets/avatar-frames/dyn-ring.apng', '#96AAFF', '行星粒子流·卫星环游', 'default', 113),
(114, '樱雪环', 'dynamic', '/assets/avatar-frames/dyn-sakura.apng', '#FFAFCD', '樱花飘落·流萤点点', 'default', 114),
(115, '雷弧环', 'dynamic', '/assets/avatar-frames/dyn-storm.apng', '#82BEFF', '雷弧游走·电雨交加', 'default', 115),
(116, '星漩环', 'dynamic', '/assets/avatar-frames/dyn-nebula.apng', '#C896FF', '旋臂星尘·缓缓旋转', 'default', 116),
(301, '白羊座', 'constellation', '/assets/avatar-frames/const-aries.apng', '#FF825A', '火象星座·金色星群与符牌', 'default', 301),
(302, '金牛座', 'constellation', '/assets/avatar-frames/const-taurus.apng', '#82E1A0', '土象星座·金色星群与符牌', 'default', 302),
(303, '双子座', 'constellation', '/assets/avatar-frames/const-gemini.apng', '#96D7FF', '风象星座·金色星群与符牌', 'default', 303),
(304, '巨蟹座', 'constellation', '/assets/avatar-frames/const-cancer.apng', '#9B91FF', '水象星座·金色星群与符牌', 'default', 304),
(305, '狮子座', 'constellation', '/assets/avatar-frames/const-leo.apng', '#FF825A', '火象星座·金色星群与符牌', 'default', 305),
(306, '处女座', 'constellation', '/assets/avatar-frames/const-virgo.apng', '#82E1A0', '土象星座·金色星群与符牌', 'default', 306),
(307, '天秤座', 'constellation', '/assets/avatar-frames/const-libra.apng', '#96D7FF', '风象星座·金色星群与符牌', 'default', 307),
(308, '天蝎座', 'constellation', '/assets/avatar-frames/const-scorpio.apng', '#9B91FF', '水象星座·金色星群与符牌', 'default', 308),
(309, '射手座', 'constellation', '/assets/avatar-frames/const-sagittarius.apng', '#FF825A', '火象星座·金色星群与符牌', 'default', 309),
(310, '摩羯座', 'constellation', '/assets/avatar-frames/const-capricorn.apng', '#82E1A0', '土象星座·金色星群与符牌', 'default', 310),
(311, '水瓶座', 'constellation', '/assets/avatar-frames/const-aquarius.apng', '#96D7FF', '风象星座·金色星群与符牌', 'default', 311),
(312, '双鱼座', 'constellation', '/assets/avatar-frames/const-pisces.apng', '#9B91FF', '水象星座·金色星群与符牌', 'default', 312);
