package com.chua.starter.ai.support.configuration.agent;

import com.chua.common.support.ai.agent.Agent;

import java.io.IOException;
import java.nio.file.Path;

/** Business attachment of workspace-owned state to native Agent runtimes.
 * @author CH */
public final class AgentRuntimeStateConfigurer {

    /** Utility class. */
    private AgentRuntimeStateConfigurer() {
    }

    /**
     * Attaches business retention policy only to a runtime advertising native sessions.
     *
     * @param agent selected runtime
     * @param workspace authorized existing workspace
     */
    public static void configure(Agent agent, String workspace) {
        if (!agent.supportedFeatures().contains("native-session")) return;
        if (workspace == null || workspace.isBlank()) {
            throw new IllegalArgumentException("Native Agent persistence requires an authorized workspace");
        }
        try {
            agent.runtimeStateProvider(new WorkspaceAgentRuntimeStateProvider(Path.of(workspace)));
        } catch (IOException failure) {
            throw new IllegalStateException("Native Agent workspace state is unavailable");
        }
    }
}
