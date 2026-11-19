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
