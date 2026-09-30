package com.smartpark.domain.auth.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.auth.dto.AuthDto;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.auth.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Page<AuthDto.UserResponse>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(userService.findAll(pageable)));
    }

    @PostMapping("/staff")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AuthDto.UserResponse>> createStaff(@Valid @RequestBody AuthDto.RegisterRequest request) {
        return ResponseEntity.ok(ApiResponse.success(userService.createStaff(request)));
    }

    @PutMapping("/{id}/status")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AuthDto.UserResponse>> updateStatus(@PathVariable Long id, @RequestParam User.UserStatus status) {
        return ResponseEntity.ok(ApiResponse.success(userService.updateUserStatus(id, status)));
    }
}
