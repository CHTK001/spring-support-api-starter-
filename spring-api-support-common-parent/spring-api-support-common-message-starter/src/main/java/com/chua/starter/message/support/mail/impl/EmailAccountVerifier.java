package com.chua.starter.message.support.mail.impl;

import com.chua.common.support.spi.annotations.Spi;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.account.manage.store.AccountKind;
import com.chua.starter.account.manage.store.SysAccount;
import com.chua.starter.account.spi.AccountVerifier;
import com.chua.starter.email.support.mail.MailboxAccountView;
import jakarta.mail.Folder;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Store;
import org.eclipse.angus.mail.imap.IMAPStore;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * 邮箱账号凭据校验（IMAP / IMAPS 登录探测）。
 *
 * <p>不走 SMTP：SMTP 的“登录成功”不能证明收件箱可用，且账号页本来就需要
 * 收信入口。校验直接复用邮箱域的登录口径（主机/端口/加密推导与收信同一套），
 * 若收信入口换实现也不会漂移。校验只登录、用完即关闭，不保留任何副作用。</p>
 *
 * <p><b>为什么本类自带探测而不复用 {@code EmailInboxProvider.openStore}</b>：
 * 新版邮箱域把账号从 {@code SysAccount} 迁到了视图模型 {@link MailboxAccountView}，
 * 且 {@code openStore} 是包私有方法，跨模块不可见。本类据此把账号转成视图模型，
 * 即便包不可见也只能自行推导主机/端口/加密——但推导口径必须与收信入口一致，
 * 否则“校验通过却打不开收件箱”。为避免两处漂移，主机/端口/加密的推导规则
 * 与邮箱域实现保持逐字同口径。</p>
 *
 * <h3>能力边界</h3>
 * <ul>
 *   <li>校验只登录并数顶级文件夹；不读邮件、不改标记。</li>
 *   <li>登录失败仅返回 {@code valid=false + message}，不抛异常。</li>
 * </ul>
 *
 * @author CH
 * @since 4.0.0.60
 */
@Spi("email-imap-verify")
public class EmailAccountVerifier implements AccountVerifier {

    /**
     * 支持的账号种类。
     */
    private static final String KIND_EMAIL = AccountKind.EMAIL;

    /**
     * IMAPS 默认端口。
     */
    private static final int IMAPS_PORT = 993;

    /**
     * IMAP 默认端口。
     */
    private static final int IMAP_PORT = 143;

    /**
     * 端口下限（含）。
     */
    private static final int PORT_MIN = 1;

    /**
     * 端口上限（含）。
     */
    private static final int PORT_MAX = 65535;

    /**
     * 连接超时（毫秒）。
     */
    private static final int CONNECT_TIMEOUT = 8000;

    /**
     * 读写超时（毫秒）。
     */
    private static final int READ_TIMEOUT = 20000;

    /**
     * 支持的账号种类：邮箱。
     *
     * @param kind 账号种类
     * @return 邮箱种类返回 {@code true}
     */
    @Override
    public boolean supports(String kind) {
        return KIND_EMAIL.equalsIgnoreCase(kind);
    }

    /**
     * 校验邮箱凭据：按收信口径登录 IMAP，统计顶级文件夹数。
     *
     * @param account     邮箱账号
     * @param plainSecret 明文凭据（口令/授权码）
     * @return 校验结果（含 {@code valid} 与 {@code message}）
     */
    @Override
    public Map<String, Object> verify(SysAccount account, String plainSecret) {
        Map<String, Object> result = new LinkedHashMap<>(4);
        if (account == null) {
            result.put("valid", false);
            result.put("message", "账号不能为空");
            return result;
        }
        if (StringUtils.isBlank(account.getUsername())) {
            result.put("valid", false);
            result.put("message", "缺少邮箱地址，登录邮箱前请先填写");
            return result;
        }
        MailboxAccountView view = toView(account);
        boolean pop3 = "pop3".equals(configString(view, "inboxMode"));
        String host = pop3 ? pop3Host(view) : imapHost(view);
        if (StringUtils.isBlank(host)) {
            result.put("valid", false);
            result.put("message", "缺少服务器地址，SMTP / POP3 / IMAP 主机域名留空无法登录");
            return result;
        }
        Store store = null;
        try {
            store = pop3 ? openPop3Store(view, plainSecret) : openImapStore(view, plainSecret);
            int folders = 0;
            try {
                Folder root = store.getDefaultFolder();
                folders = root == null || root.list("*") == null ? 1 : root.list("*").length;
            } catch (Exception ignored) {
                // 登录成功即视为有效；文件夹枚举失败不因校验失败
                folders = 1;
            }
            int port = pop3 ? pop3Port(view) : imapPort(view);
            String protoLabel = pop3
                    ? (ssl(view) ? "POP3S" : "POP3")
                    : (ssl(view) ? "IMAPS" : "IMAP");
            result.put("valid", true);
            result.put("message", "登录成功（" + host + ":" + port + "，"
                    + protoLabel + "，"
                    + Math.max(folders, 1) + " 个文件夹）");
            return result;
        } catch (Exception e) {
            result.put("valid", false);
            result.put("message", "登录失败：" + rootMessage(e));
            return result;
        } finally {
            close(store);
        }
    }

