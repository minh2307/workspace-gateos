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
public class OpenAiProvider implements AiProvider {
    private final AiProviderProperties properties; private final RestClient client;
    public OpenAiProvider(AiProviderProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(properties.getRequestTimeoutSeconds())); factory.setReadTimeout(Duration.ofSeconds(properties.getRequestTimeoutSeconds()));
        client = RestClient.builder().baseUrl(properties.getOpenaiBaseUrl()).requestFactory(factory).build();
    }
    @Override public String id() { return "openai"; }
    @Override public boolean configured() { return !properties.getOpenaiApiKey().isBlank() && !properties.getChatModel().isBlank(); }
    @Override @SuppressWarnings("unchecked") public AiProviderResult generate(AiProviderRequest request) {
        if (!configured()) throw new AiProviderException("AI_CONFIG_MISSING", "OpenAI is not configured", false);
        try {
            Map<?, ?> response = client.post().uri("/chat/completions").header("Authorization", "Bearer " + properties.getOpenaiApiKey())
                    .header("X-Request-Id", request.requestId()).contentType(MediaType.APPLICATION_JSON).body(Map.of(
                            "model", properties.getChatModel(), "temperature", 0.1,
                            "messages", List.of(Map.of("role", "system", "content", request.systemInstruction()), Map.of("role", "user", "content", request.prompt())),
                            "response_format", Map.of("type", "json_schema", "json_schema", Map.of("name", "smartpark_response", "strict", true, "schema", request.responseSchema()))))
                    .retrieve().onStatus(s -> s.value() == 401 || s.value() == 403, (q,r) -> { throw new AiProviderException("AI_AUTHENTICATION_FAILED", "Provider authentication failed", false); })
                    .onStatus(s -> s.value() == 429, (q,r) -> { throw new AiProviderException("AI_RATE_LIMITED", "Provider rate limit", true); })
                    .onStatus(s -> s.is5xxServerError(), (q,r) -> { throw new AiProviderException("AI_PROVIDER_UNAVAILABLE", "Provider upstream unavailable", true); }).body(Map.class);
            Map<?, ?> message = (Map<?, ?>) ((Map<?, ?>) ((List<?>) response.get("choices")).get(0)).get("message");
            String text = String.valueOf(message.get("content")); if (text.isBlank()) throw new IllegalStateException("Empty provider result");
            return new AiProviderResult(text, properties.getChatModel());
        } catch (AiProviderException ex) { throw ex;
        } catch (ResourceAccessException ex) { throw new AiProviderException("AI_PROVIDER_TIMEOUT", "Provider timeout", true, ex);
        } catch (RestClientException | IndexOutOfBoundsException | ClassCastException ex) { throw new AiProviderException("AI_PROVIDER_UNAVAILABLE", "Provider request failed", true, ex); }
    }
}
