package com.smartpark.domain.chat.client;

import com.smartpark.domain.chat.model.ChatGeminiResult;
import java.util.List;

public interface GeminiChatClient {
    ChatGeminiResult answer(String systemInstruction, String prompt, List<String> allowedSources, String requestId);
    String modelName();
}
