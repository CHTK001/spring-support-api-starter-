-- =====================================================================
-- V2.4__initdata_all_message.sql
-- 模块 message｜两文件制：init=表结构 / initdata=种子数据（2026-12-17 合并）
-- 合并来源（版本升序）：V2.0__initdata_all_message.sql, V2.2__initdata_all_message.sql
-- 幂等要求：CREATE TABLE IF NOT EXISTS / ADD COLUMN IF NOT EXISTS / information_schema 守卫 / INSERT IGNORE
-- =====================================================================
-- ---- 以下内容来自 V2.0__initdata_all_message.sql ----
-- =====================================================================
-- V2.0__initdata_all_message.sql - spring-api-support-common-message-starter
--
-- 本模块无初始化种子数据。
--
-- 职责边界：sys_message_provider / sys_message_template / sys_message_log 三张表
--   分别承载消息渠道、消息模板与发送记录。渠道与模板由用户在「消息管理」页面
--   自行配置，发送记录是运行时写入的流水，都不存在需要预置的默认行。
--
-- 保留本文件是为了与全仓其它模块保持一致的「一个 init + 一个 initdata」结构。
--   后续若要补内置模板（如系统通知模板），写在本文件里。
-- =====================================================================

-- ---- 以下内容来自 V2.2__initdata_all_message.sql ----
-- =====================================================================
-- V2.2__initdata_all_message.sql - spring-api-support-common-message-starter
--
-- 内置短信 / 邮件消息模板（统一落 sys_message_template）。
--
-- 这些模板用于把渠道收到的原始消息渲染成可读文本（display 字段），
-- 每条模板带一个种类（SMS / EMAIL）与稳定的模板编码：
--   - 默认模板为「验证码优先」两条；
--   - 原文展示模板作为回退。
--
-- 幂等：sys_message_template 上有 (sys_message_channel, sys_message_template_code)
--   唯一键，INSERT IGNORE 可反复执行。
-- =====================================================================
INSERT IGNORE INTO `sys_message_template`
(`sys_message_template_code`, `sys_message_template_name`, `sys_message_template_title`,
 `sys_message_template_type`, `sys_message_channel`, `sys_message_external_code`,
 `sys_message_param_schema`, `sys_message_template_content`,
 `sys_message_template_delete`, `sys_message_template_status`,
 `sys_message_template_sort`, `sys_message_template_default`, `sys_message_template_remark`)
VALUES
('sms-code', '验证码优先', NULL, 'SMS', 'SMS', 'sms-code', 'code,from,time',
 '验证码：{{code}}\n来自 {{from}} · {{time}}', 0, 1, 10, 1, '内置模板'),
('sms-raw', '原文展示', NULL, 'SMS', 'SMS', 'sms-raw', 'content,from,time',
 '{{content}}\n—— {{from}} · {{time}}', 0, 1, 20, 0, '内置模板'),
('email-code', '验证码优先', '{{subject}}', 'EMAIL', 'EMAIL', 'email-code', 'code,from,body,subject',
 '验证码：{{code}}\n来自 {{from}}\n\n{{body}}', 0, 1, 10, 1, '内置模板'),
('email-raw', '原文展示', '{{subject}}', 'EMAIL', 'EMAIL', 'email-raw', 'body,subject',
  '{{body}}', 0, 1, 20, 0, '内置模板');

-- 消息来源模板的三方编码回填；原条件保持幂等，模板结构由本模块先行创建。
UPDATE template_info
SET template_info_source_code = template_info_subtitle,
    template_info_subtitle = NULL
WHERE template_info_source = 'message'
  AND template_info_subtitle IS NOT NULL
  AND template_info_subtitle <> '';

-- =====================================================================
-- 2026-12-17 签到 / 打卡成功通知模板（站内事件渠道 station）
--   渠道：message-starter 的 station MessagePush（socket message/push），
--   由 sys_message_provider 的 vender=station 解析；模板渠道列写 STATION。
--   用法 POST /v2/message/send/by-code：
--     { templateCode:"SIGNIN_SUCCESS", target:"<userId>", params:{points,streak,totalPoints} }
--     { templateCode:"ATTENDANCE_CHECKIN_SUCCESS", target:"<userId>", params:{slotNo,date} }
--   幂等：provider 有 uk_provider_code、模板有 uk_template_channel_code，均 INSERT IGNORE。
-- =====================================================================
INSERT IGNORE INTO `sys_message_provider`
(`sys_message_provider_code`, `sys_message_provider_name`, `sys_message_provider_type`,
 `sys_message_provider_vender`, `sys_message_provider_delete`, `sys_message_provider_status`,
 `sys_message_provider_sort`, `sys_message_provider_remark`, `create_time`, `update_time`)
VALUES ('station', '站内事件通知', 'STATION', 'station', 0, 1, 0,
        '内置渠道：message-starter 的 station MessagePush（socket message/push 事件推送）', NOW(), NOW());

INSERT IGNORE INTO `sys_message_template`
(`sys_message_provider_id`, `sys_message_template_code`, `sys_message_template_name`, `sys_message_template_title`,
 `sys_message_template_type`, `sys_message_channel`, `sys_message_param_schema`, `sys_message_template_content`,
 `sys_message_template_delete`, `sys_message_template_status`, `sys_message_template_sort`,
 `sys_message_template_default`, `sys_message_template_remark`)
SELECT p.`sys_message_provider_id`, 'SIGNIN_SUCCESS', '签到成功通知', '签到成功',
       'STATION', 'STATION', 'points,streak,totalPoints',
       '签到成功：+{{points}} 积分，连续 {{streak}} 天，累计 {{totalPoints}} 积分',
       0, 1, 10, 0, '签到成功通知（@pages/signin）'
FROM `sys_message_provider` p
WHERE p.`sys_message_provider_code` = 'station';

INSERT IGNORE INTO `sys_message_template`
(`sys_message_provider_id`, `sys_message_template_code`, `sys_message_template_name`, `sys_message_template_title`,
 `sys_message_template_type`, `sys_message_channel`, `sys_message_param_schema`, `sys_message_template_content`,
 `sys_message_template_delete`, `sys_message_template_status`, `sys_message_template_sort`,
 `sys_message_template_default`, `sys_message_template_remark`)
SELECT p.`sys_message_provider_id`, 'ATTENDANCE_CHECKIN_SUCCESS', '打卡成功通知', '打卡成功',
       'STATION', 'STATION', 'slotNo,date',
       '打卡成功：第 {{slotNo}} 次（{{date}}）',
       0, 1, 10, 0, '打卡成功通知（@pages/attendance）'
FROM `sys_message_provider` p
WHERE p.`sys_message_provider_code` = 'station';

