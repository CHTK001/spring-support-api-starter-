package com.chua.starter.system.pojo.online;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 登录日志按用户 + 日期 + 登录类型聚合的查询行
 * <p>登录类型来自 `sys_log_login_type`，空值归一为 `UNKNOWN`，供在线热度图按真实类型拆分。</p>
 *
 * @param username 用户名
 * @param date     日期
 * @param loginType 登录类型（归一化大写，缺失为 UNKNOWN）
 * @param total    登录次数（成功 + 失败）
 * @param success  成功次数
 * @param fail     失败次数
 * @param lastTime 当日最近登录时间
 * @param ips      当日登录 IP，逗号分隔
 * @since 4.0.0.42
 * @author CH
 */
public record OnlineLoginDayStat(
        String username,
        LocalDate date,
        String loginType,
        Integer total,
        Integer success,
        Integer fail,
        LocalDateTime lastTime,
        String ips) {
}
