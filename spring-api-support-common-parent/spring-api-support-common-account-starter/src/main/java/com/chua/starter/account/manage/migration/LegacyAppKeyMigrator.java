package com.chua.starter.account.manage.migration;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chua.starter.account.manage.mapper.SysAccountAppKeyMapper;
import com.chua.starter.account.manage.security.AccountSecretCodec;
import com.chua.starter.account.manage.store.SysAccountAppKey;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

/**
 * 将历史 {@code sys_app_key} 一次性迁入统一凭据表 {@code sys_account_app_key}。
 *
 * <p>旧表的 secret 是明文，统一表要求 {@code enc:} 密文；这里用账号模块的
 * {@link AccountSecretCodec} 加密后写入。迁移按 app_key 幂等，旧表不存在或
 * 已迁移时自动跳过，不阻塞启动。</p>
 *
 * @author CH
 * @since 4.0.0.61
 */
@Slf4j
@RequiredArgsConstructor
public class LegacyAppKeyMigrator implements ApplicationRunner {

    /**
     * 旧表名
     */
    private static final String LEGACY_TABLE = "sys_app_key";

    private final DataSource dataSource;
    private final SysAccountAppKeyMapper appKeyMapper;
    private final AccountSecretCodec secretCodec;

    @Override
    public void run(ApplicationArguments args) {
        try (Connection connection = dataSource.getConnection()) {
            if (!tableExists(connection)) {
                return;
            }
            int copied = 0;
            try (Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery("SELECT * FROM " + LEGACY_TABLE)) {
                ResultSetMetaData meta = rs.getMetaData();
                while (rs.next()) {
                    if (intValue(value(rs, "sys_app_key_delete"), 0) != 0) {
                        continue;
                    }
                    String appKey = stringValue(value(rs, "app_key"));
                    if (appKey == null || appKey.isBlank()) {
                        continue;
                    }
                    Long exists = appKeyMapper.selectCount(Wrappers.<SysAccountAppKey>lambdaQuery()
                            .eq(SysAccountAppKey::getAppKey, appKey));
                    if (exists != null && exists > 0) {
                        continue;
                    }
                    SysAccountAppKey key = new SysAccountAppKey();
                    long now = System.currentTimeMillis();
                    key.setAppKeyId(UUID.randomUUID().toString().replace("-", ""));
                    key.setName(defaultName(stringValue(value(rs, "sys_app_key_name")), appKey));
                    key.setAppKey(appKey);
                    String secret = stringValue(value(rs, "sys_app_key_secret"));
                    key.setSecret(secret == null || secret.startsWith("enc:")
                            ? secret : secretCodec.encrypt(secret));
                    Integer userId = intValue(value(rs, "sys_user_id"), null);
                    key.setOwner(userId == null ? null : String.valueOf(userId));
                    key.setStatus(intValue(value(rs, "sys_app_key_status"), 1));
                    Long expireSeconds = longValue(value(rs, "sys_app_key_expire_time"), null);
                    Integer validDays = intValue(value(rs, "sys_app_key_valid_days"), null);
                    if (expireSeconds != null && expireSeconds > 0) {
                        key.setExpireAt(expireSeconds * 1000L);
                    } else if (validDays != null && validDays > 0) {
                        key.setExpireAt(now + validDays * 86_400_000L);
                    }
                    key.setIpWhitelist(stringValue(value(rs, "sys_app_key_ip_whitelist")));
                    key.setScope(stringValue(value(rs, "sys_app_key_scope")));
                    key.setGrantTypes(stringValue(value(rs, "sys_app_key_grant_types")));
                    key.setRedirectUris(stringValue(value(rs, "sys_app_key_redirect_uris")));
                    key.setDeleted(0);
                    key.setCreatedAt(now);
                    key.setUpdatedAt(now);
                    appKeyMapper.insert(key);
                    copied++;
                }
            }
            if (copied > 0) {
                log.info("[account] 已迁移 {} 条历史 AppKey 到 sys_account_app_key", copied);
            }
        } catch (Exception e) {
            log.warn("[account] 历史 AppKey 迁移跳过: {}", e.getMessage());
        }
    }

    /**
     * 旧表是否存在。
     *
     * @param connection 数据库连接
     * @return 存在返回 true
     * @throws SQLException 元数据读取失败
     */
    private static boolean tableExists(Connection connection) throws SQLException {
        try (ResultSet rs = connection.getMetaData().getTables(
                connection.getCatalog(), null, LEGACY_TABLE, new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    /**
     * 读取列值；旧表可能缺少后加的列，缺列返回 null。
     *
     * @param rs     结果集
     * @param column 列名
     * @return 值
     */
    private static Object value(ResultSet rs, String column) {
        try {
            return rs.getObject(column);
        } catch (SQLException e) {
            return null;
        }
    }

    private static String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Integer intValue(Object value, Integer defaultValue) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value != null) {
            try {
                return Integer.valueOf(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private static Long longValue(Object value, Long defaultValue) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.valueOf(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private static String defaultName(String name, String appKey) {
        return name == null || name.isBlank() ? "legacy:" + appKey : name;
    }
}
