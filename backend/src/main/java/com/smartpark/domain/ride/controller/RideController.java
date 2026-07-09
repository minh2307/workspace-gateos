package com.smartpark.domain.ride.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.ride.entity.Ride;
import com.smartpark.domain.ride.entity.RideSchedule;
import com.smartpark.domain.ride.service.RideService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/rides")
@RequiredArgsConstructor
public class RideController {

    private final RideService rideService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<Ride>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(rideService.findAll(pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Ride>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(rideService.findById(id)));
    }

    @PostMapping("/zones/{zoneId}")
    public ResponseEntity<ApiResponse<Ride>> create(@PathVariable Long zoneId, @RequestBody Ride ride) {
        return ResponseEntity.ok(ApiResponse.success(rideService.create(zoneId, ride)));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<Ride>> updateStatus(@PathVariable Long id,
                                                          @RequestParam Ride.RideStatus status) {
        return ResponseEntity.ok(ApiResponse.success(rideService.updateStatus(id, status)));
    }

    @PostMapping("/{rideId}/schedules")
    public ResponseEntity<ApiResponse<RideSchedule>> createSchedule(@PathVariable Long rideId,
                                                                     @RequestBody RideSchedule schedule) {
        return ResponseEntity.ok(ApiResponse.success(rideService.createSchedule(rideId, schedule)));
    }
}
