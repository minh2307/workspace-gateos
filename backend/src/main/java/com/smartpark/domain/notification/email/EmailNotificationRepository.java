package com.smartpark.domain.notification.email;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import java.time.LocalDateTime;
import java.util.*;

public interface EmailNotificationRepository extends JpaRepository<EmailNotification,Long> {
    Optional<EmailNotification> findByBusinessKey(String businessKey);
    Optional<EmailNotification> findByNotificationCode(String code);
    @Query("select e.id from EmailNotification e where e.status='QUEUED' or (e.status='RETRY' and e.nextAttemptAt<=:now) order by e.createdAt")
    List<Long> findEligibleIds(LocalDateTime now, Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select e from EmailNotification e where e.id=:id") Optional<EmailNotification> findByIdForUpdate(Long id);
    @Query("select e.id from EmailNotification e where e.status='PROCESSING' and e.processingStartedAt<:cutoff") List<Long> findStuckIds(LocalDateTime cutoff, Pageable pageable);
    long countByStatus(EmailNotification.Status status);
    Optional<EmailNotification> findFirstByStatusOrderBySentAtDesc(EmailNotification.Status status);
}
