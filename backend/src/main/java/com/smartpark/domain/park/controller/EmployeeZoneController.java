package com.smartpark.domain.park.controller;

import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.park.dto.ParkDto;
import com.smartpark.domain.park.repository.ZoneRepository;
import com.smartpark.security.ParkAuthorizationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/employee/zones")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('STAFF','EMPLOYEE')")
public class EmployeeZoneController {
    private final ZoneRepository zoneRepository;
    private final ParkAuthorizationService authorizationService;

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<ParkDto.ZoneResponse>>> findAll() {
        return ResponseEntity.ok(ApiResponse.success(zoneRepository.findByParkIdIn(authorizationService.currentEmployeeParkIds())
                .stream().map(ParkDto.ZoneResponse::from).toList()));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<ParkDto.ZoneResponse>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(ParkDto.ZoneResponse.from(zoneRepository
                .findByIdAndParkIdIn(id, authorizationService.currentEmployeeParkIds())
                .orElseThrow(() -> new ResourceNotFoundException("Zone", id)))));
    }
}
