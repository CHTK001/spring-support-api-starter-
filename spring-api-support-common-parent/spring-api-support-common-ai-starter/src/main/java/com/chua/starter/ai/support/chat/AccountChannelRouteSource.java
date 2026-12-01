package com.chua.starter.ai.support.chat;

import com.chua.common.support.ai.chat.route.RouteTarget;
import com.chua.starter.common.support.channel.ChannelRouteCatalog;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 把账号模块提供的渠道路由目录接入 AI 的 {@link ChannelRouteSource}。
 *
 * <p>只依赖底层契约 {@link ChannelRouteCatalog}；账号模块未装配时目录缺失，
 * 返回空路由而不是启动失败。</p>
 *
 * @author CH
 */
@Component
@RequiredArgsConstructor
public class AccountChannelRouteSource implements ChannelRouteSource {

    /** 渠道路由契约；账号模块未装配时为空。 */
    private final ObjectProvider<ChannelRouteCatalog> catalogs;

    @Override
    public String name() {
        return "account";
    }

    @Override
    public int order() {
        return 0;
    }

    @Override
    public Map<String, RouteTarget> routes(String ownerScope) {
        ChannelRouteCatalog catalog = catalogs.getIfAvailable();
        return catalog == null ? Map.of() : catalog.routes(ownerScope);
    }
}
