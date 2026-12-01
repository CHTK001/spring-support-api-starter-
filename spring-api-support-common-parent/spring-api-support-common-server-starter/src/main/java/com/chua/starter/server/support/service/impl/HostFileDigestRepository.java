// A31: 含 SQL 语句字面量，属规范允许的数据库访问场景。
package com.chua.starter.server.support.service.impl;

import com.chua.common.support.utils.CollectionUtils;
import com.chua.common.support.utils.DigestUtils;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * 主机文件 MD5 台账的持久化仓库。
 *
 * <p>完整路径保留在 {@code file_key}，以存储提供者和完整路径的 SHA-256 建立固定长度主键，
 * 避免 utf8mb4 下 1024 字符路径超过数据库索引长度上限。摘要命中后仍核对原始身份。</p>
 *
 * <p>台账不可用不阻断文件浏览和上传；明确要求登记指纹的操作必须检查 {@link #save}
 * 的结果，不能把没有持久化的指纹报告为登记成功。</p>
 *
 * @author CH
 * @since 4.0.0.62
 */
@Component
public class HostFileDigestRepository {

    /** 台账表名。 */
    private static final String TABLE = "ms_host_file_digest";

    /** 摘要身份列名。 */
    private static final String DIGEST_KEY = "digest_key";

    /** 存量记录每批回填条数。 */
    private static final int MIGRATION_BATCH_SIZE = 256;

    /** 建表保留完整路径，仅索引固定长度摘要。 */
    private static final String DDL = """
            create table if not exists ms_host_file_digest (
              digest_key char(64) not null,
              bucket varchar(64) not null,
              file_key varchar(1024) not null,
              md5 char(32) not null,
              size bigint not null default 0,
              source varchar(16) not null default 'UPLOAD',
              updated_at bigint not null,
              primary key (digest_key)
            )""";

    /** 日志。 */
    private static final Logger log = LoggerFactory.getLogger(HostFileDigestRepository.class);

    /** 未配置数据源时为空。 */
    private final JdbcTemplate jdbcTemplate;

    /** 表结构就绪后才允许读写。 */
    private volatile boolean ready;

    /**
     * 构造仓库。
     *
     * @param provider JdbcTemplate 提供者
     */
    public HostFileDigestRepository(ObjectProvider<JdbcTemplate> provider) {
        this.jdbcTemplate = provider.getIfAvailable();
    }

    /**
     * 幂等建表并迁移旧的长路径复合主键；失败保留原记录并明确记录原因。
     */
    @PostConstruct
    public void init() {
        ready = false;
        if (jdbcTemplate == null) {
            log.warn("[server] 主机文件指纹台账未配置数据源，指纹登记不可用");
            return;
        }
        try {
            jdbcTemplate.execute(DDL);
            migrateLegacyKey();
            ready = true;
        } catch (Exception failure) {
            log.warn("[server] 主机文件指纹台账初始化失败，指纹登记不可用: {}",
                    failure.getMessage(), failure);
        }
    }

    /**
     * 存量表原地回填摘要，再替换主键；先建立唯一索引，确保分步 DDL 期间身份仍受约束。
     */
    private void migrateLegacyKey() {
        SchemaState schema = readSchema();
        if (!schema.hasDigestKey()) {
            executeSchemaChange("alter table ms_host_file_digest add column digest_key char(64)",
                    SchemaState::hasDigestKey);
        }
        if (!schema.hasDigestKey() || schema.digestKeyNullable()) {
            List<StoredDigest> pending;
            do {
                pending = jdbcTemplate.query("select bucket, file_key, md5, size, source from " + TABLE
                                + " where digest_key is null limit " + MIGRATION_BATCH_SIZE,
                        (rs, row) -> readDigest(rs));
                for (StoredDigest entry : pending) {
                    int updated = jdbcTemplate.update("""
                            update ms_host_file_digest set digest_key = ?
                            where bucket = ? and file_key = ? and digest_key is null
                            """, identity(entry.bucket(), entry.key()), entry.bucket(), entry.key());
                    if (updated != 1) {
                        StoredDigest concurrent = load(identity(entry.bucket(), entry.key()));
                        if (concurrent == null || !concurrent.matches(entry.bucket(), entry.key())) {
                            throw new IllegalStateException("主机文件指纹台账回填失败: " + entry.key());
                        }
                    }
                }
            } while (!pending.isEmpty());
            executeSchemaChange("alter table ms_host_file_digest modify column digest_key char(64) not null",
                    current -> current.hasDigestKey() && !current.digestKeyNullable());
        }
        schema = readSchema();
        if (!schema.digestKeyPrimary()) {
            if (!schema.digestKeyUnique()) {
                executeSchemaChange("create unique index uk_ms_host_file_digest_key on " + TABLE + " (digest_key)",
                        SchemaState::digestKeyUnique);
            }
            schema = readSchema();
            if (schema.hasPrimaryKey() && !schema.digestKeyPrimary()) {
                executeSchemaChange("alter table ms_host_file_digest drop primary key",
                        current -> !current.hasPrimaryKey() || current.digestKeyPrimary());
            }
            if (!readSchema().digestKeyPrimary()) {
                executeSchemaChange("alter table ms_host_file_digest add primary key (digest_key)",
                        SchemaState::digestKeyPrimary);
            }
        }
    }

    /**
     * 多实例同时启动时，只有数据库已达到目标结构才接纳另一实例刚完成的同一步 DDL。
     *
     * @param sql 本台账的结构变更
     * @param completed 目标结构判定
     */
    private void executeSchemaChange(String sql, Predicate<SchemaState> completed) {
        try {
            jdbcTemplate.execute(sql);
        } catch (DataAccessException failure) {
            if (!completed.test(readSchema())) {
                throw failure;
            }
        }
    }

    /**
     * 读取实际列和索引，兼容大小写元数据及上次迁移中断后留下的中间状态。
     *
     * @return 当前表结构
     */
    private SchemaState readSchema() {
        return jdbcTemplate.execute((ConnectionCallback<SchemaState>) connection -> {
            DatabaseMetaData metadata = connection.getMetaData();
            String catalog = connection.getCatalog();
            String schema = connection.getSchema();
            String actualTable = TABLE;
            boolean hasDigestKey = false;
            boolean nullable = true;
            for (String candidate : List.of(TABLE, TABLE.toUpperCase(Locale.ROOT))) {
                boolean found = false;
                try (ResultSet columns = metadata.getColumns(catalog, schema, candidate, null)) {
                    while (columns.next()) {
                        if (!TABLE.equalsIgnoreCase(columns.getString("TABLE_NAME"))) {
                            continue;
                        }
                        found = true;
                        actualTable = columns.getString("TABLE_NAME");
                        if (DIGEST_KEY.equalsIgnoreCase(columns.getString("COLUMN_NAME"))) {
                            hasDigestKey = true;
                            nullable = columns.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls;
                        }
                    }
                }
                if (found) {
                    break;
                }
            }
            Map<Short, String> primary = new TreeMap<>();
            try (ResultSet keys = metadata.getPrimaryKeys(catalog, schema, actualTable)) {
                while (keys.next()) {
                    primary.put(keys.getShort("KEY_SEQ"), keys.getString("COLUMN_NAME"));
                }
            }
            Map<String, Map<Short, String>> indexes = new HashMap<>();
            try (ResultSet keys = metadata.getIndexInfo(catalog, schema, actualTable, true, false)) {
                while (keys.next()) {
                    String column = keys.getString("COLUMN_NAME");
                    if (column != null) {
                        indexes.computeIfAbsent(keys.getString("INDEX_NAME"), ignored -> new TreeMap<>())
                                .put(keys.getShort("ORDINAL_POSITION"), column);
                    }
                }
            }
            boolean digestPrimary = isDigestKeyOnly(primary);
            boolean digestUnique = indexes.values().stream().anyMatch(HostFileDigestRepository::isDigestKeyOnly);
            return new SchemaState(hasDigestKey, nullable, !primary.isEmpty(), digestPrimary, digestUnique);
        });
    }

    /**
     * 判断索引是否只覆盖摘要身份。
     *
     * @param columns 有序索引列
     * @return 是否为摘要单列索引
     */
    private static boolean isDigestKeyOnly(Map<Short, String> columns) {
        return columns.size() == 1 && DIGEST_KEY.equalsIgnoreCase(columns.values().iterator().next());
    }

    /**
     * 写入或更新一条指纹；摘要命中时核对完整路径，避免碰撞覆盖其他文件。
     *
     * @param bucket 存储提供者名
     * @param key 文件完整 key
     * @param md5 小写十六进制指纹
     * @param size 字节数
     * @param source 来源 UPLOAD 或 SERVER
     * @return 指纹是否已持久化
     */
    public boolean save(String bucket, String key, String md5, long size, String source) {
        if (!ready) {
            log.warn("[server] 主机文件指纹登记失败，台账不可用: bucket={} key={}", bucket, key);
            return false;
        }
        try {
            String digestKey = identity(bucket, key);
            StoredDigest existing = load(digestKey);
            if (existing != null) {
                return updateExisting(digestKey, existing, bucket, key, md5, size, source);
            }
            try {
                return jdbcTemplate.update("""
                        insert into ms_host_file_digest (digest_key, bucket, file_key, md5, size, source, updated_at)
                        values (?, ?, ?, ?, ?, ?, ?)
                        """, digestKey, bucket, key, md5, size, source, System.currentTimeMillis()) == 1;
            } catch (DuplicateKeyException concurrentInsert) {
                return updateExisting(digestKey, load(digestKey), bucket, key, md5, size, source);
            }
        } catch (Exception failure) {
            log.warn("[server] 主机文件指纹登记失败: bucket={} key={} reason={}",
                    bucket, key, failure.getMessage(), failure);
            return false;
        }
    }

    /**
     * 更新已核对身份的记录，也处理另一请求刚刚插入同一文件的情况。
     *
     * @param digestKey 摘要主键
     * @param existing 已持久化记录
     * @param bucket 存储提供者名
     * @param key 文件完整 key
     * @param md5 小写十六进制指纹
     * @param size 字节数
     * @param source 来源
     * @return 指纹是否已持久化
     */
    private boolean updateExisting(String digestKey, StoredDigest existing, String bucket, String key,
                                   String md5, long size, String source) {
        if (existing == null || !existing.matches(bucket, key)) {
            throw new IllegalStateException("主机文件指纹台账完整路径不匹配");
        }
        if (Objects.equals(existing.md5(), md5) && existing.size() == size
                && Objects.equals(existing.source(), source)) {
            return true;
        }
        return jdbcTemplate.update("""
                update ms_host_file_digest set md5 = ?, size = ?, source = ?, updated_at = ?
                where digest_key = ? and bucket = ? and file_key = ?
                """, md5, size, source, System.currentTimeMillis(), digestKey, bucket, key) == 1;
    }

    /**
     * 批量查指纹；读取结果必须与请求的存储名及完整路径完全一致。
     *
     * @param bucket 存储提供者名
     * @param keys 文件 key
     * @return key 到 MD5 的映射，无记录的 key 不出现
     */
    public Map<String, String> find(String bucket, Collection<String> keys) {
        Map<String, String> result = new HashMap<>();
        if (!ready || CollectionUtils.isEmpty(keys)) {
            return result;
        }
        Map<String, String> requested = new HashMap<>();
        for (String key : keys) {
            requested.put(identity(bucket, key), key);
        }
        String placeholders = String.join(",", Collections.nCopies(requested.size(), "?"));
        try {
            jdbcTemplate.query("select digest_key, bucket, file_key, md5 from " + TABLE
                    + " where digest_key in (" + placeholders + ")", rs -> {
                        String key = requested.get(rs.getString(DIGEST_KEY));
                        if (Objects.equals(bucket, rs.getString("bucket"))
                                && Objects.equals(key, rs.getString("file_key"))) {
                            result.put(key, rs.getString("md5"));
                        } else {
                            log.warn("[server] 主机文件指纹查询完整路径不匹配: bucket={} key={}", bucket, key);
                        }
                    }, requested.keySet().toArray());
        } catch (Exception failure) {
            log.warn("[server] 主机文件指纹查询失败: bucket={} reason={}", bucket, failure.getMessage(), failure);
        }
        return result;
    }

    /**
     * 文件删除后清理对应台账，不影响已经完成的文件删除。
     *
     * @param bucket 存储提供者名
     * @param key 文件 key
     */
    public void delete(String bucket, String key) {
        if (!ready) {
            return;
        }
        try {
            String digestKey = identity(bucket, key);
            StoredDigest existing = load(digestKey);
            if (existing != null && existing.matches(bucket, key)) {
                jdbcTemplate.update("""
                        delete from ms_host_file_digest where digest_key = ? and bucket = ? and file_key = ?
                        """, digestKey, bucket, key);
            }
        } catch (Exception failure) {
            log.warn("[server] 主机文件指纹删除失败: bucket={} key={}", bucket, key, failure);
        }
    }

    /**
     * 文件改名或移动后同时迁移完整路径及摘要身份。
     *
     * @param bucket 存储提供者名
     * @param from 原 key
     * @param to 新 key
     */
    public void relocate(String bucket, String from, String to) {
        if (!ready || Objects.equals(from, to)) {
            return;
        }
        try {
            String fromDigest = identity(bucket, from);
            StoredDigest existing = load(fromDigest);
            if (existing != null && existing.matches(bucket, from)) {
                jdbcTemplate.update("""
                        update ms_host_file_digest set digest_key = ?, file_key = ?, updated_at = ?
                        where digest_key = ? and bucket = ? and file_key = ?
                        """, identity(bucket, to), to, System.currentTimeMillis(), fromDigest, bucket, from);
            }
        } catch (Exception failure) {
            log.warn("[server] 主机文件指纹迁移失败: bucket={} from={} to={}", bucket, from, to, failure);
        }
    }

    /**
     * 读取摘要主键对应的完整记录。
     *
     * @param digestKey 摘要主键
     * @return 对应记录，无记录时为空
     */
    private StoredDigest load(String digestKey) {
        List<StoredDigest> found = jdbcTemplate.query("select bucket, file_key, md5, size, source from "
                + TABLE + " where digest_key = ?", (rs, row) -> readDigest(rs), digestKey);
        return found.isEmpty() ? null : found.getFirst();
    }

    /**
     * 从 JDBC 结果读取台账记录。
     *
     * @param rs 当前结果行
     * @return 台账记录
     * @throws java.sql.SQLException 列读取失败
     */
    private static StoredDigest readDigest(ResultSet rs) throws java.sql.SQLException {
        return new StoredDigest(rs.getString("bucket"), rs.getString("file_key"), rs.getString("md5"),
                rs.getLong("size"), rs.getString("source"));
    }

    /**
     * 复用底层摘要工具，以提供者长度前缀消除不同身份的字符串拼接歧义。
     *
     * @param bucket 存储提供者名
     * @param key 文件完整 key
     * @return 固定 64 字符主键
     */
    private static String identity(String bucket, String key) {
        return DigestUtils.sha256(bucket.length() + ":" + bucket + key);
    }

    /**
     * 数据库表结构快照。
     *
     * @param hasDigestKey 是否已有摘要列
     * @param digestKeyNullable 摘要列是否可空
     * @param hasPrimaryKey 是否已有主键
     * @param digestKeyPrimary 是否以摘要单列为主键
     * @param digestKeyUnique 是否已有摘要单列唯一索引
     */
    private record SchemaState(boolean hasDigestKey, boolean digestKeyNullable, boolean hasPrimaryKey,
                               boolean digestKeyPrimary, boolean digestKeyUnique) {
    }

    /**
     * 已持久化指纹及原始身份。
     *
     * @param bucket 存储提供者名
     * @param key 文件完整 key
     * @param md5 文件指纹
     * @param size 字节数
     * @param source 指纹来源
     */
    private record StoredDigest(String bucket, String key, String md5, long size, String source) {

        /**
         * 核对原始身份，不能只信摘要或数据库的非区分大小写比较。
         *
         * @param expectedBucket 请求的提供者名
         * @param expectedKey 请求的完整路径
         * @return 是否完全一致
         */
        private boolean matches(String expectedBucket, String expectedKey) {
            return Objects.equals(bucket, expectedBucket) && Objects.equals(key, expectedKey);
        }
    }
}
