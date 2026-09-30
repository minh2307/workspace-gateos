package com.smartpark.domain.chat.entity;

import com.smartpark.domain.chat.model.ChatEnums.*;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity @Table(name = "knowledge_articles")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class KnowledgeArticleEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "category_id") private KnowledgeCategoryEntity category;
    @Column(nullable = false, unique = true, length = 160) private String slug;
    @Column(nullable = false, length = 255) private String title;
    @Column(nullable = false, columnDefinition = "TEXT") private String content;
    @Column(length = 500) private String keywords;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Audience audience;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private RecordStatus status;
    @Column(name = "created_at", nullable = false) private LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
}
