package com.chua.starter.ai.support.configuration.adapter;

import com.chua.starter.ai.capability.setting.UserContextRunner;
import com.chua.starter.ai.support.util.AiUserContext;
import com.chua.starter.oauth.client.support.user.UserResume;
import org.springframework.stereotype.Component;

/**
 * 能力侧用户上下文执行器（{@link UserContextRunner}）的业务侧适配器。
 *
 * <p>委托给 {@link AiUserContext#runWith(UserResume, Runnable)}，让能力模块可在指定 userId 下构建按用户隔离的实例。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Component
public class UserContextRunnerAdapter implements UserContextRunner {

    @Override
    public void runWith(String userId, Runnable task) {
        if (userId == null || userId.isBlank()) {
            task.run();
            return;
        }
        AiUserContext.runWith(new UserResume().setUserId(userId), task);
    }

    @Override
    public Object capture() {
        return AiUserContext.currentUser();
    }

    @Override
    public Runnable wrap(Object context, Runnable task) {
        UserResume user = context instanceof UserResume resume ? resume : null;
        return () -> AiUserContext.runWith(user, task);
    }
}
