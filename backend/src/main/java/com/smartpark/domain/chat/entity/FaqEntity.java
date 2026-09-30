package com.smartpark.domain.chat.entity;

import com.smartpark.domain.chat.model.ChatEnums.*;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity @Table(name = "faq")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class FaqEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "category_id") private KnowledgeCategoryEntity category;
    @Column(nullable = false, length = 500) private String question;
    @Column(nullable = false, columnDefinition = "TEXT") private String answer;
    @Column(length = 500) private String keywords;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Audience audience;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private RecordStatus status;
    @Column(name = "sort_order", nullable = false) private Integer sortOrder;
    @Column(name = "created_at", nullable = false) private LocalDateTime createdAt;
    @Column(name = "updated_at", nullable = false) private LocalDateTime updatedAt;
}
