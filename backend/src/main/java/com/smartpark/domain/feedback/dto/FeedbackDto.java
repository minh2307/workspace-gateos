package com.smartpark.domain.feedback.dto;

import com.smartpark.domain.feedback.entity.Feedback;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public final class FeedbackDto {
    private FeedbackDto() {}

    public record Request(@NotNull Feedback.FeedbackCategory category,
                          @NotBlank String content,
                          @NotNull @Min(1) @Max(5) Integer rating) {}

    public record Response(Long id, Feedback.FeedbackCategory category, String content,
                           Integer rating, Feedback.FeedbackStatus status, LocalDateTime createdAt) {
        public static Response from(Feedback value) {
            return new Response(value.getId(), value.getCategory(), value.getContent(), value.getRating(),
                    value.getStatus(), value.getCreatedAt());
        }
    }
}
