package com.smartpark.domain.ride.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.ride.entity.Ride;
import com.smartpark.domain.ride.entity.RideMaintenance;
import com.smartpark.domain.ride.entity.RideSchedule;
import com.smartpark.domain.ride.service.RideService;
import com.smartpark.domain.ride.dto.RideDto;
import com.smartpark.domain.maintenance.dto.MaintenanceDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/rides")
@RequiredArgsConstructor
public class RideController {

    private final RideService rideService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<RideDto>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(rideService.findAll(pageable).map(RideDto::from)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RideDto>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(RideDto.from(rideService.findById(id))));
    }

    @PostMapping("/zones/{zoneId}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'EMPLOYEE')")
    public ResponseEntity<ApiResponse<RideDto>> create(@PathVariable Long zoneId, @RequestBody Ride ride) {
        return ResponseEntity.ok(ApiResponse.success(RideDto.from(rideService.create(zoneId, ride))));
    }

    @PatchMapping("/{id}/status")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'EMPLOYEE')")
    public ResponseEntity<ApiResponse<RideDto>> updateStatus(@PathVariable Long id,
                                                          @RequestParam Ride.RideStatus status) {
        return ResponseEntity.ok(ApiResponse.success(RideDto.from(rideService.updateStatus(id, status))));
    }

    @PostMapping("/{rideId}/schedules")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'EMPLOYEE')")
    public ResponseEntity<ApiResponse<RideSchedule>> createSchedule(@PathVariable Long rideId,
                                                                     @RequestBody RideSchedule schedule) {
        return ResponseEntity.ok(ApiResponse.success(rideService.createSchedule(rideId, schedule)));
    }

    @GetMapping("/{id}/queue")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getQueueInfo(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(rideService.getQueueInfo(id)));
    }

    @PostMapping("/{id}/maintenance")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'EMPLOYEE')")
    public ResponseEntity<ApiResponse<MaintenanceDto.Response>> scheduleMaintenance(
            @PathVariable Long id,
            @RequestParam LocalDateTime startTime,
            @RequestParam LocalDateTime endTime,
            @RequestParam String reason) {
        return ResponseEntity.ok(ApiResponse.success(MaintenanceDto.Response.from(rideService.scheduleMaintenance(id, startTime, endTime, reason))));
    }

    @PostMapping("/{id}/usage")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'EMPLOYEE')")
    public ResponseEntity<ApiResponse<Void>> recordRideUsage(
            @PathVariable Long id,
            @RequestParam Long userId,
            @RequestParam(required = false) Integer duration,
            @RequestParam(required = false) String zone) {
        rideService.recordRideUsage(id, userId, duration, zone);
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
