package com.chua.starter.server.support.model;

import com.chua.common.support.utils.StringUtils;

/**
 * SSH 连接凭据（解密后的运行时对象，禁止落库与日志输出）
 *
 * @param username   登录用户名
 * @param password   登录密码或私钥口令，可为空
 * @param privateKey 私钥内容，可为空
 * @param authType   认证类型（PASSWORD / PUBLIC_KEY / SSH_AGENT / NONE；为空按既有三参推断）
 * @param agentSocket ssh-agent 套接字路径（仅 SSH_AGENT 用，可为空读环境变量）
 * @author CH
 * @since 4.0.0.42
 * @return SshCredential的结果
 */
public record SshCredential(String username, String password, String privateKey,
                            String authType, String agentSocket) {

    /**
     * 兼容构造（既有三参调用点不变）：认证类型留空，由连接层推断。
     *
     * @param username   登录用户名
     * @param password   登录口令 / 私钥口令
     * @param privateKey 私钥内容
     */
    public SshCredential(String username, String password, String privateKey) {
        this(username, password, privateKey, null, null);
    }

    /**
     * ssh-agent 凭据构造（不落任何私钥/口令，只带用户名与套接字路径）。
     *
     * @param username    登录用户名
     * @param agentSocket agent 套接字路径（可空）
     * @return ssh-agent 凭据
     */
    public static SshCredential agent(String username, String agentSocket) {
        return new SshCredential(username, null, null, "SSH_AGENT", agentSocket);
    }

    /**
     * 归一化认证类型（大写；为空时按私钥/口令有无推断，与连接层旧口径一致）。
     *
     * @return 认证类型
     */
    public String normalizedAuthType() {
        String t = authType == null ? "" : authType.trim().toUpperCase(java.util.Locale.ROOT);
        if (!t.isEmpty()) {
            return t;
        }
        if (StringUtils.isNotEmpty(privateKey)) {
            return "PUBLIC_KEY";
        }
        if (password != null) {
            return "PASSWORD";
        }
        return "NONE";
    }

    /**
     * 判断是否为密码认证。
     *
     * @return 归一化类型为 PASSWORD 返回 true
     */
    public boolean isPassword() {
        return "PASSWORD".equals(normalizedAuthType());
    }

    /**
     * 判断是否为公钥认证。
     *
     * @return 携带私钥或归一化类型为 PUBLIC_KEY 返回 true
     */
    public boolean hasKey() {
        return StringUtils.isNotEmpty(privateKey) || "PUBLIC_KEY".equals(normalizedAuthType());
    }

    /**
     * 判断是否为 ssh-agent 认证。
     *
     * @return 归一化类型为 SSH_AGENT 返回 true
     */
    public boolean isSshAgent() {
        return "SSH_AGENT".equals(normalizedAuthType());
    }
}
