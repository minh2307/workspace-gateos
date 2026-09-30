package com.smartpark.domain.incident.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.incident.entity.Incident;
import com.smartpark.domain.incident.repository.IncidentRepository;
import com.smartpark.domain.park.entity.Zone;
import com.smartpark.domain.park.repository.ZoneRepository;
import com.smartpark.event.EventTopics;
import com.smartpark.event.outbox.OutboxService;
import com.smartpark.security.CurrentUserService;
import com.smartpark.security.ParkAuthorizationService;
import com.smartpark.domain.incident.dto.IncidentDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class IncidentService {

    private final IncidentRepository incidentRepository;
    private final ZoneRepository zoneRepository;
    private final CurrentUserService currentUserService;
    private final ParkAuthorizationService parkAuthorizationService;
    private final OutboxService outboxService;

    @Transactional(readOnly = true)
    public Page<Incident> findAll(Pageable pageable) {
        if (currentUserService.isEmployee()) {
            return incidentRepository.findByZoneParkIdIn(parkAuthorizationService.currentEmployeeParkIds(), pageable);
        }
        return incidentRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Incident findById(Long id) {
        if (currentUserService.isEmployee()) {
            return incidentRepository.findByIdAndZoneParkIdIn(id, parkAuthorizationService.currentEmployeeParkIds())
                    .orElseThrow(() -> new ResourceNotFoundException("Incident", id));
        }
        return incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident", id));
    }

    @Transactional
    public Incident create(Incident incident) {
        if (incident.getZone() == null || incident.getZone().getId() == null) {
            throw new BusinessException("Zone is required");
        }
        Zone zone = zoneRepository.findById(incident.getZone().getId())
                .orElseThrow(() -> new BusinessException("Khu vực không tồn tại"));
        parkAuthorizationService.requireCurrentEmployeeAccessToPark(zone.getPark().getId());
        incident.setZone(zone);
        if (currentUserService.isEmployee()) {
            incident.setReporterId(parkAuthorizationService.currentEmployeeId());
        } else if (incident.getReporterId() == null) {
            incident.setReporterId(currentUserService.currentUserId());
        }
        Incident saved = incidentRepository.save(incident);
        publishIncidentCreated(saved);
        return saved;
    }

    @Transactional
    public Incident create(IncidentDto.CreateRequest request) {
        Incident incident = Incident.builder().zone(Zone.builder().id(request.zoneId()).build())
                .description(request.description()).severity(request.severity()).build();
        return create(incident);
    }

    @Transactional
    public Incident updateStatus(Long id, Incident.IncidentStatus status) {
        Incident incident = findById(id);
        incident.setStatus(status);
        return incidentRepository.save(incident);
    }

    private void publishIncidentCreated(Incident incident) {
        Zone zone = incident.getZone();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("incidentId", incident.getId());
        payload.put("incidentType", "SAFETY");
        payload.put("severity", incident.getSeverity().name());
        payload.put("status", incident.getStatus().name());
        payload.put("description", incident.getDescription());
        payload.put("reporterId", incident.getReporterId());
        payload.put("zoneId", zone.getCode());
        payload.put("zoneName", zone.getName());
        payload.put("parkId", zone.getPark().getCode());
        payload.put("parkName", zone.getPark().getName());
        payload.put("occurredAt", (incident.getCreatedAt() == null ? LocalDateTime.now() : incident.getCreatedAt()).toString());
        outboxService.append(EventTopics.INCIDENT_CREATED, "incident.created", "Incident", incident.getId(), payload);
    }
}
