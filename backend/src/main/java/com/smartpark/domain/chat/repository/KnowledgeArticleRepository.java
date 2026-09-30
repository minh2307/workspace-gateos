package com.smartpark.domain.chat.repository;

import com.smartpark.domain.chat.entity.KnowledgeArticleEntity;
import com.smartpark.domain.chat.model.ChatEnums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface KnowledgeArticleRepository extends JpaRepository<KnowledgeArticleEntity, Long> {
    List<KnowledgeArticleEntity> findByStatusAndAudienceIn(RecordStatus status, Collection<Audience> audiences);
}
