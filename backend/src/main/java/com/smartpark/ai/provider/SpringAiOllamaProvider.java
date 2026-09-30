package com.smartpark.ai.provider;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.ai.config.AiProviderProperties;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.client.ResourceAccessException;

/** Local Ollama provider implemented through Spring AI's provider-neutral ChatClient. */
@Component
public class SpringAiOllamaProvider implements AiProvider {
    private static final String ID = "spring-ai-ollama";
    private static final String UNAVAILABLE_MESSAGE =
            "Trợ lý AI cục bộ đang tạm thời không khả dụng. Vui lòng thử lại sau.";

    private final ChatClient chatClient;
    private final AiProviderProperties properties;
    private final ObjectMapper mapper;

    @Autowired
    public SpringAiOllamaProvider(ChatClient.Builder builder, AiProviderProperties properties, ObjectMapper mapper) {
        this(builder.build(), properties, mapper);
    }

    SpringAiOllamaProvider(ChatClient chatClient, AiProviderProperties properties, ObjectMapper mapper) {
        this.chatClient = chatClient;
        this.properties = properties;
        this.mapper = mapper;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean configured() {
        return properties.getOllamaChatModel() != null && !properties.getOllamaChatModel().isBlank();
    }

    @Override
    public AiProviderResult generate(AiProviderRequest request) {
        if (!configured()) {
            throw failure("AI_CONFIG_MISSING", "Ollama model is not configured", false,
                    "Cấu hình model AI cục bộ chưa đầy đủ.", null);
        }

        try {
            String schema = mapper.writeValueAsString(request.responseSchema());
            String system = request.systemInstruction()
                    + "\n\nReturn one valid JSON object only. Do not use Markdown fences."
                    + " The JSON must conform to this schema: " + schema;
            String content = chatClient.prompt()
                    .system(system)
                    .user(request.prompt())
                    .call()
                    .content();
            if (content == null || content.isBlank()) {
                throw failure("EMPTY_AI_RESPONSE", "Ollama returned an empty response", true,
                        "Trợ lý chưa tạo được câu trả lời. Vui lòng thử lại.");
            }
            return new AiProviderResult(content.trim(), properties.getOllamaChatModel(), ID);
        } catch (AiProviderException ex) {
            throw ex;
        } catch (JsonProcessingException ex) {
            throw failure("AI_INVALID_SCHEMA", "Unable to serialize structured response schema", false, ex);
        } catch (ResourceAccessException ex) {
            throw failure("AI_PROVIDER_TIMEOUT", "Ollama request timed out", true, ex);
        } catch (TransientAiException ex) {
            throw failure("OLLAMA_UNAVAILABLE", "Ollama is unavailable", true, ex);
        } catch (RuntimeException ex) {
            throw failure("OLLAMA_UNAVAILABLE", "Ollama request failed", true, ex);
        }
    }

    private AiProviderException failure(String code, String internalMessage, boolean retryable, Throwable cause) {
        return failure(code, internalMessage, retryable, UNAVAILABLE_MESSAGE, cause);
    }

    private AiProviderException failure(String code, String internalMessage, boolean retryable,
                                        String safeMessage) {
        return failure(code, internalMessage, retryable, safeMessage, null);
    }

    private AiProviderException failure(String code, String internalMessage, boolean retryable,
                                        String safeMessage, Throwable cause) {
        return new AiProviderException(code, internalMessage, retryable, ID, safeMessage, cause);
    }
}
