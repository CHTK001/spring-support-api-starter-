package com.chua.starter.account.configuration;

import com.chua.starter.account.manage.event.AccountEventController;
import com.chua.starter.account.manage.event.AccountEventSseService;
import com.chua.starter.account.manage.event.AccountRealtimeEventListener;
import com.chua.starter.account.manage.event.CredentialRealtimeService;
import com.chua.starter.account.manage.controller.AccountAppKeyController;
import com.chua.starter.account.manage.controller.AccountAkSkController;
import com.chua.starter.account.manage.controller.AccountOpenApiProbeController;
import com.chua.starter.account.manage.support.AccountApiCredentialFilter;
import com.chua.starter.account.manage.controller.AccountController;
import com.chua.starter.account.manage.controller.AccountCookieController;
import com.chua.starter.account.manage.controller.AccountCreditConfigController;
import com.chua.starter.account.manage.controller.AccountSecretController;
import com.chua.starter.account.manage.controller.AccountMockDraftController;
import com.chua.starter.account.manage.mapper.SysAccountAppKeyMapper;
import com.chua.starter.account.manage.migration.LegacyAppKeyMigrator;
import com.chua.starter.account.manage.security.AccountSecretCodec;
import com.chua.starter.account.manage.service.impl.SysAccountAppKeyServiceImpl;
import com.chua.starter.account.manage.service.impl.SysAccountAkSkServiceImpl;
import com.chua.starter.account.manage.service.impl.SysAccountCookieServiceImpl;
import com.chua.starter.account.manage.service.impl.SysAccountCreditConfigServiceImpl;
import com.chua.starter.account.manage.service.impl.SysAccountSecretServiceImpl;
import com.chua.starter.account.manage.service.impl.ManageAccountServiceImpl;
// 邮件域契约实现（依赖 email-starter 的 MailboxCredentialResolver / MailboxAccountSelection，
// 该 jar 未随 194 exploded 部署；旧部署亦未装配，待宿主补齐 email-starter 后恢复）
// import com.chua.starter.account.manage.mailbox.MailboxAccountSelectionAdapter;
// import com.chua.starter.account.manage.mailbox.MailboxCredentialResolverAdapter;
import com.chua.starter.account.manage.service.impl.SysLoginAccountServiceImpl;
import com.chua.starter.account.manage.support.AccountApiExceptionAdvice;
import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

import javax.sql.DataSource;

/**
 * 账号与凭据模块自动配置。
 *
 * <p>宿主引入 {@code spring-api-support-common-account-starter} 即获得：</p>
 * <ul>
 *   <li>账号管理：统一账号的增删改查、密钥加密、归属隔离与引用校验</li>
 *   <li>凭据管理：AK/SK、AppKey、Cookie、密码与第三方登录账号</li>
 *   <li>账号页统一 SSE 事件推送</li>
 * </ul>
 *
 * <p><b>归属口径</b>：渠道管理、渠道持久层与客户端归
 * {@code spring-api-support-common-ai-starter}；模板与消息收发归
 * {@code spring-api-support-common-message-starter}。本模块不依赖其它业务模块实现。</p>
 *
 * <p>扫描口径按类白名单固定，避免宿主 classpath 上还有兄弟模块时装配结果漂移。</p>
 *
 * @author CH
 * @since 4.0.0.58
 */
@Slf4j
@AutoConfiguration
@ComponentScan(
        basePackages = {
                // 统一账号与凭据管理：/api/accounts、/api/accounts/ak-sk、/api/accounts/app-key
                "com.chua.starter.account.manage"
        },
        useDefaultFilters = false,
        includeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = {
                        AccountController.class,
                        AccountAppKeyController.class,
                        AccountAkSkController.class,
                        AccountOpenApiProbeController.class,
                        AccountCookieController.class,
                        AccountCreditConfigController.class,
                        AccountSecretController.class,
                        AccountMockDraftController.class,
                        ManageAccountServiceImpl.class,
                        SysAccountAppKeyServiceImpl.class,
                        SysAccountAkSkServiceImpl.class,
                        AccountApiCredentialFilter.class,
                        SysAccountCookieServiceImpl.class,
                        SysAccountCreditConfigServiceImpl.class,
                        SysAccountSecretServiceImpl.class,
                        // 统一登录账号（system 的 LoginAccountThirdPartyBridge 按类型依赖）
                        SysLoginAccountServiceImpl.class,
                        AccountSecretCodec.class,
                        AccountApiExceptionAdvice.class,
                        // 账号页统一 SSE 事件推送（manage.event 归 manage 包扫描覆盖）
                        AccountEventController.class,
                        AccountEventSseService.class,
                        // 凭据实时推送：变更广播 + 5 秒静默统计（SSE + Socket 双通道）
                        CredentialRealtimeService.class,
                        // 消息模块实时事件桥接：新邮件/新短信经 SSE 推送到账号页
                        AccountRealtimeEventListener.class,
                        // 邮件域契约实现：把账号台账映射成邮件域视图并交付凭据（email-starter 声明契约）。
                        // 暂不装配：194 exploded 部署的 lib 里没有 spring-support-email-starter，
                        // 解析 includeFilters 时会 NoClassDefFoundError(MailboxCredentialResolver) 导致整个宿主启动失败。
                        // 宿主补齐 email-starter 后取消下面两行注释即可恢复（源码与功能均保留）。
                        // MailboxCredentialResolverAdapter.class,
                        // MailboxAccountSelectionAdapter.class
                })
)
@MapperScan({
        // 统一账号持久化
        "com.chua.starter.account.manage.mapper"
})
public class AccountAutoConfiguration {

    /**
     * 构造方法。
     *
     * <p>启动日志留下可检索锚点，便于排查「账号/凭据能力是否被装配」。</p>
     */
    public AccountAutoConfiguration() {
        log.info("[account] 账号与凭据模块已装配：账号管理 /api/accounts、AK/SK、AppKey、Cookie 与账号事件推送");
    }

    /**
     * 历史 OAuth AppKey 迁移：把 {@code sys_app_key} 的存量数据加密迁入
     * {@code sys_account_app_key}，按 app_key 幂等。
     *
     * @param dataSource   数据源
     * @param appKeyMapper 统一 AppKey 映射器
     * @param secretCodec  凭据编解码器
     * @return 迁移执行器
     */
    @Bean
    public LegacyAppKeyMigrator legacyAppKeyMigrator(DataSource dataSource,
                                                     SysAccountAppKeyMapper appKeyMapper,
                                                     AccountSecretCodec secretCodec) {
        return new LegacyAppKeyMigrator(dataSource, appKeyMapper, secretCodec);
    }
}
