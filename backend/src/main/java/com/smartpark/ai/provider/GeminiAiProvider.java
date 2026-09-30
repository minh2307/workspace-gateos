package com.smartpark.ai.provider;

import com.smartpark.ai.config.AiProviderProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class GeminiAiProvider implements AiProvider {
    private final AiProviderProperties properties;
    private final RestClient client;
    public GeminiAiProvider(AiProviderProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
        factory.setReadTimeout(Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
        this.client = RestClient.builder().baseUrl(properties.getGeminiBaseUrl()).requestFactory(factory).build();
    }
    @Override public String id() { return "gemini"; }
    @Override public boolean configured() { return !properties.getGeminiApiKey().isBlank() && !properties.getChatModel().isBlank(); }
    @Override @SuppressWarnings("unchecked")
    public AiProviderResult generate(AiProviderRequest request) {
        if (!configured()) throw new AiProviderException("AI_CONFIG_MISSING", "Gemini is not configured", false);
        try {
            Map<?, ?> response = client.post().uri("/models/{model}:generateContent", properties.getChatModel())
                    .header("x-goog-api-key", properties.getGeminiApiKey()).header("X-Request-Id", request.requestId())
                    .contentType(MediaType.APPLICATION_JSON).body(Map.of(
                            "systemInstruction", Map.of("parts", List.of(Map.of("text", request.systemInstruction()))),
                            "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", request.prompt())))),
                            "generationConfig", Map.of("temperature", 0.1, "responseMimeType", "application/json",
                                    "responseJsonSchema", request.responseSchema())))
                    .retrieve().onStatus(s -> s.value() == 401 || s.value() == 403,
                            (q, r) -> { throw new AiProviderException("AI_AUTHENTICATION_FAILED", "Provider authentication failed", false); })
                    .onStatus(s -> s.value() == 429, (q, r) -> { throw new AiProviderException("AI_RATE_LIMITED", "Provider rate limit", true); })
                    .onStatus(s -> s.is5xxServerError(), (q, r) -> { throw new AiProviderException("AI_PROVIDER_UNAVAILABLE", "Provider upstream unavailable", true); })
                    .body(Map.class);
            List<?> candidates = (List<?>) response.get("candidates");
            Map<?, ?> content = (Map<?, ?>) ((Map<?, ?>) candidates.get(0)).get("content");
            String text = String.valueOf(((Map<?, ?>) ((List<?>) content.get("parts")).get(0)).get("text"));
            if (text.isBlank()) throw new IllegalStateException("Empty provider result");
            return new AiProviderResult(text, properties.getChatModel());
        } catch (AiProviderException ex) { throw ex;
        } catch (ResourceAccessException ex) { throw new AiProviderException("AI_PROVIDER_TIMEOUT", "Provider timeout", true, ex);
        } catch (RestClientException | IndexOutOfBoundsException | ClassCastException ex) { throw new AiProviderException("AI_PROVIDER_UNAVAILABLE", "Provider request failed", true, ex); }
    }
}