    /**
     * 把账号转成邮箱域的视图模型（字段对齐新版 {@code MailboxAccountView}）。
     *
     * @param account 邮箱账号
     * @return 视图模型
     */
    private MailboxAccountView toView(SysAccount account) {
        return new MailboxAccountView(
                account.getAccountId() == null ? "" : account.getAccountId(),
                account.getKind(),
                account.getName(),
                account.getUsername(),
                account.getVendor(),
                account.getEndpoint(),
                account.getStatus(),
                account.getDefaultAccount(),
                account.getOwner(),
                account.getConfig() == null ? Map.of() : new LinkedHashMap<>(account.getConfig()));
    }

    /**
     * 打开 IMAP / IMAPS 连接（与收信入口同口径）。
     *
     * @param account 视图账号
     * @param secret  明文凭据
     * @return 已连接的 Store（调用方负责关闭）
     * @throws MessagingException 连接失败
     */
    private Store openImapStore(MailboxAccountView account, String secret) throws MessagingException {
        String host = imapHost(account);
        boolean ssl = ssl(account);
        String protocol = ssl ? "imaps" : "imap";
        int port = imapPort(account);
        String prefix = "mail." + protocol + ".";

        Properties props = new Properties();
        props.setProperty(prefix + "host", host);
        props.setProperty(prefix + "port", String.valueOf(port));
        props.setProperty(prefix + "connectiontimeout", String.valueOf(CONNECT_TIMEOUT));
        props.setProperty(prefix + "timeout", String.valueOf(READ_TIMEOUT));
        props.setProperty(prefix + "writetimeout", String.valueOf(READ_TIMEOUT));
        if (ssl) {
            props.setProperty(prefix + "ssl.enable", "true");
        }
        props.setProperty("mail.imap.partialfetch", "false");
        // 列信 / 看详情都要读正文，默认的 BODY[] 会让服务端把邮件标成 \Seen：
        // 一次「打开收信箱」就会把整页未读清零，未读角标、未读优先、未读过滤全部失真。
        // BODY.PEEK 只取内容不改标记，改标记统一由收信入口显式执行。
        props.setProperty(prefix + "peek", "true");

        Session session = Session.getInstance(props);
        Store store = session.getStore(protocol);
        store.connect(host, port, account.getUsername(), secret == null ? "" : secret);
        sendImapId(store);
        return store;
    }

    /**
     * 打开 POP3 / POP3S 连接。
     *
     * @param account 视图账号
     * @param secret  明文凭据
     * @return 已连接的 Store（调用方负责关闭）
     * @throws MessagingException 连接失败
     */
    private Store openPop3Store(MailboxAccountView account, String secret) throws MessagingException {
        String host = pop3Host(account);
        boolean ssl = ssl(account);
        String protocol = ssl ? "pop3s" : "pop3";
        int port = pop3Port(account);
        String prefix = "mail." + protocol + ".";

        Properties props = new Properties();
        props.setProperty(prefix + "host", host);
        props.setProperty(prefix + "port", String.valueOf(port));
        props.setProperty(prefix + "connectiontimeout", String.valueOf(CONNECT_TIMEOUT));
        props.setProperty(prefix + "timeout", String.valueOf(READ_TIMEOUT));
        props.setProperty(prefix + "writetimeout", String.valueOf(READ_TIMEOUT));
        if (ssl) {
            props.setProperty(prefix + "ssl.enable", "true");
        }

        Session session = Session.getInstance(props);
        Store store = session.getStore(protocol);
        store.connect(host, port, account.getUsername(), secret == null ? "" : secret);
        return store;
    }

    /**
     * 部分邮件服务商（如 163 Coremail）要求登录后先发 IMAP {@code ID} 命令
     * （RFC 2971），否则后续 SELECT 会报 {@code Unsafe Login} 被拒。
     * 登录成功后补发一次，失败仅忽略，不影响已建立的连接。
     *
     * @param store 已连接的 Store
     */
    private void sendImapId(Store store) {
        if (!(store instanceof IMAPStore imapStore)) {
            return;
        }
        Map<String, String> client = new HashMap<>();
        client.put(IMAPStore.ID_NAME, "chua-mail");
        client.put(IMAPStore.ID_VERSION, "4.0");
        try {
            imapStore.id(client);
        } catch (MessagingException ignored) {
            // 服务端不支持 IMAP ID 时忽略
        }
    }

