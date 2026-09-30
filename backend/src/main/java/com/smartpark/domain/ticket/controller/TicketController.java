package com.smartpark.domain.ticket.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.common.exception.ConflictException;
import com.smartpark.domain.ticket.entity.CheckIn;
import com.smartpark.domain.ticket.entity.Ticket;
import com.smartpark.domain.ticket.service.TicketService;
import com.smartpark.domain.ticket.dto.TicketResponse;
import com.smartpark.domain.ticket.dto.CheckInResponse;
import com.smartpark.domain.ticket.dto.CheckInHistoryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'CUSTOMER')")
    public ResponseEntity<ApiResponse<?>> findAll(
            @RequestParam(required = false) String orderId,
            Pageable pageable) {
        if (orderId != null && !orderId.isEmpty()) {
            return ResponseEntity.ok(ApiResponse.success(ticketService.findByOrderCode(orderId)
                    .stream().map(TicketResponse::from).toList()));
        }
        return ResponseEntity.ok(ApiResponse.success(ticketService.findAll(pageable).map(TicketResponse::from)));
    }

    @GetMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'CUSTOMER')")
    public ResponseEntity<ApiResponse<TicketResponse>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(TicketResponse.from(ticketService.findById(id))));
    }

    @GetMapping("/code/{code}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'CUSTOMER')")
    public ResponseEntity<ApiResponse<TicketResponse>> findByCode(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.success(TicketResponse.from(ticketService.findByCode(code))));
    }

    @PostMapping("/reserve")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<List<TicketResponse>>> reserveTickets(
            @RequestParam Long customerId,
            @RequestParam Long ticketTypeId,
            @RequestParam int quantity,
            @RequestParam(required = false) LocalDate validDate) {
        throw new ConflictException("CHECKOUT_REQUIRED",
                "Direct ticket reservation is disabled; use /api/v1/orders/checkout so inventory is reserved safely");
    }

    @PostMapping("/confirm")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<List<TicketResponse>>> confirmTickets(@RequestBody List<Long> ticketIds) {
        return ResponseEntity.ok(ApiResponse.success(ticketService.confirmTickets(ticketIds)
                .stream().map(TicketResponse::from).toList()));
    }

    @PostMapping("/release")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<Void>> releaseTickets(@RequestBody List<Long> ticketIds) {
        ticketService.releaseTickets(ticketIds);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PostMapping("/check-in/{code}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<CheckInResponse>> checkIn(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.success(CheckInResponse.from(ticketService.checkIn(code))));
    }

    @GetMapping("/check-ins")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF', 'EMPLOYEE')")
    public ResponseEntity<ApiResponse<Page<CheckInHistoryResponse>>> checkInHistory(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(ticketService.checkInHistory(pageable).map(CheckInHistoryResponse::from)));
    }
}
