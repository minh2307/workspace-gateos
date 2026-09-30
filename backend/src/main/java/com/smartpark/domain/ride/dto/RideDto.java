package com.smartpark.domain.ride.dto;

import com.smartpark.domain.ride.entity.Ride;

public record RideDto(Long id, String code, String name, String description, Integer capacity, Double minHeight,
                      Double maxHeight, Integer durationSeconds, Ride.RideStatus status,
                      Long zoneId, String zoneCode, String zoneName, Long parkId, String parkCode, String parkName,
                      String imageUrl, String imageAlt) {
    public static RideDto from(Ride r) { return new RideDto(r.getId(), r.getCode(), r.getName(), r.getDescription(), r.getCapacity(),
            r.getMinHeight(), r.getMaxHeight(), r.getDurationSeconds(), r.getStatus(), r.getZone().getId(), r.getZone().getCode(),
            r.getZone().getName(), r.getZone().getPark().getId(), r.getZone().getPark().getCode(), r.getZone().getPark().getName(),
            r.getImageUrl(), r.getImageAlt()); }
}
