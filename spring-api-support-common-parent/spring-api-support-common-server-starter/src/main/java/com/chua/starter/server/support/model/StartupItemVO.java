package com.chua.starter.server.support.model;

/**
 * 启动项视图（登录 / 开机时自动运行的程序）。
 *
 * <p>数据一律来自目标机的真实来源，不做推断：Windows 合并「注册表 Run 键 / 启动文件夹 / 带登录或开机
 * 触发器的计划任务」三处，POSIX 取已启用的 systemd 服务与 {@code /etc/init.d} 脚本。</p>
 *
 * <p>{@code enabled} 允许为 {@code null}：<b>null = 该来源没有「启用 / 禁用」这个概念</b>
 * （例如注册表 Run 项在 {@code StartupApproved} 里没有记录、SysV init.d 脚本由 chkconfig /
 * update-rc.d 管理），{@code true} / {@code false} 才是目标机给出的真实状态。
 * 用空串或硬编 {@code true} 顶替会让页面把「不知道」显示成「已启用」。</p>
 *
 * <p>{@code command} / {@code location} 同样允许空串：POSIX 的服务单元没有「命令行」与「键路径」，
 * 前端显示「—」，不编造一份路径。</p>
 *
 * @param name        显示名（注册表值名 / 文件名 / 计划任务名 / 服务单元名）
 * @param command     命令行或目标路径
 * @param source      来源：注册表用户 / 注册表系统 / 启动文件夹 / 计划任务 / systemd 服务 / init.d 脚本
 * @param enabled     是否随登录（开机）启动；{@code null} 表示该来源没有该状态
 * @param scope       作用域：{@code user} / {@code system}
 * @param location    注册表键路径 / 启动文件夹路径 / 计划任务路径；无对应概念时为空串
 * @param publisher   发布者（目标程序文件版本信息里的公司名）；读不到时为空串
 * @param fileMissing 目标程序文件是否已不存在（只对能解析出的绝对路径判定）；无法判定时为 {@code false}
 * @author CH
 * @since 4.0.0.60
 */
public record StartupItemVO(
        String name,
        String command,
        String source,
        Boolean enabled,
        String scope,
        String location,
        String publisher,
        Boolean fileMissing) {
}
