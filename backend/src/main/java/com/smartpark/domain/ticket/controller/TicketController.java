package com.smartpark.domain.ticket.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.ticket.entity.Ticket;
import com.smartpark.domain.ticket.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @GetMapping
    public ResponseEntity<ApiResponse<Page<Ticket>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(ticketService.findAll(pageable)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Ticket>> findById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(ticketService.findById(id)));
    }

    @GetMapping("/code/{code}")
    public ResponseEntity<ApiResponse<Ticket>> findByCode(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.success(ticketService.findByCode(code)));
    }

    @PostMapping("/issue")
    public ResponseEntity<ApiResponse<Ticket>> issueTicket(@RequestParam Long customerId, @RequestParam Long ticketTypeId) {
        return ResponseEntity.ok(ApiResponse.success(ticketService.issueTicket(customerId, ticketTypeId)));
    }

    @PostMapping("/check-in/{code}")
    public ResponseEntity<ApiResponse<Ticket>> checkIn(@PathVariable String code) {
        return ResponseEntity.ok(ApiResponse.success(ticketService.checkIn(code)));
    }
}
