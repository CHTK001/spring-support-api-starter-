package com.chua.payment.support.wallet;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.chua.payment.support.mapper.WalletAccountLogMapper;
import com.chua.payment.support.mapper.WalletAccountMapper;
import com.chua.payment.wallet.WalletAccountSnapshot;
import com.chua.payment.wallet.WalletBizTypes;
import com.chua.payment.wallet.WalletLogEntry;
import com.chua.payment.wallet.WalletStore;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.LocalCacheScope;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.annotation.MapperScan;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link WalletMybatisStore} 门户测试：真实 MyBatis-Plus + 真实 H2（MySQL 模式）跑条件更新与事务。
 *
 * <p>只替换外部不可控依赖（把 MySQL 换成内存库），SQL 形状、Mapper、条件更新与事务边界全部走产品代码。
 * H2 只在 test scope，不进生产部署。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
class WalletMybatisStoreTest {

    private static final long MERCHANT = 1L;

    private static final long USER = 1001L;

    /** 与 `V2.0__init_all_payment.sql` 同列同类型，只去掉 H2 不支持的 ENGINE/COMMENT/ON UPDATE。 */
    private static final String DDL_ACCOUNT = """
            CREATE TABLE IF NOT EXISTS pay_wallet_account (
              pay_wallet_account_id BIGINT PRIMARY KEY AUTO_INCREMENT,
              pay_wallet_account_merchant_id BIGINT NOT NULL,
              pay_wallet_account_user_id BIGINT NOT NULL,
              pay_wallet_account_available_balance DECIMAL(18,2) NOT NULL DEFAULT 0,
              pay_wallet_account_frozen_balance DECIMAL(18,2) NOT NULL DEFAULT 0,
              pay_wallet_account_coupon_frozen_amount DECIMAL(18,2) NOT NULL DEFAULT 0,
              pay_wallet_account_version INT NOT NULL DEFAULT 0,
              pay_wallet_account_status TINYINT NOT NULL DEFAULT 1,
              pay_wallet_account_created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
              pay_wallet_account_updated_at DATETIME DEFAULT CURRENT_TIMESTAMP,
              CONSTRAINT uk_pay_wallet_account_merchant_user
                UNIQUE (pay_wallet_account_merchant_id, pay_wallet_account_user_id)
            )""";

    private static final String DDL_LOG = """
            CREATE TABLE IF NOT EXISTS pay_wallet_account_log (
              pay_wallet_account_log_id BIGINT PRIMARY KEY AUTO_INCREMENT,
              pay_wallet_account_log_merchant_id BIGINT NOT NULL,
              pay_wallet_account_log_user_id BIGINT NOT NULL,
              pay_wallet_account_log_biz_type VARCHAR(32) NOT NULL,
              pay_wallet_account_log_biz_no VARCHAR(64) NOT NULL,
              pay_wallet_account_log_change_type VARCHAR(16) NOT NULL,
              pay_wallet_account_log_change_amount DECIMAL(18,2) NOT NULL,
              pay_wallet_account_log_balance_before DECIMAL(18,2) NOT NULL,
              pay_wallet_account_log_balance_after DECIMAL(18,2) NOT NULL,
              pay_wallet_account_log_operator VARCHAR(100) DEFAULT NULL,
              pay_wallet_account_log_remark VARCHAR(500) DEFAULT NULL,
              pay_wallet_account_log_created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
              CONSTRAINT uk_pay_wallet_log_merchant_user_biz
                UNIQUE (pay_wallet_account_log_merchant_id, pay_wallet_account_log_user_id,
                        pay_wallet_account_log_biz_type, pay_wallet_account_log_biz_no)
            )""";

    private AnnotationConfigApplicationContext context;

    private DataSource dataSource;

    private WalletStore store;

    private WalletAccountMapper accountMapper;

    private WalletAccountLogMapper logMapper;

