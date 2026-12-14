package com.chua.starter.server.support.util;

import com.chua.starter.server.support.model.SshCredential;
import com.chua.ssh.support.client.SshClient;
import com.chua.ssh.support.client.SshSessions;

import java.io.IOException;
import java.nio.file.Path;

/**
 * SSH 客户端工厂（主机台账口径）。
 * <p>
 * 统一主机连接入口：把主机凭据 {@link SshCredential} 适配为通用会话工厂
 * {@link SshSessions} 的入参。私钥落盘、超时设置与临时文件清理均在
 * {@code utils-support-ssh-starter} 内实现，本类不再重复一份装配逻辑。
 * </p>
 *
 * @author CH
 * @since 4.0.0.42
 */
public final class SshClients {

    /**
     * 工具类禁止实例化
     */
    private SshClients() {
    }

    /**
     * 设置进程级默认超时
     * <p>
     * 由 {@code SshTimeouts} 在启动与系统配置变更时调用。所有使用
     * {@link #open(String, Integer, SshCredential)} 的调用点（Windows 远程执行、
     * 主机探测、终端隧道等）都会立即使用新值。
     * </p>
     *
     * @param connectSeconds 连接/握手超时（秒）
     * @param sessionSeconds 认证/会话建立超时（秒）
     * @param readSeconds    命令执行/输出读取超时（秒）
     */
    public static void setDefaults(int connectSeconds, int sessionSeconds, long readSeconds) {
        SshSessions.setDefaults(connectSeconds, sessionSeconds, readSeconds);
    }

    /**
     * 打开已配置（未连接）的 SSH 客户端句柄
     * <p>
     * 使用方必须以 尝试-with-resources 持有返回值，保证临时私钥文件被清理：
     * <pre>{@code
     * try (var handle = SshClients.open(address, port, credential)) {
     *     handle.client().connect();
     *     // ... 执行命令
     * }
     * }</pre>
     * </p>
     *
     * @param address    主机地址
     * @param port       SSH 端口，空 时取 22
     * @param credential 解密后的凭据
     * @return 客户端句柄
     * @throws IOException 私钥临时文件写入失败时抛出
     */
    public static Handle open(String address, Integer port, SshCredential credential) throws IOException {
        SshSessions.Handle handle = SshSessions.open(address, port,
                credential.username(), credential.password(), credential.privateKey(),
                15, 30, 60L, credential.normalizedAuthType(), credential.agentSocket());
        return new Handle(handle.client(), handle.tempKeyPath());
    }

    /**
     * 打开已配置（未连接）的 SSH 客户端句柄，并显式指定各级超时。
     *
     * @param address           服务器地址
     * @param port              端口（空或非法时用默认端口）
     * @param credential        解密后的凭据
     * @param connectTimeoutSec TCP 连接/握手超时（秒）
     * @param sessionTimeoutSec 认证/会话建立超时（秒）
     * @param execTimeoutSec    单条命令执行/读取超时（秒）
     * @return 已配置未连接的客户端句柄
     * @throws IOException 私钥临时文件写入失败时抛出
     */
    public static Handle open(String address, Integer port, SshCredential credential,
                              int connectTimeoutSec, int sessionTimeoutSec, long execTimeoutSec) throws IOException {
        SshSessions.Handle handle = SshSessions.open(address, port,
                credential.username(), credential.password(), credential.privateKey(),
                connectTimeoutSec, sessionTimeoutSec, execTimeoutSec,
                credential.normalizedAuthType(), credential.agentSocket());
        return new Handle(handle.client(), handle.tempKeyPath());
    }

    /**
     * SSH 客户端句柄：聚合客户端与临时私钥文件的生命周期
     *
     * @param client      SSH 客户端
     * @param tempKeyPath 私钥临时文件路径，密码认证时为 空
     */
    public record Handle(SshClient client, Path tempKeyPath) implements AutoCloseable {

        /**
         * 关闭客户端并清理临时私钥文件
         */
        @Override
        public void close() {
            SshSessions.close(client, tempKeyPath);
        }
    }
}
