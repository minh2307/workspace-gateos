package com.smartpark.domain.forecast.entity;

import com.smartpark.domain.forecast.model.ForecastEnums.ForecastSource;
import com.smartpark.domain.forecast.model.ForecastEnums.ForecastType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "forecast_results")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ForecastResultEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "forecast_request_id", nullable = false)
    private ForecastRequestEntity request;
    @Column(name = "forecast_date", nullable = false)
    private LocalDate forecastDate;
    @Column(name = "park_id", nullable = false)
    private Long parkId;
    @Enumerated(EnumType.STRING) @Column(name = "forecast_type", nullable = false, length = 40)
    private ForecastType forecastType;
    @Column(name = "expected_value", nullable = false, precision = 19, scale = 4)
    private BigDecimal expectedValue;
    @Column(name = "lower_bound", nullable = false, precision = 19, scale = 4)
    private BigDecimal lowerBound;
    @Column(name = "upper_bound", nullable = false, precision = 19, scale = 4)
    private BigDecimal upperBound;
    @Column(nullable = false, precision = 5, scale = 4)
    private BigDecimal confidence;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 40)
    private ForecastSource source;
    @Column(name = "model_name", length = 120)
    private String modelName;
    @Column(name = "risk_level", length = 20)
    private String riskLevel;
    @Column(name = "peak_hours_json", columnDefinition = "json")
    private String peakHoursJson;
    @Column(name = "recommendations_json", columnDefinition = "json")
    private String recommendationsJson;
    @Column(name = "reasoning_summary", length = 1000)
    private String reasoningSummary;
    @Column(name = "input_snapshot_json", columnDefinition = "json")
    private String inputSnapshotJson;
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
