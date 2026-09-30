package com.smartpark.domain.auth.repository;

import com.smartpark.domain.auth.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;

import java.util.List;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PasswordResetToken t join fetch t.user where t.emailNormalized = :email order by t.createdAt desc")
    List<PasswordResetToken> findByEmailNormalizedForUpdate(String email);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PasswordResetToken t set t.invalidatedAt=:now, t.status='INVALIDATED' where t.user.id=:userId and t.status in ('PENDING','SENT','FAILED','VERIFIED')")
    int invalidateActiveForUser(Long userId, LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PasswordResetToken t set t.invalidatedAt=:now, t.status='INVALIDATED' where t.user.id=:userId and t.id<>:usedTokenId and t.status in ('PENDING','SENT','FAILED','VERIFIED')")
    int invalidateOtherActiveForUser(Long userId, Long usedTokenId, LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PasswordResetToken t set t.status='SENT' where t.id=:id and t.status='PENDING'")
    int markSent(Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update PasswordResetToken t set t.status='FAILED' where t.id=:id and t.status='PENDING'")
    int markFailed(Long id);
}
