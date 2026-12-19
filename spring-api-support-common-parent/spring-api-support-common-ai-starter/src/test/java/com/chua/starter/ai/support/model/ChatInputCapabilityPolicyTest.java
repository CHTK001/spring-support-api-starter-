package com.chua.starter.ai.support.model;

import com.chua.starter.ai.support.manage.common.ApiErrorCode;
import com.chua.starter.ai.capability.error.AiCapabilityException;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Contract tests for the fail-closed chat resource policy.
 *
 * <p>These tests deliberately stop at the transport/facade contract.  They do
 * not fabricate a model response or pretend that file extraction/RAG exists.</p>
 */
class ChatInputCapabilityPolicyTest {

    @Test
    void textOnlyRequestsRemainCompatible() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("content", "hello");
        body.put("userMessage", Map.of(
                "content", "hello",
                "files", List.of(),
                "filesMeta", List.of(),
                "knowledgeBaseIds", List.of()));
        assertDoesNotThrow(() -> ChatInputCapabilityPolicy.requireSupportedTransport(body));

        AiChatRequest request = new AiChatRequest();
        request.setPrompt("hello");
        request.setMessages(List.of(Map.of("role", "user", "content", "hello")));
        request.setFiles(List.of());
        request.setFileIds(List.of());
        request.setFilesMeta(List.of());
        request.setKnowledgeBaseIds(List.of());
        assertDoesNotThrow(() -> ChatInputCapabilityPolicy.requireSupportedRequest(request));
    }

    @Test
    void nonEmptyTransportResourcesFailBeforePersistence() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sessionId", "s1");
        body.put("userMessage", Map.of("content", "summarize", "fileIds", List.of("upload/path.txt")));

        AiCapabilityException failure = assertThrows(AiCapabilityException.class,
                () -> ChatInputCapabilityPolicy.requireSupportedTransport(body));
        assertEquals(ApiErrorCode.NOT_IMPLEMENTED, failure.getErrorCode());
    }

    @Test
    void nonEmptyFacadeResourcesFailClosed() {
        AiChatRequest request = new AiChatRequest();
        request.setPrompt("search this");
        request.setKnowledgeBaseIds(List.of("kb-1"));

        AiCapabilityException failure = assertThrows(AiCapabilityException.class,
                () -> ChatInputCapabilityPolicy.requireSupportedRequest(request));
        assertEquals(ApiErrorCode.NOT_IMPLEMENTED, failure.getErrorCode());
    }

    @Test
    void malformedResourceFieldIsRejectedAsInvalidInput() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("filesMeta", "must-be-an-array");

        AiCapabilityException failure = assertThrows(AiCapabilityException.class,
                () -> ChatInputCapabilityPolicy.requireSupportedTransport(body));
        assertEquals(ApiErrorCode.INVALID_PARAM, failure.getErrorCode());
    }

    @Test
    void messageResourcesAreCheckedEvenWhenTopLevelIsEmpty() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userMessage", Map.of("content", "x", "files", List.of("f-1")));

        AiCapabilityException failure = assertThrows(AiCapabilityException.class,
                () -> ChatInputCapabilityPolicy.requireSupportedTransport(body));
        assertEquals(ApiErrorCode.NOT_IMPLEMENTED, failure.getErrorCode());
    }

    @Test
    void messageHistoryResourcesAreCheckedByFacadeContract() {
        AiChatRequest request = new AiChatRequest();
        request.setMessages(List.of(Map.of("role", "user", "content", "x",
                "filesMeta", List.of(Map.of("id", "f-1")))));

        AiCapabilityException failure = assertThrows(AiCapabilityException.class,
                () -> ChatInputCapabilityPolicy.requireSupportedRequest(request));
        assertEquals(ApiErrorCode.NOT_IMPLEMENTED, failure.getErrorCode());
    }
}
