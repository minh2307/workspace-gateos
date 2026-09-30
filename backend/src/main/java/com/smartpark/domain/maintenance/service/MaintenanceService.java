package com.smartpark.domain.maintenance.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.maintenance.dto.MaintenanceDto;
import com.smartpark.domain.ride.entity.Ride;
import com.smartpark.domain.ride.entity.RideMaintenance;
import com.smartpark.domain.ride.repository.RideMaintenanceRepository;
import com.smartpark.domain.ride.repository.RideRepository;
import com.smartpark.event.EventTopics;
import com.smartpark.event.outbox.OutboxService;
import com.smartpark.security.CurrentUserService;
import com.smartpark.security.ParkAuthorizationService;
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
public class MaintenanceService {
    private final RideMaintenanceRepository repository;
    private final RideRepository rideRepository;
    private final CurrentUserService currentUserService;
    private final ParkAuthorizationService parkAuthorizationService;
    private final OutboxService outboxService;

    @Transactional(readOnly = true)
    public Page<RideMaintenance> findAll(Pageable pageable) {
        if (currentUserService.isEmployee()) {
            return repository.findByRideZoneParkIdIn(parkAuthorizationService.currentEmployeeParkIds(), pageable);
        }
        return repository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public RideMaintenance findById(Long id) {
        if (currentUserService.isEmployee()) {
            return repository.findByIdAndRideZoneParkIdIn(id, parkAuthorizationService.currentEmployeeParkIds())
                    .orElseThrow(() -> new ResourceNotFoundException("Maintenance", id));
        }
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Maintenance", id));
    }

    @Transactional
    public RideMaintenance create(MaintenanceDto.CreateRequest request) {
        Ride ride = currentUserService.isEmployee()
                ? rideRepository.findByIdAndZoneParkIdIn(request.rideId(), parkAuthorizationService.currentEmployeeParkIds())
                    .orElseThrow(() -> new ResourceNotFoundException("Ride", request.rideId()))
                : rideRepository.findById(request.rideId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ride", request.rideId()));
        if (!request.startTime().isBefore(request.endTime())) {
            throw new BusinessException("Maintenance start time must be before end time");
        }
        RideMaintenance saved = repository.save(RideMaintenance.builder().ride(ride).startTime(request.startTime())
                .endTime(request.endTime()).reason(request.reason())
                .status(RideMaintenance.MaintenanceStatus.SCHEDULED).build());
        publishMaintenanceCreated(saved);
        return saved;
    }

    @Transactional
    public RideMaintenance update(Long id, MaintenanceDto.UpdateRequest request) {
        RideMaintenance maintenance = findById(id);
        if (maintenance.getStatus() == RideMaintenance.MaintenanceStatus.COMPLETED
                && request.status() != RideMaintenance.MaintenanceStatus.COMPLETED) {
            throw new BusinessException("Completed maintenance cannot be reopened");
        }
        maintenance.setStatus(request.status());
        if (request.reason() != null && !request.reason().isBlank()) maintenance.setReason(request.reason());
        return repository.save(maintenance);
    }

    private void publishMaintenanceCreated(RideMaintenance maintenance) {
        Ride ride = maintenance.getRide();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("maintenanceId", maintenance.getId());
        payload.put("maintenanceType", "RIDE_MAINTENANCE");
        payload.put("priority", "NORMAL");
        payload.put("status", maintenance.getStatus().name());
        payload.put("reason", maintenance.getReason());
        payload.put("estimatedCost", 0);
        payload.put("attractionId", ride.getCode());
        payload.put("attractionName", ride.getName());
        payload.put("attractionType", ride.getRideCategory() == null ? "RIDE" : ride.getRideCategory().getName());
        payload.put("rideId", ride.getCode());
        payload.put("rideName", ride.getName());
        payload.put("zoneId", ride.getZone().getCode());
        payload.put("zoneName", ride.getZone().getName());
        payload.put("parkId", ride.getZone().getPark().getCode());
        payload.put("parkName", ride.getZone().getPark().getName());
        payload.put("occurredAt", (maintenance.getCreatedAt() == null ? LocalDateTime.now() : maintenance.getCreatedAt()).toString());
        outboxService.append(EventTopics.MAINTENANCE_CREATED, "maintenance.created", "Maintenance", maintenance.getId(), payload);
    }
}
