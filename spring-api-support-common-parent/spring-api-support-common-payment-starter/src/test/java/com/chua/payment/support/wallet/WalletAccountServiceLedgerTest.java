package com.chua.payment.support.wallet;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.chua.payment.support.configuration.PaymentStockProperties;
import com.chua.payment.support.dto.WalletPayRequest;
import com.chua.payment.support.dto.WalletRechargeDTO;
import com.chua.payment.support.dto.WalletRefundRequest;
import com.chua.payment.support.dto.WalletTransferOpDTO;
import com.chua.payment.support.dto.WalletWithdrawDTO;
import com.chua.payment.support.entity.Merchant;
import com.chua.payment.support.entity.MerchantWalletLimit;
import com.chua.payment.support.entity.WalletAccountLog;
import com.chua.payment.support.enums.MerchantStatus;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.lock.PaymentLockSupport;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.support.mapper.WalletAccountLogMapper;
import com.chua.payment.support.mapper.WalletAccountMapper;
import com.chua.payment.support.service.WalletLimitService;
import com.chua.payment.support.service.impl.WalletAccountServiceImpl;
import com.chua.payment.support.vo.WithdrawLimits;
import com.chua.payment.wallet.WalletLedger;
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

import javax.sql.DataSource;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 钱包写路径切到 utils 内核后的服务层门户测试：经 {@link WalletAccountServiceImpl} 公共方法断言业务结论。
 *
 * <p>真实 MyBatis-Plus + 真实 H2；只替换外部不可控依赖（库=内存库、商户台账=固定商户、
 * 限额=放行、幂等=直接执行，幂等兜底由内核的流水判重负责）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
class WalletAccountServiceLedgerTest {

    private static final long MERCHANT = 1L;

    private static final long USER = 2001L;

    private static final long OTHER = 2002L;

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

    private WalletAccountMapper accountMapper;

    private WalletAccountLogMapper logMapper;

    private WalletAccountServiceImpl service;

    private WalletLedger ledger;

    private final AtomicBoolean walletEnabled = new AtomicBoolean(true);

    @BeforeEach
    void setUp() throws Exception {
        context = new AnnotationConfigApplicationContext(DbConfiguration.class);
        dataSource = context.getBean(DataSource.class);
        accountMapper = context.getBean(WalletAccountMapper.class);
        logMapper = context.getBean(WalletAccountLogMapper.class);
        execute(DDL_ACCOUNT);
        execute(DDL_LOG);
        execute("DELETE FROM pay_wallet_account");
        execute("DELETE FROM pay_wallet_account_log");

        WalletStore store = new WalletMybatisStore(accountMapper, logMapper,
                context.getBean(PlatformTransactionManager.class));
        walletEnabled.set(true);
        // 幂等直接放行：重复单号由内核的流水判重兜底（等价跨实例恢复后的路径）。
        ledger = new WalletLedger(store, merchantId -> walletEnabled.get(), (key, work) -> {
            work.run();
            return true;
        });
        service = new WalletAccountServiceImpl(accountMapper, logMapper, merchantMapper(), limitStub(),
                new PaymentLockSupport(new PaymentStockProperties()), null, null, ledger);
    }

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    @DisplayName("充值：余额增加并写 IN 流水，前后余额正确")
    void rechargeWritesLog() {
        service.recharge(new WalletRechargeDTO(MERCHANT, USER, "RCH001", null,
                new BigDecimal("100.00"), "acc", "充值"));

        assertEquals(new BigDecimal("100.00"), balance());
        List<WalletAccountLog> logs = logs("RECHARGE");
        assertEquals(1, logs.size());
        assertEquals("IN", logs.get(0).getChangeType());
        assertEquals(new BigDecimal("0.00"), logs.get(0).getBalanceBefore());
        assertEquals(new BigDecimal("100.00"), logs.get(0).getBalanceAfter());
    }

    @Test
    @DisplayName("支付：扣减可用余额；余额不足抛业务异常且不动账")
    void payDeductsAndRejectsInsufficient() {
        service.recharge(new WalletRechargeDTO(MERCHANT, USER, "RCH002", null,
                new BigDecimal("70.00"), "acc", null));
        service.pay(new WalletPayRequest(MERCHANT, USER, new BigDecimal("30.00"), "PAY001", "acc", "支付"));
        assertEquals(new BigDecimal("40.00"), balance());

        PaymentException error = assertThrows(PaymentException.class, () -> service.pay(
                new WalletPayRequest(MERCHANT, USER, new BigDecimal("100.00"), "PAY002", "acc", "超额")));
        assertEquals("钱包余额不足", error.getMessage());
        assertEquals(new BigDecimal("40.00"), balance());
        assertEquals(1, logs("PAY").size(), "被拒的支付不应留流水");
    }

