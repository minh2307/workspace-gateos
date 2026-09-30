package com.smartpark.ai.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties("smartpark.ai.provider")
public class AiProviderProperties {
    private String primary = "spring-ai-ollama";
    private String fallback = "";
    private String chatModel = "";
    private String ollamaChatModel = "qwen3:4b";
    private int requestTimeoutSeconds = 120;
    private int maxRetries = 2;
    private String geminiBaseUrl = "https://generativelanguage.googleapis.com/v1beta";
    private String geminiApiKey = "";
    private String openaiBaseUrl = "https://api.openai.com/v1";
    private String openaiApiKey = "";
    private String anthropicApiKey = "";
}
