package com.smartpark.event.outbox;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent,String> {
    @Query("select e from OutboxEvent e where e.status='NEW' or (e.status='FAILED' and e.nextAttemptAt<=:now) order by e.createdAt")
    List<OutboxEvent> findDispatchable(@Param("now") LocalDateTime now, Pageable pageable);
    long countByStatus(OutboxEvent.Status status);
}
