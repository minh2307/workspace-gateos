package com.smartpark.domain.forecast.entity;

import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.forecast.model.ForecastEnums.ForecastType;
import com.smartpark.domain.forecast.model.ForecastEnums.RequestStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "forecast_requests")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ForecastRequestEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "forecast_code", nullable = false, unique = true, length = 40)
    private String forecastCode;

    @Enumerated(EnumType.STRING) @Column(name = "forecast_type", nullable = false, length = 40)
    private ForecastType forecastType;

    @Column(name = "park_id", nullable = false)
    private Long parkId;
    @Column(name = "forecast_from", nullable = false)
    private LocalDate forecastFrom;
    @Column(name = "forecast_to", nullable = false)
    private LocalDate forecastTo;
    @Column(name = "history_days", nullable = false)
    private Integer historyDays;
    @Column(name = "data_through") private LocalDate dataThrough;
    @Column(name = "warehouse_lag_days") private Long warehouseLagDays;
    @Column(name = "qualifying_day_count") private Integer qualifyingDayCount;
    @Column(name = "forecast_method", length = 80) private String forecastMethod;
    @Column(name = "explanation_provider", length = 80) private String explanationProvider;

    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 40)
    private RequestStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by", nullable = false)
    private User requestedBy;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;
    @Column(name = "started_at")
    private LocalDateTime startedAt;
    @Column(name = "completed_at")
    private LocalDateTime completedAt;
    @Column(name = "failed_at")
    private LocalDateTime failedAt;
    @Column(name = "error_code", length = 80)
    private String errorCode;
    @Column(name = "error_message", length = 500)
    private String errorMessage;
    @Column(name = "input_hash", nullable = false, length = 64, columnDefinition = "char(64)")
    private String inputHash;
    @Version
    private Long version;
}
