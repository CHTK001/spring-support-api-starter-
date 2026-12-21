package com.chua.starter.server.support.model;

/**
 * 防火墙规则修改入参（跨平台）。
 *
 * <p>定位字段（原规则）：Windows 用 {@code name}（原规则显示名）；Linux iptables 用
 * {@code chain} + {@code num}（链名 + 行号）；macOS pf 用 {@code num}（锚点 ms-monitor 内序号）。
 * 其余字段是修改后的目标值，空串 / null 表示「该项不修改」（各平台按自身能力处理，见平台实现）。</p>
 *
 * @param name      原规则名（Windows 定位必填；Linux / macOS 不参与定位）
 * @param chain     原链名（Linux iptables 定位必填；macOS 锚点名，可空默认 ms-monitor）
 * @param num       原规则序号，从 1 开始（Linux / macOS 定位必填；Windows 不用）
 * @param newName   新规则名（Windows 可选，空表示不改名）
 * @param direction 方向：{@code in} 入站 / {@code out} 出站；空表示不修改
 * @param action    动作：{@code allow} 放行 / {@code block} 阻止；空表示不修改（Linux / macOS 必填）
 * @param protocol  协议：{@code tcp} / {@code udp}；空表示任意（Windows 空=不改协议与端口）
 * @param localPort 本地端口，可为空
 * @param program   程序路径（仅 Windows），可为空
 * @param enabled   启用状态（仅 Windows）：{@code true} 启用 / {@code false} 停用；空表示不修改
 * @author CH
 * @since 4.0.0.52
 */
public record FirewallRuleUpdateVO(
        String name,
        String chain,
        Integer num,
        String newName,
        String direction,
        String action,
        String protocol,
        String localPort,
        String program,
        String enabled) {
}
