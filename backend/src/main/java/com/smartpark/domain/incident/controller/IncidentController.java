package com.smartpark.domain.incident.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.incident.entity.Incident;
import com.smartpark.domain.incident.service.IncidentService;
import com.smartpark.domain.incident.dto.IncidentDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/incidents")
@RequiredArgsConstructor
@org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'EMPLOYEE')")
public class IncidentController {

    private final IncidentService incidentService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<IncidentDto.Response>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(incidentService.findAll(pageable).map(IncidentDto.Response::from)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<IncidentDto.Response>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(IncidentDto.Response.from(incidentService.findById(id))));
    }

    @PostMapping
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<ApiResponse<IncidentDto.Response>> create(@RequestBody IncidentDto.CreateRequest request) {
        return ResponseEntity.ok(ApiResponse.success(IncidentDto.Response.from(incidentService.create(request))));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<IncidentDto.Response>> updateStatus(@PathVariable Long id, @RequestParam Incident.IncidentStatus status) {
        return ResponseEntity.ok(ApiResponse.success(IncidentDto.Response.from(incidentService.updateStatus(id, status))));
    }
}
