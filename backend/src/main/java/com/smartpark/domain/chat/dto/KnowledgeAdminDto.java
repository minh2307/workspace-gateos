package com.smartpark.domain.chat.dto;

import com.smartpark.domain.chat.model.ChatEnums.Audience;
import com.smartpark.domain.chat.model.ChatEnums.RecordStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public final class KnowledgeAdminDto {
    private KnowledgeAdminDto() { }

    public record Category(Long id, String code, String name, String description, RecordStatus status,
                           LocalDateTime updatedAt) { }
    public record CategoryRequest(@NotBlank String code, @NotBlank String name, String description,
                                  @NotNull RecordStatus status) { }
    public record Article(Long id, Long categoryId, String categoryName, String slug, String title, String content,
                          String keywords, Audience audience, RecordStatus status, LocalDateTime updatedAt) { }
    public record ArticleRequest(@NotNull Long categoryId, @NotBlank String slug, @NotBlank String title,
                                 @NotBlank String content, String keywords, @NotNull Audience audience,
                                 @NotNull RecordStatus status) { }
    public record Faq(Long id, Long categoryId, String categoryName, String question, String answer, String keywords,
                      Audience audience, RecordStatus status, Integer sortOrder, LocalDateTime updatedAt) { }
    public record FaqRequest(@NotNull Long categoryId, @NotBlank String question, @NotBlank String answer,
                             String keywords, @NotNull Audience audience, @NotNull RecordStatus status,
                             @NotNull Integer sortOrder) { }
}
