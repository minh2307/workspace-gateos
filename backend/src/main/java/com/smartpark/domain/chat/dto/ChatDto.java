package com.smartpark.domain.chat.dto;

import com.smartpark.domain.chat.model.ChatEnums.*;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

public final class ChatDto {
    private ChatDto() {}

    public record Request(
            @Size(max = 48) String sessionCode,
            @NotNull ChatMode mode,
            @NotBlank @Size(max = 1500) String question) { }

    public record PublicRequest(@NotBlank @Size(max = 1500) String question) { }

    public record Response(String sessionCode, ChatMode mode, String answer, boolean grounded,
                           boolean fallback, String provider, String model, List<String> citations,
                           Integer promptTokens, Integer responseTokens, LocalDateTime createdAt,
                           String dataStatus) {
        public Response(String sessionCode, ChatMode mode, String answer, boolean grounded,
                        boolean fallback, String model, List<String> citations,
                        Integer promptTokens, Integer responseTokens, LocalDateTime createdAt,
                        String dataStatus) {
            this(sessionCode, mode, answer, grounded, fallback, null, model, citations,
                    promptTokens, responseTokens, createdAt, dataStatus);
        }
    }

    public record Message(MessageRole role, String content, String model, boolean grounded,
                          boolean fallback, Integer promptTokens, Integer responseTokens,
                          LocalDateTime createdAt) { }

    public record Session(String sessionCode, ChatMode mode, String title, String summary,
                          LocalDateTime createdAt, LocalDateTime updatedAt, List<Message> messages) { }

    public record History(List<Session> sessions) { }
}
