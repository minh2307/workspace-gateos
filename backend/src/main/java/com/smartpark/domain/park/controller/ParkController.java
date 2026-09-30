package com.smartpark.domain.park.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.park.entity.Park;
import com.smartpark.domain.park.entity.Zone;
import com.smartpark.domain.park.service.ParkService;
import com.smartpark.domain.park.dto.ParkDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/parks")
@RequiredArgsConstructor
public class ParkController {

    private final ParkService parkService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ParkDto.ParkResponse>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(parkService.findAllParks(pageable).map(ParkDto.ParkResponse::from)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ParkDto.ParkResponse>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(ParkDto.ParkResponse.from(parkService.findParkById(id))));
    }

    @PostMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ParkDto.ParkResponse>> create(@RequestBody Park park) {
        return ResponseEntity.ok(ApiResponse.success(ParkDto.ParkResponse.from(parkService.createPark(park))));
    }

    @PutMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<ParkDto.ParkResponse>> update(@PathVariable Long id, @RequestBody Park park) {
        return ResponseEntity.ok(ApiResponse.success(ParkDto.ParkResponse.from(parkService.updatePark(id, park))));
    }

    @DeleteMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<String>> delete(@PathVariable Long id) {
        parkService.softDeletePark(id);
        return ResponseEntity.ok(ApiResponse.success("Công viên đã bị vô hiệu hóa."));
    }

    @GetMapping("/{parkId}/zones")
    public ResponseEntity<ApiResponse<List<ParkDto.ZoneResponse>>> getZones(@PathVariable Long parkId) {
        return ResponseEntity.ok(ApiResponse.success(parkService.findZonesByPark(parkId).stream().map(ParkDto.ZoneResponse::from).toList()));
    }

    @PostMapping("/{parkId}/zones")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<ApiResponse<ParkDto.ZoneResponse>> createZone(@PathVariable Long parkId, @RequestBody Zone zone) {
        return ResponseEntity.ok(ApiResponse.success(ParkDto.ZoneResponse.from(parkService.createZone(parkId, zone))));
    }

    @PutMapping("/zones/{zoneId}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<ApiResponse<ParkDto.ZoneResponse>> updateZone(@PathVariable Long zoneId, @RequestBody Zone zone) {
        return ResponseEntity.ok(ApiResponse.success(ParkDto.ZoneResponse.from(parkService.updateZone(zoneId, zone))));
    }

    @DeleteMapping("/zones/{zoneId}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<ApiResponse<ParkDto.ZoneResponse>> closeZone(@PathVariable Long zoneId) {
        return ResponseEntity.ok(ApiResponse.success(ParkDto.ZoneResponse.from(parkService.closeZone(zoneId))));
    }
}
