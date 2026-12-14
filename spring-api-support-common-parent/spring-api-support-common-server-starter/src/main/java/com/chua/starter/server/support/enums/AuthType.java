package com.chua.starter.server.support.enums;

/**
 * 登录身份认证类型
 *
 * @author CH
 * @since 4.0.0.42
 */
public enum AuthType {

    /**
     * 用户名密码
     */
    PASSWORD,

    /**
     * SSH 公私钥（引用密钥库）
     */
    PUBLIC_KEY,

    /**
     * 免密登录：目标主机已配置平台公钥（authorized_keys）或允许空口令，
     * 平台侧仅登记登录用户名，不存密码/私钥；SSH 连接层以空口令身份尝试。
     */
    NONE,

    /**
     * ssh-agent 登录：经服务端所在机器的 {@code ssh-agent}（{@code SSH_AUTH_SOCK}）
     * 做公钥认证，私钥留在 agent 内不落库；平台侧仅登记登录用户名，
     * 连接层经 utils 的 {@code ssh-agent} 认证 SPI 挂载 agent 身份签名。
     */
    SSH_AGENT
}
