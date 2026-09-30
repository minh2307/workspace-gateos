package com.smartpark.domain.forecast.repository;

import com.smartpark.domain.forecast.entity.ForecastRequestEntity;
import com.smartpark.domain.forecast.model.ForecastEnums.RequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.*;

public interface ForecastRequestRepository extends JpaRepository<ForecastRequestEntity, Long> {
    Optional<ForecastRequestEntity> findByForecastCode(String forecastCode);
    Page<ForecastRequestEntity> findAllByOrderByRequestedAtDesc(Pageable pageable);
    Optional<ForecastRequestEntity> findFirstByInputHashAndRequestedAtAfterAndStatusInOrderByRequestedAtDesc(
            String inputHash, LocalDateTime after, Collection<RequestStatus> statuses);

    @Query("select r.id from ForecastRequestEntity r where r.status = :status order by r.requestedAt")
    List<Long> findIdsByStatus(@Param("status") RequestStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ForecastRequestEntity r where r.id = :id")
    Optional<ForecastRequestEntity> findByIdForUpdate(@Param("id") Long id);

    @Modifying
    @Query("update ForecastRequestEntity r set r.status = :pending, r.startedAt = null, r.errorCode = null, r.errorMessage = null where r.status = :processing and r.startedAt < :cutoff")
    int recoverStuck(@Param("processing") RequestStatus processing, @Param("pending") RequestStatus pending,
                     @Param("cutoff") LocalDateTime cutoff);

    long countByRequestedByIdAndRequestedAtAfter(Long userId, LocalDateTime after);
    long countByStatus(RequestStatus status);
    long countByStatusAndStartedAtBefore(RequestStatus status, LocalDateTime before);
    Optional<ForecastRequestEntity> findFirstByStatusInOrderByCompletedAtDesc(Collection<RequestStatus> statuses);
}
