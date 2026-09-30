package com.smartpark.domain.auth.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.auth.dto.AuthDto;
import com.smartpark.domain.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthDto.TokenResponse>> login(@Valid @RequestBody AuthDto.LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authService.login(request)));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthDto.UserResponse>> register(@Valid @RequestBody AuthDto.RegisterRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authService.register(request)));
    }

    @PostMapping("/forgot-password/request")
    public ResponseEntity<ApiResponse<Void>> requestForgotPasswordOtp(@Valid @RequestBody AuthDto.ForgotPasswordRequest request,
                                                                       HttpServletRequest httpRequest) {
        authService.requestPasswordResetOtp(request, httpRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.success("Nếu email hợp lệ và tồn tại trong hệ thống, mã xác nhận sẽ được gửi.", null));
    }

    @PostMapping("/forgot-password/resend")
    public ResponseEntity<ApiResponse<Void>> resendForgotPasswordOtp(@Valid @RequestBody AuthDto.ForgotPasswordRequest request,
                                                                      HttpServletRequest httpRequest) {
        authService.resendPasswordResetOtp(request, httpRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.success("Nếu email hợp lệ và tồn tại trong hệ thống, mã xác nhận sẽ được gửi.", null));
    }

    @PostMapping("/forgot-password/verify")
    public ResponseEntity<ApiResponse<AuthDto.ForgotPasswordVerifyResponse>> verifyForgotPasswordOtp(
            @Valid @RequestBody AuthDto.VerifyForgotPasswordOtpRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authService.verifyPasswordResetOtp(request)));
    }

    @PostMapping("/forgot-password/reset")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody AuthDto.ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<AuthDto.UserResponse>> me(@AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.success(authService.getMe(userDetails.getUsername())));
    }

    @PostMapping("/refresh-token")
    public ResponseEntity<ApiResponse<AuthDto.TokenResponse>> refreshToken(@Valid @RequestBody AuthDto.RefreshTokenRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authService.refreshToken(request)));
    }

    @PostMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody AuthDto.ChangePasswordRequest request) {
        authService.changePassword(userDetails.getUsername(), request);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestHeader("Authorization") String authHeader,
            @RequestHeader(value = "Device-Id", required = false) String deviceId) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            authService.logout(userDetails.getUsername(), authHeader.substring(7), deviceId);
        }
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