    @Test
    @DisplayName("退款：加回可用余额并写 REFUND 流水")
    void refundCreditsBack() {
        service.recharge(new WalletRechargeDTO(MERCHANT, USER, "RCH003", null,
                new BigDecimal("50.00"), "acc", null));

        service.refund(new WalletRefundRequest(MERCHANT, USER, new BigDecimal("5.00"), "REF001", "acc", "退款"));

        assertEquals(new BigDecimal("55.00"), balance());
        assertEquals("IN", logs("REFUND").get(0).getChangeType());
    }

    @Test
    @DisplayName("转账：转出扣减、转入增加，两账户各一条流水")
    void transferMovesMoneyBetweenAccounts() {
        service.recharge(new WalletRechargeDTO(MERCHANT, USER, "RCH004", null,
                new BigDecimal("100.00"), "acc", null));

        service.transfer(new WalletTransferOpDTO(MERCHANT, USER, OTHER, new BigDecimal("30.00"),
                "TRF001", "acc", "转账"));

        assertEquals(new BigDecimal("70.00"), balance());
        assertEquals(new BigDecimal("30.00"), balanceOf(OTHER));
        assertEquals(1, logs("TRANSFER_OUT").size());
        assertEquals(1, logs("TRANSFER_IN").size());
        assertThrows(PaymentException.class, () -> service.transfer(new WalletTransferOpDTO(MERCHANT, USER,
                USER, BigDecimal.ONE, "TRF002", "acc", null)));
    }

    @Test
    @DisplayName("提现冻结→到账确认：可用转冻结，再扣冻结")
    void freezeThenConfirm() {
        service.recharge(new WalletRechargeDTO(MERCHANT, USER, "RCH005", null,
                new BigDecimal("100.00"), "acc", null));

        service.freezeForWithdraw(new WalletWithdrawDTO(MERCHANT, USER, "WDW001", null,
                new BigDecimal("60.00"), "6225000000000000", "招商银行", null, "acc", null));
        assertEquals(new BigDecimal("40.00"), balance());
        assertEquals(new BigDecimal("60.00"), frozen());

        service.confirmWithdraw(MERCHANT, USER, "WDW001", new BigDecimal("60.00"));
        assertEquals(new BigDecimal("0.00"), frozen());
        WalletAccountLog confirm = logs("WITHDRAW_CONFIRM").get(0);
        assertEquals(new BigDecimal("60.00"), confirm.getBalanceBefore());
        assertEquals(new BigDecimal("0.00"), confirm.getBalanceAfter());
    }

    @Test
    @DisplayName("冻结→取消：冻结全额退回可用，重复取消被拒")
    void freezeThenCancel() {
        service.recharge(new WalletRechargeDTO(MERCHANT, USER, "RCH006", null,
                new BigDecimal("50.00"), "acc", null));
        service.freezeForWithdraw(new WalletWithdrawDTO(MERCHANT, USER, "WDW002", null,
                new BigDecimal("20.00"), "6225000000000001", null, null, "acc", null));

        service.cancelWithdraw(new com.chua.payment.support.dto.WalletCancelWithdrawRequest(MERCHANT, USER,
                "WDW002", new BigDecimal("20.00"), "取消提现"));

        assertEquals(new BigDecimal("50.00"), balance());
        assertEquals(new BigDecimal("0.00"), frozen());
        PaymentException error = assertThrows(PaymentException.class, () -> service.cancelWithdraw(
                new com.chua.payment.support.dto.WalletCancelWithdrawRequest(MERCHANT, USER,
                        "WDW002", new BigDecimal("20.00"), "再次取消")));
        assertEquals("提现已取消，请勿重复操作", error.getMessage());
    }

    @Test
    @DisplayName("提现失败退还：重复调用只加回一次（内核流水判重兜底）")
    void refundWithdrawIsIdempotent() {
        service.recharge(new WalletRechargeDTO(MERCHANT, USER, "RCH007", null,
                new BigDecimal("10.00"), "acc", null));

        service.refundWithdraw(MERCHANT, USER, "WDW003", new BigDecimal("30.00"));
        service.refundWithdraw(MERCHANT, USER, "WDW003", new BigDecimal("30.00"));

        assertEquals(new BigDecimal("40.00"), balance());
        assertEquals(1, logs("WITHDRAW_REFUND").size());
    }

