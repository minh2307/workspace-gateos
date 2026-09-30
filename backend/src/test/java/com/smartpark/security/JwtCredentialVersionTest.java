package com.smartpark.security;

import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtCredentialVersionTest {
    @Test
    void passwordResetInvalidatesPreviouslyIssuedAccessToken() {
        UserRepository users = mock(UserRepository.class);
        User account = User.builder().username("alice").status(User.UserStatus.ACTIVE).build();
        when(users.findByUsername("alice")).thenReturn(Optional.of(account));
        JwtService service = new JwtService(users);
        ReflectionTestUtils.setField(service, "jwtSecret", "jwt-test-secret-at-least-thirty-two-characters-long");
        ReflectionTestUtils.setField(service, "accessTokenExpirationMs", 900_000L);
        ReflectionTestUtils.setField(service, "refreshTokenExpirationMs", 604_800_000L);
        UserDetails principal = org.springframework.security.core.userdetails.User.withUsername("alice")
                .password("ignored").authorities("ROLE_CUSTOMER").build();

        String oldToken = service.generateAccessToken(principal);
        assertThat(service.isTokenValid(oldToken, principal)).isTrue();

        account.setCredentialsChangedAt(LocalDateTime.now());
        assertThat(service.isTokenValid(oldToken, principal)).isFalse();
        assertThat(service.isTokenValid(service.generateAccessToken(principal), principal)).isTrue();
    }
}
