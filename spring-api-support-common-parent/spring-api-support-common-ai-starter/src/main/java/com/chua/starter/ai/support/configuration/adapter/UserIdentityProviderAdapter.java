package com.chua.starter.ai.support.configuration.adapter;

import com.chua.starter.ai.capability.setting.UserIdentityProvider;
import com.chua.starter.ai.support.util.AiUserContext;
import org.springframework.stereotype.Component;

/**
 * 当前登录用户标识提供者（能力侧契约）的业务侧实现。
 *
 * <p>委托给本模块的 {@link AiUserContext#currentUserId()}；无请求上下文或未登录时返回 {@code null}。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Component
public class UserIdentityProviderAdapter implements UserIdentityProvider {

    @Override
    public String currentUserId() {
        return AiUserContext.currentUserId();
    }

    @Override
    public String requireUserId() {
        return AiUserContext.requireUserId();
    }

    @Override
    public boolean isAdmin() {
        return AiUserContext.isAdmin();
    }
}
