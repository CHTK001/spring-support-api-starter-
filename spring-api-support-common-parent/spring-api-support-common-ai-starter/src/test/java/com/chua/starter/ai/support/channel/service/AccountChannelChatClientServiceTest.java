package com.chua.starter.ai.support.channel.service;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.chua.common.support.ai.chat.ChatCall;
import com.chua.common.support.ai.chat.ChatClient;
import com.chua.common.support.ai.chat.aggregate.MultiKeyChatClient;
import com.chua.common.support.ai.chat.DecisionsProtocol;
import com.chua.starter.ai.support.channel.mapper.ChannelHealthLogMapper;
import com.chua.starter.ai.support.channel.mapper.ChannelHealthMapper;
import com.chua.starter.ai.support.channel.mapper.SysAccountChannelConnectionMapper;
import com.chua.starter.ai.support.channel.mapper.SysAccountChannelMapper;
import com.chua.starter.ai.support.channel.mapper.SysAccountChannelModelMapper;
import com.chua.starter.ai.support.channel.store.ChannelHealth;
import com.chua.starter.ai.support.channel.store.ChannelHealthLog;
import com.chua.starter.ai.support.channel.store.SysAccountChannel;
import com.chua.starter.ai.support.channel.store.SysAccountChannelConnection;
import com.chua.starter.ai.support.channel.store.SysAccountChannelModel;
import com.chua.starter.ai.support.channel.support.AccountChannelManagementIdentity;
import com.chua.starter.account.common.ApiException;
import com.chua.starter.common.support.channel.ChannelManagementIdentity;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 真实 H2、MyBatis 与客户端 SPI 验证渠道供给契约，不调用外部模型。
 * @author CH
 */
class AccountChannelChatClientServiceTest {
    /** 实际数据库会话。 */
    private SqlSession session;
    /** 实际渠道 Mapper。 */
    private SysAccountChannelMapper channels;
    /** 实际模型 Mapper。 */
    private SysAccountChannelModelMapper models;
    /** 被测供给服务。 */
    private AccountChannelChatClientService service;
    /** 使用同一真实目录的决策客户端供给。 */
    private AccountChannelDecisionClientService decisions;

