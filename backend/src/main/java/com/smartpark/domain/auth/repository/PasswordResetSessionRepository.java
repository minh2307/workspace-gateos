package com.smartpark.domain.auth.repository;

import com.smartpark.domain.auth.entity.PasswordResetSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PasswordResetSessionRepository extends JpaRepository<PasswordResetSession, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select session from PasswordResetSession session join fetch session.user join fetch session.passwordResetToken where session.tokenHash = :tokenHash")
    Optional<PasswordResetSession> findByTokenHashForUpdate(String tokenHash);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PasswordResetSession session set session.usedAt = :now where session.user.id = :userId and session.usedAt is null")
    int invalidateActiveForUser(Long userId, LocalDateTime now);
}
