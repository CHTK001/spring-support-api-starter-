package com.chua.starter.ai.support.chat;

import com.chua.common.support.ai.chat.FollowUpToolOutputImageHandler;
import com.chua.common.support.ai.chat.InlineToolOutputImageHandler;
import com.chua.common.support.ai.chat.TextToolOutputImageHandler;
import com.chua.common.support.ai.chat.ToolOutputContent;
import com.chua.common.support.ai.chat.ToolOutputImageHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 工具结果图片门户：解析、默认处理与配置切换。
 *
 * @author CH
 */
class ToolOutputImageHandlerTest {

    @AfterEach
    void clearProperty() {
        System.clearProperty(ToolOutputImageHandler.CONFIG_PROPERTY);
    }

    @Test
    void parsesTextAndImageParts() {
        String json = "[{\"type\":\"input_text\",\"text\":\"截图如下\"},"
                + "{\"type\":\"input_image\",\"image_url\":\"data:image/png;base64,AAAA\"}]";
        ToolOutputContent.Parsed parsed = ToolOutputContent.parse(json);
        assertEquals("截图如下", parsed.text());
        assertEquals(1, parsed.images().size());
        assertEquals("image/png", parsed.images().get(0).mimeType());
    }

    @Test
    void plainTextHasNoImages() {
        ToolOutputContent.Parsed parsed = ToolOutputContent.parse("工具无输出");
        assertEquals("工具无输出", parsed.text());
        assertFalse(parsed.hasImages());
    }

    @Test
    void defaultHandlerTurnsImagesIntoSafeText() {
        ToolOutputImageHandler handler = ToolOutputImageHandler.create();
        assertInstanceOf(TextToolOutputImageHandler.class, handler);
        assertFalse(handler.supportsInlineImage());
        ToolOutputImageHandler.Result result = handler.adapt(new ToolOutputImageHandler.Context(
                "screenshot", "call-1", "done", List.of(
                new ToolOutputImageHandler.Image("https://example.com/a.png", "image/png")), "gpt"));
        assertTrue(result.text().contains("done"));
        assertTrue(result.text().contains("图片已省略"));
        assertTrue(result.text().contains("https://example.com/a.png"));
        assertTrue(result.followUpImages().isEmpty());
    }

    @Test
    void followUpHandlerMovesImagesToNextMessage() {
        ToolOutputImageHandler.Result result = new FollowUpToolOutputImageHandler().adapt(
                new ToolOutputImageHandler.Context("shot", "call-2", "done", List.of(
                        new ToolOutputImageHandler.Image("https://example.com/b.png", "image/png")), null));
        assertTrue(result.text().contains("图片已移到下一条用户消息"));
        assertEquals(1, result.followUpImages().size());
    }

    @Test
    void inlineHandlerKeepsStructuredParts() {
        ToolOutputImageHandler handler = new InlineToolOutputImageHandler();
        assertTrue(handler.supportsInlineImage());
        ToolOutputContent.Parsed parsed = new ToolOutputContent.Parsed("done",
                List.of(new ToolOutputImageHandler.Image("https://example.com/c.png", "image/png")));
        List<java.util.Map<String, Object>> parts = ToolOutputContent.parts(parsed);
        assertEquals(2, parts.size());
        assertEquals("input_image", parts.get(1).get("type"));
    }

    @Test
    void unknownNameFallsBackToDefault() {
        ToolOutputImageHandler handler = ToolOutputImageHandler.create("not-registered");
        assertEquals(ToolOutputImageHandler.DEFAULT_NAME, handler.name());
    }

    @Test
    void normalizeUsesConfiguredHandler() {
        System.setProperty(ToolOutputImageHandler.CONFIG_PROPERTY, "follow-up-user");
        ToolOutputImageHandler.Result result = ToolOutputImageHandler.normalize(
                new ToolOutputImageHandler.Context("shot", "call-3", "done", List.of(
                        new ToolOutputImageHandler.Image("https://example.com/d.png", "image/png")), null));
        assertEquals(1, result.followUpImages().size());
    }
}