    @BeforeEach
    void setUp() throws Exception {
        context = new AnnotationConfigApplicationContext(DbConfiguration.class);
        dataSource = context.getBean(DataSource.class);
        accountMapper = context.getBean(WalletAccountMapper.class);
        logMapper = context.getBean(WalletAccountLogMapper.class);
        store = new WalletMybatisStore(accountMapper, logMapper,
                context.getBean(PlatformTransactionManager.class));
        execute(DDL_ACCOUNT);
        execute(DDL_LOG);
        execute("DELETE FROM pay_wallet_account");
        execute("DELETE FROM pay_wallet_account_log");
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    @DisplayName("开户幂等：重复调用只产生一行，且返回同一账户")
    void createIfAbsentKeepsSingleRow() {
        WalletAccountSnapshot first = store.requireOrCreate(MERCHANT, USER);
        WalletAccountSnapshot second = store.requireOrCreate(MERCHANT, USER);

        assertEquals(first.id(), second.id());
        assertEquals(1, accountMapper.selectCount(null).intValue());
        assertEquals(WalletAccountSnapshot.STATUS_ENABLED, first.status());
        assertEquals(new BigDecimal("0.00"), first.availableBalance());
        assertEquals(new BigDecimal("0.00"), first.frozenBalance());
    }

    @Test
    @DisplayName("可用余额加/减：返回库内变更后快照")
    void addAvailableUpdatesBalance() {
        store.requireOrCreate(MERCHANT, USER);

        WalletAccountSnapshot added = store.addAvailable(MERCHANT, USER, new BigDecimal("100.00"))
                .orElseThrow();
        assertEquals(new BigDecimal("100.00"), added.availableBalance());

        WalletAccountSnapshot deducted = store.addAvailable(MERCHANT, USER, new BigDecimal("-30.50"))
                .orElseThrow();
        assertEquals(new BigDecimal("69.50"), deducted.availableBalance());
    }

    @Test
    @DisplayName("扣到负数被拒：返回空且余额不变")
    void deductBeyondBalanceReturnsEmpty() {
        store.requireOrCreate(MERCHANT, USER);
        store.addAvailable(MERCHANT, USER, new BigDecimal("5.00")).orElseThrow();

        Optional<WalletAccountSnapshot> result = store.addAvailable(MERCHANT, USER, new BigDecimal("-6.00"));

        assertTrue(result.isEmpty());
        assertEquals(new BigDecimal("5.00"), store.find(MERCHANT, USER).orElseThrow().availableBalance());
    }

    @Test
    @DisplayName("冻结与解冻往返：可用→冻结→可用，余额归位")
    void freezeAndUnfreezeRoundTrip() {
        store.requireOrCreate(MERCHANT, USER);
        store.addAvailable(MERCHANT, USER, new BigDecimal("100.00")).orElseThrow();

        WalletAccountSnapshot frozen = store.moveAvailableToFrozen(MERCHANT, USER, new BigDecimal("60.00"))
                .orElseThrow();
        assertEquals(new BigDecimal("40.00"), frozen.availableBalance());
        assertEquals(new BigDecimal("60.00"), frozen.frozenBalance());

        WalletAccountSnapshot restored = store.moveFrozenToAvailable(MERCHANT, USER, new BigDecimal("60.00"))
                .orElseThrow();
        assertEquals(new BigDecimal("100.00"), restored.availableBalance());
        assertEquals(new BigDecimal("0.00"), restored.frozenBalance());
    }

    @Test
    @DisplayName("冻结不足被拒：可用余额不够时返回空")
    void freezeBeyondAvailableReturnsEmpty() {
        store.requireOrCreate(MERCHANT, USER);
        store.addAvailable(MERCHANT, USER, new BigDecimal("10.00")).orElseThrow();

        assertTrue(store.moveAvailableToFrozen(MERCHANT, USER, new BigDecimal("30.00")).isEmpty());
        assertEquals(new BigDecimal("10.00"), store.find(MERCHANT, USER).orElseThrow().availableBalance());
    }

    @Test
    @DisplayName("扣冻结：冻结不足返回空，足够时扣减并可再次成功")
    void deductFrozenRequiresEnough() {
        store.requireOrCreate(MERCHANT, USER);
        store.addAvailable(MERCHANT, USER, new BigDecimal("100.00")).orElseThrow();
        store.moveAvailableToFrozen(MERCHANT, USER, new BigDecimal("50.00")).orElseThrow();

        assertTrue(store.deductFrozen(MERCHANT, USER, new BigDecimal("51.00")).isEmpty());

        WalletAccountSnapshot after = store.deductFrozen(MERCHANT, USER, new BigDecimal("50.00")).orElseThrow();
        assertEquals(new BigDecimal("0.00"), after.frozenBalance());
        assertEquals(new BigDecimal("50.00"), after.availableBalance());
    }

    @Test
    @DisplayName("流水：写入后可按业务类型+单号命中，不同单号不命中")
    void appendAndLookupLog() {
        store.requireOrCreate(MERCHANT, USER);
        assertFalse(store.hasLog(MERCHANT, USER, WalletBizTypes.RECHARGE, "RCH001"));

        store.appendLog(new WalletLogEntry(MERCHANT, USER, WalletBizTypes.RECHARGE, "RCH001",
                WalletBizTypes.CHANGE_IN, new BigDecimal("100.00"), new BigDecimal("0.00"),
                new BigDecimal("100.00"), "acc", "充值"));

        assertTrue(store.hasLog(MERCHANT, USER, WalletBizTypes.RECHARGE, "RCH001"));
        assertFalse(store.hasLog(MERCHANT, USER, WalletBizTypes.RECHARGE, "RCH002"));
        assertEquals(1, logMapper.selectCount(null).intValue());
    }

    @Test
    @DisplayName("事务边界：余额变更后抛异常，余额与流水一起回滚")
    void transactionRollsBackBalanceAndLog() {
        store.requireOrCreate(MERCHANT, USER);

        assertThrows(IllegalStateException.class, () -> store.inTransaction(() -> {
            store.addAvailable(MERCHANT, USER, new BigDecimal("10.00")).orElseThrow();
            store.appendLog(new WalletLogEntry(MERCHANT, USER, WalletBizTypes.RECHARGE, "RCH-RB",
                    WalletBizTypes.CHANGE_IN, new BigDecimal("10.00"), new BigDecimal("0.00"),
                    new BigDecimal("10.00"), "acc", "回滚用例"));
            throw new IllegalStateException("模拟下游失败");
        }));

        assertEquals(new BigDecimal("0.00"), store.find(MERCHANT, USER).orElseThrow().availableBalance(),
                "余额必须随事务回滚");
        assertEquals(0, logMapper.selectCount(null).intValue(), "流水必须随事务回滚");
    }

    @Test
    @DisplayName("事务提交：变更与流水同时落库")
    void transactionCommitsBoth() {
        store.requireOrCreate(MERCHANT, USER);
        WalletAccountSnapshot after = store.inTransaction(() -> {
            WalletAccountSnapshot snapshot = store.addAvailable(MERCHANT, USER, new BigDecimal("8.00")).orElseThrow();
            store.appendLog(new WalletLogEntry(MERCHANT, USER, WalletBizTypes.RECHARGE, "RCH-OK",
                    WalletBizTypes.CHANGE_IN, new BigDecimal("8.00"), new BigDecimal("0.00"),
                    new BigDecimal("8.00"), "acc", "提交用例"));
            return snapshot;
        });

        assertEquals(new BigDecimal("8.00"), after.availableBalance());
        assertEquals(1, logMapper.selectCount(null).intValue());
        // 事务模板可直接复用，证明装配的是同一个事务管理器
        TransactionTemplate template = new TransactionTemplate(
                context.getBean(PlatformTransactionManager.class));
        assertEquals(Boolean.TRUE, template.execute(status -> store.hasLog(MERCHANT, USER,
                WalletBizTypes.RECHARGE, "RCH-OK")));
    }

    @Test
    @DisplayName("并发开户：两线程同时开户只留一行，唯一键兜底后回读同一账户")
    void concurrentCreateKeepsSingleRow() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Long> a = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return store.requireOrCreate(MERCHANT, USER).id();
            });
            Future<Long> b = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return store.requireOrCreate(MERCHANT, USER).id();
            });
            start.countDown();
            long idA = a.get(10, TimeUnit.SECONDS);
            long idB = b.get(10, TimeUnit.SECONDS);
            assertEquals(idA, idB);
            assertEquals(1, accountMapper.selectCount(null).intValue());
        } finally {
            pool.shutdownNow();
        }
    }

    private void execute(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    /**
     * 最小 MyBatis-Plus 上下文：真实 H2 数据源 + Mapper 扫描 + 事务管理器。
     *
     * <p>用 core 的 {@link MybatisSqlSessionFactoryBuilder} 而不是 Spring 版工厂，
     * 避免为一个测试引入 `mybatis-plus-spring`；Mapper 经 {@link SqlSessionTemplate} 绑定，
     * 因此会和 `TransactionTemplate` 用同一个连接，事务语义与生产一致。
     * 一级缓存设为 STATEMENT，避免同一会话读到旧余额。</p>
     */
    @Configuration
    @MapperScan("com.chua.payment.support.mapper")
    static class DbConfiguration {

        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource("jdbc:h2:mem:wallet_store;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource dataSource) {
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setLocalCacheScope(LocalCacheScope.STATEMENT);
            configuration.setEnvironment(new Environment("test", new SpringManagedTransactionFactory(), dataSource));
            configuration.addMapper(WalletAccountMapper.class);
            configuration.addMapper(WalletAccountLogMapper.class);
            return new MybatisSqlSessionFactoryBuilder().build(configuration);
        }

        @Bean
        SqlSessionTemplate sqlSessionTemplate(SqlSessionFactory sqlSessionFactory) {
            return new SqlSessionTemplate(sqlSessionFactory);
        }

        @Bean
        PlatformTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }
    }
}