    @Test
    @DisplayName("直接提现：扣减可用余额并写 WITHDRAW 流水")
    void withdrawDirectlyDeducts() {
        service.recharge(new WalletRechargeDTO(MERCHANT, USER, "RCH008", null,
                new BigDecimal("20.00"), "acc", null));

        service.withdraw(new WalletWithdrawDTO(MERCHANT, USER, "WDW004", null,
                new BigDecimal("5.00"), "6225000000000002", null, null, "acc", null));

        assertEquals(new BigDecimal("15.00"), balance());
        assertEquals(1, logs("WITHDRAW").size());
    }

    @Test
    @DisplayName("商户未启用钱包：动账被拒且余额不变")
    void merchantWithoutWalletIsRejected() {
        service.recharge(new WalletRechargeDTO(MERCHANT, USER, "RCH009", null,
                new BigDecimal("10.00"), "acc", null));
        walletEnabled.set(false);

        PaymentException error = assertThrows(PaymentException.class, () -> service.pay(
                new WalletPayRequest(MERCHANT, USER, BigDecimal.ONE, "PAY009", "acc", null)));

        assertEquals("商户未启用钱包功能", error.getMessage());
        assertEquals(new BigDecimal("10.00"), balance());
    }

    @Test
    @DisplayName("读路径与写路径一致：getAccount 返回内核快照的余额")
    void getAccountReadsThroughLedger() {
        service.recharge(new WalletRechargeDTO(MERCHANT, USER, "RCH010", null,
                new BigDecimal("88.88"), "acc", null));

        assertEquals(new BigDecimal("88.88"), service.getAccount(MERCHANT, USER).availableBalance());
        assertThrows(PaymentException.class, () -> service.getAccount(MERCHANT, 999999L));
    }

    // ------------------------------------------------------------------ 辅助

    private BigDecimal balance() {
        return balanceOf(USER);
    }

    private BigDecimal balanceOf(long userId) {
        return service.getAccount(MERCHANT, userId).availableBalance();
    }

    private BigDecimal frozen() {
        return service.getAccount(MERCHANT, USER).frozenBalance();
    }

    private List<WalletAccountLog> logs(String bizType) {
        return logMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<WalletAccountLog>()
                .eq(WalletAccountLog::getBizType, bizType));
    }

    private void execute(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private MerchantMapper merchantMapper() {
        Merchant merchant = new Merchant();
        merchant.setStatus(MerchantStatus.ACTIVE.getCode());
        merchant.setPaymentWalletEnabled(true);
        return (MerchantMapper) Proxy.newProxyInstance(MerchantMapper.class.getClassLoader(),
                new Class<?>[]{MerchantMapper.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "selectById":
                            return merchant;
                        case "toString":
                            return "stub-merchant-mapper";
                        case "hashCode":
                            return System.identityHashCode(proxy);
                        case "equals":
                            return proxy == args[0];
                        default:
                            return null;
                    }
                });
    }

    private WalletLimitService limitStub() {
        return new WalletLimitService() {
            @Override
            public MerchantWalletLimit getLimit(Long merchantId) {
                return null;
            }

            @Override
            public WithdrawLimits resolveWithdrawLimits(Long merchantId) {
                return null;
            }

            @Override
            public void saveOrUpdate(MerchantWalletLimit limit) {
            }

            @Override
            public void validateRechargeLimit(Long merchantId, Long userId, BigDecimal amount) {
            }

            @Override
            public void validateWithdrawLimit(Long merchantId, Long userId, BigDecimal amount) {
            }

            @Override
            public void validateTransferLimit(Long merchantId, Long userId, BigDecimal amount) {
            }

            @Override
            public void validateBalanceLimit(Long merchantId, Long userId, BigDecimal currentBalance,
                                             BigDecimal addAmount) {
            }
        };
    }

    /**
     * 最小 MyBatis-Plus 上下文：真实 H2 数据源 + Mapper 扫描 + 事务管理器。
     */
    @Configuration
    @MapperScan("com.chua.payment.support.mapper")
    static class DbConfiguration {

        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource("jdbc:h2:mem:wallet_service;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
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
