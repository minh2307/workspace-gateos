package com.smartpark.domain.forecast.repository;

import com.smartpark.domain.forecast.entity.ForecastResultEntity;
import com.smartpark.domain.forecast.model.ForecastEnums.ForecastType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ForecastResultRepository extends JpaRepository<ForecastResultEntity, Long> {
    List<ForecastResultEntity> findByRequestIdOrderByForecastDate(Long requestId);
    Optional<ForecastResultEntity> findFirstByParkIdAndForecastTypeOrderByCreatedAtDesc(Long parkId, ForecastType type);
    void deleteByRequestId(Long requestId);
}
