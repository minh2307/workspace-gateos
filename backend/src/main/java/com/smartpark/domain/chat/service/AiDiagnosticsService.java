package com.smartpark.domain.chat.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.ai.config.AiProviderProperties;
import com.smartpark.domain.chat.repository.FaqRepository;
import com.smartpark.domain.chat.repository.KnowledgeArticleRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import com.smartpark.domain.chat.model.ChatEnums.ChatMode;

@Service
public class AiDiagnosticsService {
    private final KnowledgeArticleRepository articles;
    private final FaqRepository faqs;
    private final JdbcTemplate database;
    private final ChatDiagnosticsState state;
    private final AiProviderProperties properties;
    private final ObjectMapper mapper;
    private final String ollamaBaseUrl;
    private final KnowledgeRetrievalService retrieval;
    private final com.smartpark.domain.chat.config.ChatProperties chatProperties;

    public AiDiagnosticsService(KnowledgeArticleRepository articles, FaqRepository faqs, JdbcTemplate database,
                                ChatDiagnosticsState state, AiProviderProperties properties, ObjectMapper mapper,
                                KnowledgeRetrievalService retrieval,
                                com.smartpark.domain.chat.config.ChatProperties chatProperties,
                                @Value("${spring.ai.ollama.base-url:http://localhost:11434}") String ollamaBaseUrl) {
        this.articles = articles; this.faqs = faqs; this.database = database; this.state = state;
        this.properties = properties; this.mapper = mapper; this.retrieval = retrieval;
        this.chatProperties = chatProperties; this.ollamaBaseUrl = ollamaBaseUrl;
    }

    public Map<String, Object> diagnostics() {
        boolean databaseReachable;
        long knowledgeRecordCount = 0;
        try {
            database.queryForObject("SELECT 1", Integer.class);
            knowledgeRecordCount = articles.count() + faqs.count();
            databaseReachable = true;
        } catch (RuntimeException unavailable) {
            databaseReachable = false;
        }

        boolean ollamaReachable = false;
        boolean modelAvailable = false;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(ollamaBaseUrl + "/api/tags"))
                    .timeout(Duration.ofSeconds(3)).GET().build();
            HttpResponse<String> response = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()
                    .send(request, HttpResponse.BodyHandlers.ofString());
            ollamaReachable = response.statusCode() == 200;
            if (ollamaReachable) {
                JsonNode root = mapper.readTree(response.body());
                String expected = properties.getOllamaChatModel();
                for (JsonNode model : root.path("models")) {
                    if (expected.equals(model.path("name").asText()) || expected.equals(model.path("model").asText())) {
                        modelAvailable = true;
                        break;
                    }
                }
            }
        } catch (Exception ignored) { /* Status only; never expose connection details. */ }

        ChatDiagnosticsState.Snapshot last = state.last();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("provider", properties.getPrimary());
        result.put("model", properties.getOllamaChatModel());
        result.put("ollamaReachable", ollamaReachable);
        result.put("modelAvailable", modelAvailable);
        result.put("databaseReachable", databaseReachable);
        result.put("knowledgeRecordCount", knowledgeRecordCount);
        if (databaseReachable) {
            List<String> questions = List.of("SmartPark mở cửa lúc mấy giờ?", "Có những loại vé nào?",
                    "Tôi có thể thanh toán bằng cách nào?", "Quy định hoàn vé là gì?");
            result.put("retrievalSamples", questions.stream().map(question -> Map.of(
                    "question", question, "topK", chatProperties.getRetrievalTopK(),
                    "documents", retrieval.retrieve(question, ChatMode.CUSTOMER).stream().map(snippet -> Map.of(
                            "sourceId", snippet.sourceId(), "title", snippet.title(), "score", snippet.score(),
                            "excerpt", clip(snippet.content(), 180))).toList())).toList());
        }
        result.put("lastRequest", last);
        return result;
    }

    private String clip(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max) + "…";
    }
}
