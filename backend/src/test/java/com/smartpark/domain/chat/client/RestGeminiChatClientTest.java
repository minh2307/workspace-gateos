package com.smartpark.domain.chat.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.ai.provider.AiProvider;
import com.smartpark.ai.provider.AiProviderException;
import com.smartpark.ai.provider.AiProviderRouter;
import com.smartpark.domain.chat.exception.ChatGeminiException;
import com.smartpark.domain.chat.model.ChatGeminiResult;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RestGeminiChatClientTest {
    private final AiProviderRouter router = mock(AiProviderRouter.class);
    private final RestGeminiChatClient client = new RestGeminiChatClient(router, new ObjectMapper());

    @Test void parsesGroundedStructuredResponseFromProviderRouter() {
        when(router.generate(any())).thenReturn(new AiProvider.AiProviderResult("{\"answer\":\"Mở cửa lúc 09:00\",\"grounded\":true,\"citations\":[\"FAQ:1\"]}", "test-model"));
        ChatGeminiResult result = client.answer("system", "prompt", List.of("FAQ:1"), "CHAT-1");
        assertTrue(result.grounded()); assertEquals(List.of("FAQ:1"), result.citations()); assertEquals("test-model", result.model());
    }
    @Test void rejectsExecutableOutput() {
        when(router.generate(any())).thenReturn(new AiProvider.AiProviderResult("{\"answer\":\"SELECT * FROM users\",\"grounded\":true,\"citations\":[\"FAQ:1\"]}", "test-model"));
        assertEquals("AI_INVALID_RESPONSE", assertThrows(ChatGeminiException.class,
                () -> client.answer("system", "prompt", List.of("FAQ:1"), "CHAT-2")).getErrorCode());
    }
    @Test void mapsNonRetryableProviderFailure() {
        when(router.generate(any())).thenThrow(new AiProviderException("AI_AUTHENTICATION_FAILED", "bad key", false));
        assertEquals("AI_AUTHENTICATION_FAILED", assertThrows(ChatGeminiException.class,
                () -> client.answer("system", "prompt", List.of(), "CHAT-3")).getErrorCode());
    }
}
