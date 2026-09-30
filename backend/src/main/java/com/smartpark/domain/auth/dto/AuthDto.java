package com.smartpark.domain.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.smartpark.domain.auth.validation.ValidPassword;
import lombok.Data;
import lombok.ToString;
import java.util.List;

public class AuthDto {

    @Data
    public static class LoginRequest {
        @NotBlank
        private String username;
        @NotBlank
        @ToString.Exclude
        private String password;
        
        @NotBlank
        private String deviceId;
    }

    @Data
    public static class RegisterRequest {
        @NotBlank @Size(min = 3, max = 100)
        private String username;
        @NotBlank @Email
        private String email;
        @NotBlank @ValidPassword
        @ToString.Exclude
        private String password;
    }

    @Data
    public static class RefreshTokenRequest {
        @NotBlank
        @ToString.Exclude
        private String refreshToken;
        
        @NotBlank
        private String deviceId;
    }

    @Data
    public static class ChangePasswordRequest {
        @NotBlank
        @ToString.Exclude
        private String currentPassword;
        @NotBlank @ValidPassword
        @ToString.Exclude
        private String newPassword;
    }

    @Data
    public static class ForgotPasswordRequest {
        @NotBlank @Email
        private String email;
    }

    @Data
    public static class ResetPasswordRequest {
        @NotBlank
        @ToString.Exclude
        private String resetSessionToken;
        @NotBlank @ValidPassword
        @ToString.Exclude
        private String newPassword;
        @NotBlank
        @ToString.Exclude
        private String confirmPassword;
    }

    @Data
    public static class VerifyForgotPasswordOtpRequest {
        @NotBlank @Email
        private String email;
        @NotBlank @jakarta.validation.constraints.Pattern(regexp = "\\d{6}")
        @ToString.Exclude
        private String otp;
    }

    @Data
    public static class ForgotPasswordVerifyResponse {
        @ToString.Exclude
        private final String resetSessionToken;
        private final long expiresInSeconds;
    }

    @Data
    public static class TokenResponse {
        @ToString.Exclude
        private String accessToken;
        @ToString.Exclude
        private String refreshToken;
        private String tokenType = "Bearer";
        private Long expiresIn;
        private UserResponse user;
        private List<String> role;

        public TokenResponse(String accessToken, String refreshToken, Long expiresIn, UserResponse user, List<String> role) {
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
            this.expiresIn = expiresIn;
            this.user = user;
            this.role = role;
        }
    }

    @Data
    public static class UserResponse {
        private Long id;
        private String username;
        private String email;
        private String status;
        private List<RoleDto> roles;
    }

    @Data
    public static class RoleDto {
        private Long id;
        private String code;
        private String name;
    }
}
