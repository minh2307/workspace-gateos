package com.smartpark.ai.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.ai.config.AiProviderProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.client.ResourceAccessException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class SpringAiOllamaProviderTest {
    private ChatClient chatClient;
    private SpringAiOllamaProvider provider;

    @BeforeEach
    void setUp() {
        chatClient = mock(ChatClient.class, RETURNS_DEEP_STUBS);
        AiProviderProperties properties = new AiProviderProperties();
        properties.setOllamaChatModel("qwen3:4b");
        provider = new SpringAiOllamaProvider(chatClient, properties, new ObjectMapper());
    }

    @Test
    void returnsStructuredContentWithProviderMetadata() {
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
                .thenReturn(" {\"answer\":\"Xin chào\"} ");

        AiProvider.AiProviderResult result = provider.generate(request());

        assertEquals("{\"answer\":\"Xin chào\"}", result.text());
        assertEquals("qwen3:4b", result.model());
        assertEquals("spring-ai-ollama", result.provider());
    }

    @Test
    void rejectsBlankProviderResponseWithExactCode() {
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content()).thenReturn("  ");

        AiProviderException failure = assertThrows(AiProviderException.class,
                () -> provider.generate(request()));

        assertEquals("EMPTY_AI_RESPONSE", failure.getCode());
        assertTrue(failure.isRetryable());
        assertEquals("spring-ai-ollama", failure.getProvider());
    }

    @Test
    void rejectsNullProviderResponseWithExactCode() {
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content()).thenReturn(null);

        AiProviderException failure = assertThrows(AiProviderException.class,
                () -> provider.generate(request()));

        assertEquals("EMPTY_AI_RESPONSE", failure.getCode());
    }

    @Test
    void mapsTimeoutToTypedRetryableFailure() {
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
                .thenThrow(new ResourceAccessException("timed out"));

        AiProviderException failure = assertThrows(AiProviderException.class,
                () -> provider.generate(request()));

        assertEquals("AI_PROVIDER_TIMEOUT", failure.getCode());
        assertTrue(failure.isRetryable());
        assertEquals("spring-ai-ollama", failure.getProvider());
    }

    @Test
    void mapsConnectionFailureWithoutLeakingInternalDetails() {
        when(chatClient.prompt().system(anyString()).user(anyString()).call().content())
                .thenThrow(new IllegalStateException("connection refused at internal-host"));

        AiProviderException failure = assertThrows(AiProviderException.class,
                () -> provider.generate(request()));

        assertEquals("OLLAMA_UNAVAILABLE", failure.getCode());
        assertTrue(failure.isRetryable());
        assertFalse(failure.getSafeUserMessage().contains("internal-host"));
    }

    private AiProvider.AiProviderRequest request() {
        return new AiProvider.AiProviderRequest("system", "question",
                Map.of("type", "object"), "request-1");
    }
}
