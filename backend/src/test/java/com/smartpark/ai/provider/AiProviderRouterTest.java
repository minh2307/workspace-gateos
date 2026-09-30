package com.smartpark.ai.provider;

import com.smartpark.ai.config.AiProviderProperties;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class AiProviderRouterTest {
    @Test void selectsSpringAiOllamaWithoutFallback() {
        AiProviderProperties config = new AiProviderProperties();
        config.setPrimary("spring-ai-ollama");
        config.setFallback("");
        AiProviderRouter router = new AiProviderRouter(config, List.of(
                provider("spring-ai-ollama", new AiProvider.AiProviderResult("{}", "qwen3:4b")),
                provider("gemini", new AiProviderException("SHOULD_NOT_RUN", "unexpected", false))));

        AiProvider.AiProviderResult result = router.generate(request());

        assertEquals("spring-ai-ollama", result.provider());
        assertEquals("qwen3:4b", result.model());
    }

    @Test void ollamaOnlyConfigurationNeverFallsBackOnRetryableFailure() {
        AiProviderProperties config = new AiProviderProperties();
        config.setPrimary("spring-ai-ollama");
        config.setFallback("");
        AiProviderRouter router = new AiProviderRouter(config, List.of(
                provider("spring-ai-ollama", new AiProviderException("OLLAMA_UNAVAILABLE", "offline", true)),
                provider("gemini", new AiProvider.AiProviderResult("{}", "gemini"))));

        assertEquals("OLLAMA_UNAVAILABLE",
                assertThrows(AiProviderException.class, () -> router.generate(request())).getCode());
    }
    @Test void usesFallbackOnlyForRetryableFailure() {
        AiProviderProperties config = new AiProviderProperties(); config.setPrimary("primary"); config.setFallback("fallback");
        AiProvider primary = provider("primary", new AiProviderException("AI_RATE_LIMITED", "limited", true));
        AiProvider fallback = provider("fallback", new AiProvider.AiProviderResult("{}", "fallback-model"));
        AiProviderRouter router = new AiProviderRouter(config, List.of(primary, fallback));
        assertEquals("fallback-model", router.generate(request()).model());
    }
    @Test void neverFallsBackForAuthenticationFailure() {
        AiProviderProperties config = new AiProviderProperties(); config.setPrimary("primary"); config.setFallback("fallback");
        AiProviderRouter router = new AiProviderRouter(config, List.of(provider("primary", new AiProviderException("AI_AUTHENTICATION_FAILED", "bad", false)), provider("fallback", new AiProvider.AiProviderResult("{}", "fallback"))));
        assertEquals("AI_AUTHENTICATION_FAILED", assertThrows(AiProviderException.class, () -> router.generate(request())).getCode());
    }
    private AiProvider provider(String id, Object result) {
        return new AiProvider() {
            public String id() { return id; } public boolean configured() { return true; }
            public AiProviderResult generate(AiProviderRequest request) {
                if (result instanceof RuntimeException error) throw error;
                return (AiProviderResult) result;
            }
        };
    }
    private AiProvider.AiProviderRequest request() { return new AiProvider.AiProviderRequest("system", "prompt", Map.of(), "test"); }
}
