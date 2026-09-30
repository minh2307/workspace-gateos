package com.smartpark.domain.chat.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter @Setter
@ConfigurationProperties("smartpark.chat")
public class ChatProperties {
    private boolean enabled = true;
    private int maxQuestionLength = 1500;
    private int memoryMessages = 20;
    private int retrievalTopK = 5;
    private int customerRequestsPerMinute = 20;
    private int adminRequestsPerMinute = 60;
    private int cacheMinutes = 15;
    private Gemini gemini = new Gemini();

    @Getter @Setter
    public static class Gemini {
        private String baseUrl = "https://generativelanguage.googleapis.com/v1beta";
        private String apiKey = "";
        private String model = "";
        private int connectTimeoutSeconds = 10;
        private int readTimeoutSeconds = 30;
    }
}
