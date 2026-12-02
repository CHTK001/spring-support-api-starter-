package com.chua.starter.ai.support.channel.service;

import com.chua.common.support.spi.ServiceProvider;
import com.chua.starter.ai.support.channel.store.SysAccountChannel;
import com.chua.starter.ai.support.channel.store.SysAccountChannelConnection;
import com.chua.starter.account.common.ApiException;
import com.chua.starter.common.support.channel.AccountChannelAuthManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 渠道签到命令：渠道筛选、凭据变更及逐账号失败隔离均在账号模块内完成。
 *
 * @author CH
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AccountChannelCheckinService {
    /** 当前启用的渠道目录。 */
    private final AccountChannelService channels;
    /** 连接及凭据命令入口。 */
    private final AccountChannelConnectionService connections;

    /**
     * 本轮签到汇总，不向宿主暴露连接凭据。
     * @param channels 具有自动签到能力的渠道数
     * @param accounts 已检查的账号数
     * @param succeeded 成功数
     * @param failed 失败数
     */
    public record CheckinReport(int channels, int accounts, int succeeded, int failed) {
    }

    /**
     * 顺序执行已启用渠道的自动签到，单条失败不影响其余账号。
     * @return 本轮汇总
     */
    public CheckinReport checkinEnabledChannels() {
        int channelCount = 0;
        int accountCount = 0;
        int succeeded = 0;
        int failed = 0;
        for (Map.Entry<String, AccountChannelAuthManager> entry
                : ServiceProvider.of(AccountChannelAuthManager.class).list().entrySet()) {
            String channel = entry.getKey();
            AccountChannelAuthManager manager = entry.getValue();
            if (!manager.supportsCheckin() || !manager.supportsAutoCheckin()) {
                continue;
            }
            channelCount++;
            SysAccountChannel provider = channels.find(channel);
            if (provider == null || !Boolean.TRUE.equals(provider.getEnabled())) {
                continue;
            }
            List<SysAccountChannelConnection> rows = connections.listAll(channel);
            if (rows == null) {
                continue;
            }
            for (SysAccountChannelConnection connection : rows) {
                accountCount++;
                if (connection.getCredentials() == null || connection.getCredentials().isEmpty()) {
                    continue;
                }
                try {
                    Map<String, Object> credentials = new LinkedHashMap<>(connection.getCredentials());
                    Map<String, Object> after = manager.checkin(credentials);
                    if (after != null && after != credentials) {
                        Map<String, Object> merged = new LinkedHashMap<>(after);
                        merged.put("channel", channel);
                        connection.setCredentials(merged);
                        connection.setUpdatedAt(System.currentTimeMillis());
                        connections.update(connection);
                    }
                    succeeded++;
                    log.debug("[ChannelCheckin] 签到完成 channel={} label={}", channel, connection.getLabel());
                } catch (ApiException failure) {
                    failed++;
                    log.warn("[ChannelCheckin] 签到失败 channel={} label={} code={}", channel,
                            connection.getLabel(), failure.getErrorCode() == null
                                    ? "UNKNOWN" : failure.getErrorCode().getCode());
                } catch (Exception failure) {
                    failed++;
                    log.warn("[ChannelCheckin] 签到异常 channel={} label={} type={}", channel,
                            connection.getLabel(), failure.getClass().getSimpleName());
                }
            }
        }
        return new CheckinReport(channelCount, accountCount, succeeded, failed);
    }
}
