-- =====================================================================
-- V1.0__init_all_api_common_attendance.sql - spring-api-support-common-attendance-starter 全量 DDL
-- 通道: INIT 同步建表；本文件只用通用 SQL，无动态 DDL。
-- 种子数据见 V1.0__initdata_all_api_common_attendance.sql（虚拟线程异步，不阻塞启动）。
-- =====================================================================
SET NAMES utf8;
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE IF NOT EXISTS `att_rule` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `rule_name` VARCHAR(64) NOT NULL COMMENT '规则名称',
    `checkin_count` INT NOT NULL DEFAULT 2 COMMENT '每日打卡次数：2 或 4',
    `window1_start` VARCHAR(5) NOT NULL DEFAULT '07:30' COMMENT '第1次窗口开始 HH:mm',
    `window1_end` VARCHAR(5) NOT NULL DEFAULT '09:30' COMMENT '第1次窗口结束 HH:mm',
    `window2_start` VARCHAR(5) NULL DEFAULT NULL COMMENT '第2次窗口开始 HH:mm（四次打卡）',
    `window2_end` VARCHAR(5) NULL DEFAULT NULL COMMENT '第2次窗口结束 HH:mm（四次打卡）',
    `window3_start` VARCHAR(5) NULL DEFAULT NULL COMMENT '第3次窗口开始 HH:mm（四次打卡）',
    `window3_end` VARCHAR(5) NULL DEFAULT NULL COMMENT '第3次窗口结束 HH:mm（四次打卡）',
    `window4_start` VARCHAR(5) NULL DEFAULT NULL COMMENT '第4次窗口开始 HH:mm（四次打卡）',
    `window4_end` VARCHAR(5) NULL DEFAULT NULL COMMENT '第4次窗口结束 HH:mm（四次打卡）',
    `location_enabled` INT NOT NULL DEFAULT 0 COMMENT '是否开启区域打卡：1开启 0关闭',
    `center_lat` DECIMAL(10,6) NULL DEFAULT NULL COMMENT '打卡中心点纬度',
    `center_lng` DECIMAL(10,6) NULL DEFAULT NULL COMMENT '打卡中心点经度',
    `radius_meters` INT NULL DEFAULT NULL COMMENT '辐射范围（米）',
    `skip_holiday` INT NOT NULL DEFAULT 1 COMMENT '是否自动跳过节假日：1跳过 0不跳过',
    `auto_schedule` INT NOT NULL DEFAULT 1 COMMENT '是否按排班自动生成每日记录：1生成 0不生成',
    `status` INT NOT NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
    `create_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='打卡规则表';

CREATE TABLE IF NOT EXISTS `att_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `rule_id` BIGINT NOT NULL COMMENT '打卡规则ID',
    `schedule_id` BIGINT NULL DEFAULT NULL COMMENT '关联排班记录ID（兜底生成时可空）',
    `checkin_date` DATE NOT NULL COMMENT '打卡日期',
    `slot_no` INT NOT NULL COMMENT '当日第几次打卡，从1开始',
    `checkin_time` DATETIME NOT NULL COMMENT '打卡时间',
    `lat` DECIMAL(10,6) NULL DEFAULT NULL COMMENT '打卡纬度',
    `lng` DECIMAL(10,6) NULL DEFAULT NULL COMMENT '打卡经度',
    `distance_meters` INT NULL DEFAULT NULL COMMENT '距中心点距离（米），未开启区域时为空',
    `status` INT NOT NULL DEFAULT 1 COMMENT '状态：1正常 0异常（字段预留）',
    `source` VARCHAR(32) NOT NULL DEFAULT 'USER' COMMENT '来源：USER用户打卡 / SCHEDULE排班生成',
    `create_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `att_record_uk_user_date_slot` (`user_id`, `checkin_date`, `slot_no`),
    INDEX `att_record_idx_user_date` (`user_id`, `checkin_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='打卡记录表（每用户每天每窗口一条）';

CREATE TABLE IF NOT EXISTS `att_schedule` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `rule_id` BIGINT NOT NULL COMMENT '打卡规则ID',
    `schedule_date` DATE NOT NULL COMMENT '排班日期',
    `shift_name` VARCHAR(64) NULL DEFAULT NULL COMMENT '班次名称（如早班/晚班）',
    `checkin_count` INT NOT NULL COMMENT '当日应打卡次数（2或4）',
    `is_workday` INT NOT NULL DEFAULT 1 COMMENT '是否上班日：1上班 0休息/节假日跳过',
    `leave_type` VARCHAR(32) NULL DEFAULT NULL COMMENT '请假类型预留：ANNUAL年假/SICK病假等',
    `remark` VARCHAR(256) NULL DEFAULT NULL COMMENT '备注（请假说明等预留）',
    `create_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE INDEX `att_schedule_uk_user_date` (`user_id`, `schedule_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='排班表（逐用户逐日一条，可逐条调整）';

SET FOREIGN_KEY_CHECKS = 1;
