package com.smartpark.domain.chat.model;

import java.util.List;

public record ChatGeminiResult(String answer, boolean grounded, List<String> citations,
                               int promptTokens, int responseTokens, String model, String provider) {
    public ChatGeminiResult(String answer, boolean grounded, List<String> citations,
                            int promptTokens, int responseTokens, String model) {
        this(answer, grounded, citations, promptTokens, responseTokens, model, null);
    }
}
