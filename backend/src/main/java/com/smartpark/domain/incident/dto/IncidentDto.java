package com.smartpark.domain.incident.dto;

import com.smartpark.domain.incident.entity.Incident;
import java.time.LocalDateTime;

public final class IncidentDto {
    private IncidentDto() {}
    public record CreateRequest(Long zoneId, String description, Incident.IncidentSeverity severity) {}
    public record Response(String incidentCode, String zoneCode, String zoneName, String parkCode, String parkName,
                           String description, Incident.IncidentSeverity severity, Incident.IncidentStatus status,
                           String resolutionDetails, LocalDateTime createdAt) {
        public static Response from(Incident i) { return new Response("INC-" + i.getId(), i.getZone().getCode(),
                i.getZone().getName(), i.getZone().getPark().getCode(), i.getZone().getPark().getName(),
                i.getDescription(), i.getSeverity(), i.getStatus(), i.getResolutionDetails(), i.getCreatedAt()); }
    }
}
