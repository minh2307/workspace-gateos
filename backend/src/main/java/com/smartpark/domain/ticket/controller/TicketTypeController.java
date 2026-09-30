package com.smartpark.domain.ticket.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.ticket.dto.TicketTypeRequest;
import com.smartpark.domain.ticket.dto.TicketTypeResponse;
import com.smartpark.domain.ticket.service.TicketTypeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/ticket-types")
@RequiredArgsConstructor
public class TicketTypeController {

    private final TicketTypeService ticketTypeService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<TicketTypeResponse>>> findAll() {
        return ResponseEntity.ok(ApiResponse.success(ticketTypeService.findAll().stream().map(TicketTypeResponse::from).toList()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TicketTypeResponse>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(TicketTypeResponse.from(ticketTypeService.findById(id))));
    }

    @PostMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<ApiResponse<TicketTypeResponse>> create(@Valid @RequestBody TicketTypeRequest request) {
        return ResponseEntity.ok(ApiResponse.success(TicketTypeResponse.from(ticketTypeService.create(request))));
    }

    @PutMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<ApiResponse<TicketTypeResponse>> update(@PathVariable Long id, @Valid @RequestBody TicketTypeRequest request) {
        return ResponseEntity.ok(ApiResponse.success(TicketTypeResponse.from(ticketTypeService.update(id, request))));
    }

    @DeleteMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<ApiResponse<TicketTypeResponse>> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(TicketTypeResponse.from(ticketTypeService.deactivate(id))));
    }
}
