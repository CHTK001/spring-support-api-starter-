package com.chua.starter.ai.support.model;

import com.chua.starter.ai.support.manage.common.ApiErrorCode;
import com.chua.starter.ai.support.manage.common.ApiException;
import com.chua.starter.ai.support.service.AiChatFacadeService;
import com.chua.starter.ai.support.service.impl.AiChatFacadeServiceImpl;
import com.chua.starter.ai.support.stream.ChatStreamOrchestrator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Exercises actual entry points before any dependency can be used.
 *
 * <p>Dependencies are intentionally absent, rather than replaced with fake
 * persistence or model implementations. These tests prove synchronous resource
 * rejection before dependency access; they do not claim database row-count or
 * end-to-end model verification.</p>
 *
 * @author CH
 */
class ChatResourceEntryPointTest {

    /** All transports use prepare before session resolution and message writes. */
    @Test
    void prepareRejectsResourcesBeforeSessionAndMessageDependencies() throws Exception {
        ChatStreamOrchestrator orchestrator = entryPointWithoutDependencies(ChatStreamOrchestrator.class);
        for (String field : List.of("files", "fileIds", "filesMeta", "knowledgeBaseIds")) {
            Map<String, Object> userMessage = Map.of("content", "resource request", field, List.of("resource-1"));
            Map<String, Object> body = Map.of("sessionId", "new-session", "userMessage", userMessage);
            assertNotImplemented(() -> orchestrator.prepare(body));
            assertNotImplemented(() -> orchestrator.prepare(Map.of("content", "resource request",
                    field, List.of("resource-1"))));
        }
    }

    /** Every public facade overload must retain the same early policy. */
    @Test
    void directFacadeCallsRejectResourcesBeforeResolvingClientsOrWritingUsage() throws Exception {
        AiChatFacadeService facade = entryPointWithoutDependencies(AiChatFacadeServiceImpl.class);
        for (String field : List.of("files", "fileIds", "filesMeta", "knowledgeBaseIds", "history")) {
            AiChatRequest request = resourceRequest(field);
            assertAll(field,
                    () -> assertNotImplemented(() -> facade.call(request)),
                    () -> assertNotImplemented(() -> facade.callForResult(request)),
                    () -> assertNotImplemented(() -> facade.prepareConfigured(request)),
                    () -> assertNotImplemented(() -> facade.resume(request, "reply-1", List.of())),
                    () -> assertNotImplemented(() -> facade.stream(request)),
                    () -> assertNotImplemented(() -> facade.stream(request, null)),
                    () -> assertNotImplemented(() -> facade.stream(request, null, null)),
                    () -> assertNotImplemented(() -> facade.stream(request, null, null, null)),
                    () -> assertNotImplemented(() -> facade.stream(request, null, null, null, null)),
                    () -> assertNotImplemented(() -> facade.streamWithUsage(request, null, null, null, null)),
                    () -> assertNotImplemented(() -> facade.streamWithUsage(request, null, null, null, null, null)),
                    () -> assertNotImplemented(() -> facade.streamWithUsage(request, null, null, null, null, null, null)),
                    () -> assertNotImplemented(() -> facade.streamWithUsage(request, null, null, null, null, null, null, null)));
        }
    }

    /** Builds typed resource inputs without manufacturing model output. */
    private static AiChatRequest resourceRequest(String field) {
        AiChatRequest request = new AiChatRequest();
        request.setPrompt("resource request");
        switch (field) {
            case "files" -> request.setFiles(List.of("resource-1"));
            case "fileIds" -> request.setFileIds(List.of("resource-1"));
            case "filesMeta" -> request.setFilesMeta(List.of(Map.of("id", "resource-1")));
            case "knowledgeBaseIds" -> request.setKnowledgeBaseIds(List.of("resource-1"));
            case "history" -> request.setMessages(List.of(Map.of("role", "user", "content", "resource request",
                    "knowledgeBaseIds", List.of("resource-1"))));
            default -> throw new IllegalArgumentException(field);
        }
        return request;
    }

    /** An NPE, deferred callback or ordinary failure result must fail this test. */
    private static void assertNotImplemented(Executable invocation) {
        ApiException failure = assertThrows(ApiException.class, invocation);
        assertEquals(ApiErrorCode.NOT_IMPLEMENTED, failure.getErrorCode());
    }

    /**
     * Uses the real constructor and initialized instance fields, without mocks.
     * Null collaborators are a boundary probe, not a persistence-counter fixture.
     */
    private static <T> T entryPointWithoutDependencies(Class<T> type) throws Exception {
        Constructor<?> constructor = Arrays.stream(type.getDeclaredConstructors())
                .max(Comparator.comparingInt(Constructor::getParameterCount))
                .orElseThrow();
        constructor.setAccessible(true);
        return type.cast(constructor.newInstance(new Object[constructor.getParameterCount()]));
    }
}
