package com.smartpark.domain.auth.dto;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthDtoSecretToStringTest {
    @Test
    void requestToStringNeverContainsPasswordsOrTokens() {
        AuthDto.LoginRequest login = new AuthDto.LoginRequest();
        login.setUsername("alice");
        login.setPassword("NeverLogPassword1");
        login.setDeviceId("device");
        AuthDto.ResetPasswordRequest reset = new AuthDto.ResetPasswordRequest();
        reset.setResetSessionToken("NeverLogResetToken");
        reset.setNewPassword("NeverLogNewPassword1");
        reset.setConfirmPassword("NeverLogNewPassword1");
        AuthDto.RefreshTokenRequest refresh = new AuthDto.RefreshTokenRequest();
        refresh.setRefreshToken("NeverLogRefreshToken");
        refresh.setDeviceId("device");

        assertThat(login.toString()).contains("alice").doesNotContain("NeverLogPassword1");
        assertThat(reset.toString()).doesNotContain("NeverLogResetToken", "NeverLogNewPassword1");
        assertThat(refresh.toString()).doesNotContain("NeverLogRefreshToken");
    }
}
