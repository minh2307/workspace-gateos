package com.smartpark.domain.notification.email;

import com.smartpark.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/admin/email-notifications") @RequiredArgsConstructor @PreAuthorize("hasRole('ADMIN')")
public class EmailNotificationAdminController {
    private final EmailNotificationService service;
    @GetMapping public ResponseEntity<ApiResponse<Page<EmailNotificationAdminDto>>> all(Pageable p){return ResponseEntity.ok(ApiResponse.success(service.findAll(p).map(EmailNotificationAdminDto::from)));}
    @GetMapping("/{code}") public ResponseEntity<ApiResponse<EmailNotificationAdminDto>> one(@PathVariable String code){return ResponseEntity.ok(ApiResponse.success(EmailNotificationAdminDto.from(service.findByCode(code))));}
    @PostMapping("/{code}/retry") public ResponseEntity<ApiResponse<EmailNotificationAdminDto>> retry(@PathVariable String code){return ResponseEntity.ok(ApiResponse.success(EmailNotificationAdminDto.from(service.manualRetry(code))));}
}
