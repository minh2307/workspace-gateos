package com.smartpark.domain.maintenance.dto;

import com.smartpark.domain.ride.entity.RideMaintenance;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public final class MaintenanceDto {
    private MaintenanceDto() {}

    public record CreateRequest(@NotNull Long rideId, @NotNull LocalDateTime startTime,
                                @NotNull LocalDateTime endTime, @NotBlank String reason) {}
    public record UpdateRequest(@NotNull RideMaintenance.MaintenanceStatus status, String reason) {}
    public record Response(String maintenanceCode, String rideCode, String rideName, String zoneName,
                           String parkCode, String parkName, LocalDateTime startTime, LocalDateTime endTime,
                           String reason, RideMaintenance.MaintenanceStatus status) {
        public static Response from(RideMaintenance value) {
            return new Response("MNT-" + value.getId(), value.getRide().getCode(), value.getRide().getName(),
                    value.getRide().getZone().getName(), value.getRide().getZone().getPark().getCode(),
                    value.getRide().getZone().getPark().getName(), value.getStartTime(), value.getEndTime(),
                    value.getReason(), value.getStatus());
        }
    }
}