    /**
     * IMAP 主机（收信、凭据校验与连通性探测同一口径）。
     *
     * @param account 视图账号
     * @return 主机；无法解析返回 {@code null}
     */
    private String imapHost(MailboxAccountView account) {
        String explicit = configString(account, "imapHost");
        if (explicit != null) {
            return explicit;
        }
        String endpoint = StringUtils.trimToNull(account.getEndpoint());
        if (endpoint == null) {
            return null;
        }
        String host = endpoint.replaceFirst("^[a-zA-Z]+://", "").split("/")[0].split(":")[0].toLowerCase();
        if (host.startsWith("smtp.") || host.startsWith("pop.") || host.startsWith("pop3.")
                || host.startsWith("mail.")) {
            return "imap." + host.substring(host.indexOf('.') + 1);
        }
        // IP / localhost / 单段主机名：不能再拼 imap. 前缀（会变成 imap.127.0.0.1 这类必然失败的名字），
        // 直接按原样使用——内网邮件服务器与本地测试都走这条路径。
        if (host.matches("\\d{1,3}(\\.\\d{1,3}){3}") || host.equals("localhost") || !host.contains(".")) {
            return host;
        }
        return "imap." + host;
    }

    /**
     * POP3 主机（与 IMAP 同口径，显式 {@code pop3Host} 优先）。
     *
     * @param account 视图账号
     * @return 主机；无法解析返回 {@code null}
     */
    private String pop3Host(MailboxAccountView account) {
        String explicit = configString(account, "pop3Host");
        if (explicit != null) {
            return explicit;
        }
        String endpoint = StringUtils.trimToNull(account.getEndpoint());
        if (endpoint == null) {
            return null;
        }
        String host = endpoint.replaceFirst("^[a-zA-Z]+://", "").split("/")[0].split(":")[0].toLowerCase();
        if (host.startsWith("smtp.") || host.startsWith("imap.") || host.startsWith("mail.")) {
            return "pop." + host.substring(host.indexOf('.') + 1);
        }
        if (host.matches("\\d{1,3}(\\.\\d{1,3}){3}") || host.equals("localhost") || !host.contains(".")) {
            return host;
        }
        return "pop." + host;
    }

    /**
     * IMAP 端口（收信、凭据校验与连通性探测同一口径）。
     *
     * @param account 视图账号
     * @return 端口
     */
    private int imapPort(MailboxAccountView account) {
        Object explicit = account.getConfig() == null ? null : account.getConfig().get("imapPort");
        if (explicit != null) {
            try {
                int port = Integer.parseInt(String.valueOf(explicit).trim());
                if (port >= PORT_MIN && port <= PORT_MAX) {
                    return port;
                }
            } catch (NumberFormatException ignored) {
                // 落到默认端口
            }
        }
        return ssl(account) ? IMAPS_PORT : IMAP_PORT;
    }

    /**
     * POP3 端口（显式 {@code pop3Port} 优先，缺省按加密推导）。
     *
     * @param account 视图账号
     * @return 端口
     */
    private int pop3Port(MailboxAccountView account) {
        Object explicit = account.getConfig() == null ? null : account.getConfig().get("pop3Port");
        if (explicit != null) {
            try {
                int port = Integer.parseInt(String.valueOf(explicit).trim());
                if (port >= PORT_MIN && port <= PORT_MAX) {
                    return port;
                }
            } catch (NumberFormatException ignored) {
                // 落到默认端口
            }
        }
        return ssl(account) ? 995 : 110;
    }

    /**
     * 是否使用 SSL（未配置时默认 true，与收信入口同口径）。
     *
     * @param account 视图账号
     * @return SSL 返回 {@code true}
     */
    private boolean ssl(MailboxAccountView account) {
        Object ssl = account.getConfig() == null ? null : account.getConfig().get("ssl");
        return ssl == null || Boolean.parseBoolean(String.valueOf(ssl));
    }

    /**
     * 读取配置字符串（不存在返回 {@code null}）。
     *
     * @param account 视图账号
     * @param key     配置键
     * @return 非空字符串；不存在返回 {@code null}
     */
    private String configString(MailboxAccountView account, String key) {
        Object value = account.getConfig() == null ? null : account.getConfig().get(key);
        return value == null ? null : StringUtils.trimToNull(String.valueOf(value));
    }

    /**
     * 关闭连接，忽略异常。
     *
     * @param store 连接
     */
    private void close(Store store) {
        if (store == null || !store.isConnected()) {
            return;
        }
        try {
            store.close();
        } catch (Exception ignored) {
            // 关闭失败不影响校验结果
        }
    }

    /**
     * 取最内层异常信息。
     *
     * @param error 异常
     * @return 非空信息
     */
    private String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        return StringUtils.isBlank(message) ? cause.getClass().getSimpleName() : message;
    }
}
