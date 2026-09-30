package com.smartpark.domain.auth.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.domain.auth.dto.AuthDto;
import com.smartpark.domain.auth.entity.PasswordResetSession;
import com.smartpark.domain.auth.entity.PasswordResetToken;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.auth.repository.PasswordResetSessionRepository;
import com.smartpark.domain.auth.repository.PasswordResetTokenRepository;
import com.smartpark.domain.auth.repository.RoleRepository;
import com.smartpark.domain.auth.repository.UserRepository;
import com.smartpark.domain.customer.repository.CustomerRepository;
import com.smartpark.domain.notification.email.EmailNotificationService;
import com.smartpark.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {
    @Mock UserRepository users; @Mock PasswordEncoder encoder; @Mock JwtService jwt;
    @Mock StringRedisTemplate redis; @Mock SecurityAuditService audits; @Mock UserDetailsService userDetails;
    @Mock RoleRepository roles; @Mock CustomerRepository customers; @Mock PasswordResetTokenRepository otps;
    @Mock PasswordResetSessionRepository sessions; @Mock EmailNotificationService emails;
    @Mock PasswordResetRateLimiter rateLimiter; @Mock ApplicationEventPublisher events;
    PasswordResetProperties properties; AuthService service;

    @BeforeEach void setup() {
        properties = new PasswordResetProperties(); properties.setMinimumResponseMillis(0);
        service = new AuthService(users, encoder, jwt, redis, audits, userDetails, roles, customers,
                otps, sessions, emails, rateLimiter, properties, events);
    }

    @Test void requestNormalizesEmailHashesSixDigitOtpAndQueuesEmail() {
        User user = activeUser();
        when(users.findByEmailForUpdate("person@example.com")).thenReturn(Optional.of(user));
        when(encoder.encode(anyString())).thenReturn("bcrypt-otp");
        when(otps.saveAndFlush(any())).thenAnswer(call -> { PasswordResetToken otp = call.getArgument(0); otp.setId(44L); return otp; });

        service.requestPasswordResetOtp(request(" PERSON@Example.com "), "127.0.0.1");

        ArgumentCaptor<PasswordResetToken> otpCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(otps).saveAndFlush(otpCaptor.capture());
        PasswordResetToken stored = otpCaptor.getValue();
        assertThat(stored.getEmailNormalized()).isEqualTo("person@example.com");
        assertThat(stored.getStatus()).isEqualTo(PasswordResetToken.Status.PENDING);
        assertThat(stored.getOtpHash()).isEqualTo("bcrypt-otp");
        verify(encoder).encode(argThat(value -> value.toString().matches("\\d{6}")));
        verify(emails).enqueuePasswordResetOtp(eq(user), argThat(value -> value.matches("\\d{6}")), eq(44L), eq(10));
        verify(otps).invalidateActiveForUser(eq(7L), any());
        verify(rateLimiter).checkRequest("person@example.com", "127.0.0.1");
    }

    @Test void unknownEmailNeverQueuesOtpOrEmail() {
        when(users.findByEmailForUpdate("missing@example.com")).thenReturn(Optional.empty());
        service.requestPasswordResetOtp(request("missing@example.com"), "127.0.0.1");
        verify(rateLimiter).checkRequest("missing@example.com", "127.0.0.1");
        verifyNoInteractions(emails, otps, sessions);
    }

    @Test void invalidOtpIncrementsAttemptsAndFifthLocksOtp() {
        PasswordResetToken otp = otp(activeUser()); otp.setAttemptCount(4);
        when(otps.findByEmailNormalizedForUpdate("person@example.com")).thenReturn(List.of(otp));
        when(encoder.matches("000000", "bcrypt-otp")).thenReturn(false);
        assertThatThrownBy(() -> service.verifyPasswordResetOtp(verifyOtpRequest("person@example.com", "000000")))
                .isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.getErrorCode()).isEqualTo("ERR-AUTH-OTP-LOCKED"));
        assertThat(otp.getAttemptCount()).isEqualTo(5);
        assertThat(otp.getStatus()).isEqualTo(PasswordResetToken.Status.LOCKED);
    }

    @Test void validOtpCreatesOneTimeResetSession() {
        PasswordResetToken otp = otp(activeUser());
        when(otps.findByEmailNormalizedForUpdate("person@example.com")).thenReturn(List.of(otp));
        when(encoder.matches("123456", "bcrypt-otp")).thenReturn(true);
        AuthDto.ForgotPasswordVerifyResponse response = service.verifyPasswordResetOtp(verifyOtpRequest("person@example.com", "123456"));
        assertThat(response.getResetSessionToken()).hasSizeGreaterThanOrEqualTo(43);
        assertThat(response.getExpiresInSeconds()).isEqualTo(600);
        assertThat(otp.getStatus()).isEqualTo(PasswordResetToken.Status.VERIFIED);
        verify(sessions).save(argThat(session -> session.getTokenHash().matches("[0-9a-f]{64}")));
    }

    @Test void resetUsesVerifiedSessionRevokesSessionsAndQueuesPasswordChangedEmail() {
        User user = activeUser(); PasswordResetToken otp = otp(user); otp.setStatus(PasswordResetToken.Status.VERIFIED);
        PasswordResetSession session = PasswordResetSession.builder().id(9L).user(user).passwordResetToken(otp)
                .tokenHash("hash").expiresAt(LocalDateTime.now().plusMinutes(10)).build();
        when(sessions.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(session));
        when(encoder.encode("NewPassword1")).thenReturn("bcrypt-password");
        when(redis.keys("RT:7:*")).thenReturn(Set.of("RT:7:device"));
        service.resetPassword(reset("NewPassword1", "NewPassword1"));
        assertThat(otp.getStatus()).isEqualTo(PasswordResetToken.Status.USED);
        assertThat(session.getUsedAt()).isNotNull();
        verify(redis).delete(Set.of("RT:7:device"));
        verify(emails).enqueuePasswordChanged(user, otp.getId());
    }

    @Test void expiredOrUsedSessionCannotResetPassword() {
        PasswordResetSession expired = PasswordResetSession.builder().user(activeUser()).passwordResetToken(otp(activeUser()))
                .tokenHash("hash").expiresAt(LocalDateTime.now().minusSeconds(1)).build();
        when(sessions.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(expired));
        assertThatThrownBy(() -> service.resetPassword(reset("NewPassword1", "NewPassword1")))
                .isInstanceOfSatisfying(BusinessException.class, error -> assertThat(error.getErrorCode()).isEqualTo("ERR-AUTH-RESET-EXPIRED"));
    }

    private User activeUser() { return User.builder().id(7L).username("person").email("person@example.com").passwordHash("old").status(User.UserStatus.ACTIVE).build(); }
    private PasswordResetToken otp(User user) { return PasswordResetToken.builder().id(88L).user(user).emailNormalized("person@example.com").otpHash("bcrypt-otp").status(PasswordResetToken.Status.PENDING).expiresAt(LocalDateTime.now().plusMinutes(10)).build(); }
    private AuthDto.ForgotPasswordRequest request(String email) { AuthDto.ForgotPasswordRequest value = new AuthDto.ForgotPasswordRequest(); value.setEmail(email); return value; }
    private AuthDto.VerifyForgotPasswordOtpRequest verifyOtpRequest(String email, String code) { AuthDto.VerifyForgotPasswordOtpRequest value = new AuthDto.VerifyForgotPasswordOtpRequest(); value.setEmail(email); value.setOtp(code); return value; }
    private AuthDto.ResetPasswordRequest reset(String password, String confirmation) { AuthDto.ResetPasswordRequest value = new AuthDto.ResetPasswordRequest(); value.setResetSessionToken("session-token"); value.setNewPassword(password); value.setConfirmPassword(confirmation); return value; }
}
