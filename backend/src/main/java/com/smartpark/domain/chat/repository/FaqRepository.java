package com.smartpark.domain.chat.repository;

import com.smartpark.domain.chat.entity.FaqEntity;
import com.smartpark.domain.chat.model.ChatEnums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface FaqRepository extends JpaRepository<FaqEntity, Long> {
    List<FaqEntity> findByStatusAndAudienceInOrderBySortOrder(RecordStatus status, Collection<Audience> audiences);
}
