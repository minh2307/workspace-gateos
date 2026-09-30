package com.smartpark.domain.chat.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.domain.chat.entity.ChatMessageEntity;
import com.smartpark.domain.chat.model.ChatContext;
import com.smartpark.domain.chat.model.ChatEnums.ChatMode;
import com.smartpark.domain.chat.model.ChatEnums.MessageRole;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PromptBuilderTest {
    @Test
    void limitsConversationHistoryAndClipsLongMessagesForLocalInference() {
        PromptBuilder builder = new PromptBuilder(new ObjectMapper());
        List<ChatMessageEntity> messages = new ArrayList<>();
        for (int index = 0; index < 8; index++) {
            messages.add(ChatMessageEntity.builder()
                    .senderRole(MessageRole.USER)
                    .content("message-" + index + "-" + "x".repeat(500))
                    .build());
        }

        String prompt = builder.build(ChatMode.CUSTOMER, "question",
                new ChatContext(Map.of("fact", "value"), List.of("FACT:1")), null, messages);

        assertFalse(prompt.contains("message-0-"));
        assertFalse(prompt.contains("message-1-"));
        assertFalse(prompt.contains("message-3-"));
        assertTrue(prompt.contains("message-4-"));
        assertTrue(prompt.contains("message-7-"));
        assertFalse(prompt.contains("x".repeat(221)));
    }
}
