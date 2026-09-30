package com.smartpark.domain.park.dto;

import com.smartpark.domain.park.entity.Park;
import com.smartpark.domain.park.entity.Zone;

import java.time.LocalTime;

public final class ParkDto {
    private ParkDto() {}
    public record ParkResponse(Long id, String code, String name, String address, String description, Integer maxCapacity,
                               LocalTime openTime, LocalTime closeTime, Park.ParkStatus status,
                               String imageUrl, String imageAlt) {
        public static ParkResponse from(Park p) { return new ParkResponse(p.getId(), p.getCode(), p.getName(), p.getAddress(),
                p.getDescription(), p.getMaxCapacity(), p.getOpenTime(), p.getCloseTime(), p.getStatus(),
                p.getImageUrl(), p.getImageAlt()); }
    }
    public record ZoneResponse(Long id, String code, String name, String description, Integer maxCapacity,
                               Zone.ZoneStatus status, Long parkId, String parkCode, String parkName) {
        public static ZoneResponse from(Zone z) { return new ZoneResponse(z.getId(), z.getCode(), z.getName(), z.getDescription(),
                z.getMaxCapacity(), z.getStatus(), z.getPark().getId(), z.getPark().getCode(), z.getPark().getName()); }
    }
}