    /** 按实体列元数据创建独立真实测试库。 */
    @BeforeEach
    void setup() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        for (Class<?> entity : List.of(SysAccountChannel.class, SysAccountChannelModel.class,
                SysAccountChannelConnection.class, ChannelHealth.class, ChannelHealthLog.class)) {
            List<String> columns = new ArrayList<>();
            for (var field : entity.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                TableField column = field.getAnnotation(TableField.class);
                TableId id = field.getAnnotation(TableId.class);
                if (column == null && id == null) {
                    continue;
                }
                String name = column == null ? id.value() : column.value();
                String type = field.getType() == Boolean.class ? "BOOLEAN" : Number.class.isAssignableFrom(field.getType()) ? "BIGINT" : "VARCHAR(10000)";
                columns.add(name + " " + type);
            }
            jdbc.execute("CREATE TABLE " + entity.getAnnotation(TableName.class).value() + " (" + String.join(",", columns) + ")");
        }
        var configuration = new MybatisConfiguration();
        configuration.setEnvironment(new Environment("test", new JdbcTransactionFactory(), dataSource));
        for (Class<?> mapper : List.of(SysAccountChannelMapper.class, SysAccountChannelModelMapper.class,
                SysAccountChannelConnectionMapper.class, ChannelHealthMapper.class, ChannelHealthLogMapper.class)) configuration.addMapper(mapper);
        session = new MybatisSqlSessionFactoryBuilder().build(configuration).openSession(true);
        channels = session.getMapper(SysAccountChannelMapper.class);
        models = session.getMapper(SysAccountChannelModelMapper.class);
        var events = new StaticApplicationContext();
        var channelService = new AccountChannelService(channels, models, session.getMapper(SysAccountChannelConnectionMapper.class), events,
                new AccountChannelManagementIdentity(events.getBeanProvider(ChannelManagementIdentity.class)));
        service = new AccountChannelChatClientService(channelService, new AccountChannelModelService(models, events),
                new AccountChannelConnectionService(session.getMapper(SysAccountChannelConnectionMapper.class), channelService, events),
                new AccountChannelHealthService(session.getMapper(ChannelHealthMapper.class), session.getMapper(ChannelHealthLogMapper.class)),
                new AccountChannelConcurrencyService(channelService));
        decisions = new AccountChannelDecisionClientService(channelService, new AccountChannelModelService(models, events));
    }

    /** 释放真实 JDBC 会话。 */
    @AfterEach
    void close() { if (session != null) session.close(); }

    /** 同名模型按渠道取客户端，且每次独立构建、认证头不丢。 */
    @Test
    void modelIdentityAndClientStateAreIndependent() {
        insert("one", "https://one.example/v1");
        insert("two", "https://two.example/v1");
        try (var first = service.create("one", "same-model", "_sys", null);
             var second = service.create("two", "same-model", "_sys", null)) {
            assertNotSame(first, second);
            // create() 返回并发准入装饰器（JDK 代理），不是裸 MultiKey 客户端
            assertInstanceOf(ChatClient.class, first);
            assertFalse(first instanceof MultiKeyChatClient);
            // 委托：设置仍来自底层 MultiKey 客户端
            assertEquals("https://one.example/v1", first.getSetting().getBaseUrl());
            assertEquals("https://two.example/v1", second.getSetting().getBaseUrl());
            assertEquals("api-key", first.getSetting().getAuthHeader());
            assertEquals("", first.getSetting().getAuthPrefix());
            // 限流装饰：等待预算入口与准入句柄都由包装器接管
            assertSame(first, first.concurrencyWaitMillis(0));
            try (ChatCall call = first.openCall()) {
                assertNotNull(call);
            }
        }
    }

    /** 停用渠道或模型不再供给，不能落到另一渠道同名模型。 */
    @Test
    void disabledChannelOrModelFailsClosed() {
        insert("one", "https://one.example/v1");
        var channel = channels.selectById("one");
        channel.setEnabled(false); channels.updateById(channel);
        assertThrows(ApiException.class, () -> service.create("one", "same-model", "_sys", null));
        channel.setEnabled(true); channels.updateById(channel);
        var model = models.selectById("same-model"); model.setEnabled(false); models.updateById(model);
        assertThrows(ApiException.class, () -> service.create("one", "same-model", "_sys", null));
    }

    /** 决策协议及渠道身份独立于模型名称，每次供给都创建独立状态。 */
    @Test
    void decisionClientsKeepIndependentChannelSettings() {
        insertDecision("one", "https://one.example/v1");
        insertDecision("two", "https://two.example/v1");
        try (var first = decisions.client("one", "same-model");
             var second = decisions.client("two", "same-model");
             var repeated = decisions.client("one", "same-model")) {
            assertNotNull(first);
            assertNotNull(second);
            assertNotNull(repeated);
            assertNotSame(first, second);
            assertNotSame(first, repeated);
            assertEquals("https://one.example/v1", first.getSetting().getBaseUrl());
            assertEquals("https://two.example/v1", second.getSetting().getBaseUrl());
            assertEquals("same-model", first.getModel());
            assertEquals(DecisionsProtocol.OPENAI, first.getSetting().getProtocol());
            assertEquals("api-key", first.getSetting().getAuthHeader());
            assertEquals("", first.getSetting().getAuthPrefix());
            assertEquals(2500L, first.getSetting().getTimeoutMillis());
            assertEquals("channel-one", first.getSetting().getExtraHeaders().get("X-Decision-Source"));
        }
    }

    /** 禁用渠道或显式模型后不能用另一个渠道同名模型兜底。 */
    @Test
    void decisionSelectionRejectsDisabledAndMissingBindings() {
        insertDecision("one", "https://one.example/v1");
        insertDecision("two", "https://two.example/v1");
        assertNull(decisions.client("one", "missing-model"));
        var channel = channels.selectById("one");
        channel.setEnabled(false);
        channels.updateById(channel);
        assertNull(decisions.client("one", "same-model"));
        assertEquals(List.of("two"), decisions.candidates().stream().map(row -> row.get("provider_id")).toList());
        channel.setEnabled(true);
        channels.updateById(channel);
        models.update(new LambdaUpdateWrapper<SysAccountChannelModel>()
                .eq(SysAccountChannelModel::getProviderId, "one")
                .eq(SysAccountChannelModel::getModel, "same-model")
                .set(SysAccountChannelModel::getEnabled, false));
        assertNull(decisions.client("one", "same-model"));
        assertNull(decisions.client("one"));
    }

    /** 非法协议和超时应关闭供给，不能静默更换端点或恢复默认值。 */
    @Test
    void invalidDecisionTransportSettingsFailClosed() {
        insertDecision("one", "https://one.example/v1");
        var channel = channels.selectById("one");
        channel.setExtra(Map.of("decision_protocol", "unknown"));
        channels.updateById(channel);
        assertNull(decisions.client("one", "same-model"));
        channel.setExtra(Map.of("decision_protocol", "openai", "decision_timeout_millis", 0));
        channels.updateById(channel);
        assertNull(decisions.client("one", "same-model"));
    }

    /** @param id 渠道身份 @param url 决策接口基础地址 */
    private void insertDecision(String id, String url) {
        insert(id, url);
        var channel = channels.selectById(id);
        channel.setPlatform("decisions");
        channel.setExtra(Map.of("decision_protocol", "openai", "decision_model", "same-model",
                "decision_timeout_millis", 2500, "auth_header", "api-key", "auth_prefix", "",
                "custom_headers", Map.of("X-Decision-Source", "channel-" + id)));
        channels.updateById(channel);
    }

    /** @param id 渠道标识 @param url 上游地址 */
    private void insert(String id, String url) {
        var channel = new SysAccountChannel(); channel.setProviderId(id); channel.setName(id);
        channel.setEnabled(true); channel.setPlatform("free-channel"); channel.setBaseUrl(url);
        channel.setAuthScheme("api_key"); channel.setCredentials(Map.of("api_key", "acceptance-key"));
        channel.setExtra(Map.of("auth_header", "api-key", "auth_prefix", "")); channels.insert(channel);
        var model = new SysAccountChannelModel(); model.setProviderId(id); model.setModel("same-model"); model.setEnabled(true); models.insert(model);
    }
}
