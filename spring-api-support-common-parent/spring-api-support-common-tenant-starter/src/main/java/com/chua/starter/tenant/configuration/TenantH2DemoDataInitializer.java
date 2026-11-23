package com.chua.starter.tenant.configuration;

import com.chua.starter.system.event.H2DemoInitEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * h2 演示库中租户侧表（sys_tenant / sys_tenant_service）的 schema 与种子初始化。
 * <p>
 * 监听 system 模块发布的 {@link H2DemoInitEvent}：租户表归 tenant 模块所有，
 * 建表、补列与演示种子均由本模块自理，system 模块不再直写租户表。
 * </p>
 * <p>
 * 语义与原 H2DataInitializer/DataSeeder 保持一致：
 * rebuild（本次启动重建了演示库）时先删表再建表并写入演示租户；
 * scripted（沿用建表脚本）时仅保底建表与补列，不重复播种。
 * </p>
 *
 * @since 4.0.0.51
 * @author CH
 */
@Profile("h2")
public class TenantH2DemoDataInitializer implements ApplicationListener<H2DemoInitEvent> {

    private static final Logger log = LoggerFactory.getLogger(TenantH2DemoDataInitializer.class);

    private final JdbcTemplate jdbc;

    /**
     * 构造租户 h2 演示数据初始化器。
     *
     * @param jdbc JDBC 模板
     */
    public TenantH2DemoDataInitializer(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void onApplicationEvent(H2DemoInitEvent event) {
        boolean rebuild = event.isRebuild();
        if (rebuild) {
            drop("DROP TABLE IF EXISTS sys_tenant_service");
            drop("DROP TABLE IF EXISTS sys_tenant");
        }
        // 租户表（列集与 tenant 实体对齐；旧库缺列时由下方 alter 补齐）
        safe("CREATE TABLE IF NOT EXISTS sys_tenant (" +
            "sys_tenant_id VARCHAR(64) PRIMARY KEY," +
            "sys_tenant_name VARCHAR(200), sys_tenant_username VARCHAR(100)," +
            "sys_tenant_password VARCHAR(255), sys_tenant_sign VARCHAR(500)," +
            "sys_tenant_corporation VARCHAR(200), sys_tenant_delete INT DEFAULT 0," +
            "sys_tenant_status INT DEFAULT 0, sys_tenant_contact VARCHAR(100)," +
            "sys_tenant_phone VARCHAR(50), sys_tenant_address VARCHAR(500)," +
            "sys_tenant_email VARCHAR(200), sys_tenant_code VARCHAR(100)," +
            "sys_tenant_gid VARCHAR(100), sys_tenant_home_url VARCHAR(500)," +
            "sys_tenant_remark VARCHAR(500)," +
            "create_name VARCHAR(255), create_by INT, create_time datetime, update_time datetime," +
            "update_name VARCHAR(255), update_by INT)");
        // 补齐旧库缺列
        alter("ALTER TABLE sys_tenant ADD COLUMN IF NOT EXISTS sys_tenant_username VARCHAR(100)");
        alter("ALTER TABLE sys_tenant ADD COLUMN IF NOT EXISTS sys_tenant_password VARCHAR(200)");
        alter("ALTER TABLE sys_tenant ADD COLUMN IF NOT EXISTS sys_tenant_sign VARCHAR(200)");
        alter("ALTER TABLE sys_tenant ADD COLUMN IF NOT EXISTS sys_tenant_corporation VARCHAR(200)");
        alter("ALTER TABLE sys_tenant ADD COLUMN IF NOT EXISTS sys_tenant_gid VARCHAR(100)");
        alter("ALTER TABLE sys_tenant ADD COLUMN IF NOT EXISTS sys_tenant_home_url VARCHAR(500)");
        // 租户服务关联表
        safe("CREATE TABLE IF NOT EXISTS sys_tenant_service (sys_tenant_service_id BIGINT AUTO_INCREMENT PRIMARY KEY, sys_tenant_id BIGINT," +
            " sys_service_id BIGINT, sys_service_name VARCHAR(200), sys_service_code VARCHAR(100), sys_service_status INT DEFAULT 1, creat" +
            "e_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        alter("ALTER TABLE sys_tenant_service ADD COLUMN IF NOT EXISTS create_name VARCHAR(100)");
        alter("ALTER TABLE sys_tenant_service ADD COLUMN IF NOT EXISTS sys_tenant_service_valid_time TIMESTAMP");
        alter("ALTER TABLE sys_tenant_service ADD COLUMN IF NOT EXISTS create_by INT");
        alter("ALTER TABLE sys_tenant_service ADD COLUMN IF NOT EXISTS update_by INT");
        alter("ALTER TABLE sys_tenant_service ADD COLUMN IF NOT EXISTS update_time TIMESTAMP");
        alter("ALTER TABLE sys_tenant_service ADD COLUMN IF NOT EXISTS update_name VARCHAR(100)");

        if (rebuild) {
            safe("DELETE FROM sys_tenant");
            // [P3C 1.4 豁免] 拼接值为代码内常量/已校验，无外部输入
            safe("INSERT INTO sys_tenant (sys_tenant_id, sys_tenant_name, sys_tenant_username, sys_tenant_status, sys_tenant_cont" +
                "act, sys_tenant_phone, sys_tenant_email, sys_tenant_remark) VALUES " +
                "('T001','字节跳动','bytetech',0,'张管理','13900000001','bd@example.com','总部')," +
                "('T002','阿里巴巴集团','aligroup',1,'李管理','13900000002','ali@example.com','已到期')," +
                "('T003','腾讯科技','tencent',1,'王管理','13900000003','tencent@example.com','已禁用')");
        }
        log.info("[TenantH2初始化] 租户演示表与种子就绪（rebuild={}）", rebuild);
    }

    /**
     * 执行写入语句，失败不阻断启动。
     *
     * @param sql SQL，不允许为 null
     */
    private void safe(String sql) {
        try {
            jdbc.update(sql);
        } catch (Exception e) {
            log.warn("[TenantH2初始化] 跳过: {} | {}", sql.substring(0, Math.min(60, sql.length())), e.getMessage());
        }
    }

    /**
     * 执行 DDL，失败不阻断启动。
     *
     * @param sql SQL，不允许为 null
     */
    private void alter(String sql) {
        try {
            jdbc.execute(sql);
        } catch (Exception e) {
            log.warn("[TenantH2初始化] DDL失败: {} | {}", sql.substring(0, Math.min(60, sql.length())), e.getMessage());
        }
    }

    /**
     * 执行删表，失败不阻断启动。
     *
     * @param sql SQL，不允许为 null
     */
    private void drop(String sql) {
        try {
            jdbc.execute(sql);
        } catch (Exception e) {
            log.warn("[TenantH2初始化] 删表失败: {} | {}", sql, e.getMessage());
        }
    }
}
