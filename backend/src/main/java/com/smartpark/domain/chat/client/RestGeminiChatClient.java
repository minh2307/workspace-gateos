package com.smartpark.domain.chat.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.ai.provider.AiProvider;
import com.smartpark.ai.provider.AiProviderException;
import com.smartpark.ai.provider.AiProviderRouter;
import com.smartpark.domain.chat.exception.ChatGeminiException;
import com.smartpark.domain.chat.exception.RetryableChatGeminiException;
import com.smartpark.domain.chat.model.ChatGeminiResult;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Kept under the old bean name for binary compatibility; requests now go through AiProviderRouter. */
@Component
public class RestGeminiChatClient implements GeminiChatClient {
    private final AiProviderRouter providers;
    private final ObjectMapper mapper;
    public RestGeminiChatClient(AiProviderRouter providers, ObjectMapper mapper) { this.providers = providers; this.mapper = mapper; }

    @Override @Retry(name = "aiChat") @CircuitBreaker(name = "aiChat")
    public ChatGeminiResult answer(String systemInstruction, String prompt, List<String> allowedSources, String requestId) {
        try {
            AiProvider.AiProviderResult result = providers.generate(new AiProvider.AiProviderRequest(systemInstruction, prompt, schema(), requestId));
            return extract(result.text(), result.model(), result.provider(), allowedSources);
        } catch (AiProviderException ex) {
            if (ex.isRetryable()) {
                throw new RetryableChatGeminiException(ex.getCode(), ex.getMessage(), ex.getProvider(),
                        ex.getSafeUserMessage(), ex);
            }
            throw new ChatGeminiException(ex.getCode(), ex.getMessage(), false, ex.getProvider(),
                    ex.getSafeUserMessage(), ex);
        }
    }
    @Override public String modelName() { return providers.primaryId(); }

    private Map<String, Object> schema() {
        return Map.of("type", "object", "additionalProperties", false,
                "required", List.of("answer", "grounded", "citations"),
                "properties", Map.of("answer", Map.of("type", "string", "minLength", 1, "maxLength", 4000),
                        "grounded", Map.of("type", "boolean"), "citations", Map.of("type", "array", "maxItems", 10,
                                "items", Map.of("type", "string", "maxLength", 160))));
    }
    private ChatGeminiResult extract(String text, String model, String provider, List<String> allowedSources) {
        try {
            JsonNode output = mapper.readTree(text);
            String answer = sanitize(output.path("answer").asText());
            if (answer.isBlank() || answer.length() > 4000) throw new IllegalStateException();
            String lower = answer.toLowerCase(Locale.ROOT);
            if (lower.contains("```") || lower.matches("(?s).*\\b(select|insert|update|delete|drop|truncate|alter)\\b.*")) throw new IllegalStateException();
            Set<String> allowed = new LinkedHashSet<>(allowedSources); List<String> citations = new ArrayList<>();
            output.path("citations").forEach(node -> { if (allowed.contains(node.asText())) citations.add(node.asText()); });
            return new ChatGeminiResult(answer, output.path("grounded").asBoolean(false) && !citations.isEmpty(),
                    List.copyOf(citations), 0, 0, model, provider);
        } catch (Exception ex) { throw new ChatGeminiException("AI_INVALID_RESPONSE", "AI response is not valid grounded JSON", ex); }
    }
    private String sanitize(String value) {
        return value.replaceAll("(?is)<script[^>]*>.*?</script>", "")
                .replaceAll("(?i)(api[_ -]?key|password|jwt|secret)\\s*[:=]\\s*\\S+", "$1: [REDACTED]").trim();
    }
}
