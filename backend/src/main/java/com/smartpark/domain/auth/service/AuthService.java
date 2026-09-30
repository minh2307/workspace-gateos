package com.smartpark.domain.auth.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.auth.dto.AuthDto;
import com.smartpark.domain.auth.entity.PasswordResetToken;
import com.smartpark.domain.auth.entity.PasswordResetSession;
import com.smartpark.domain.auth.entity.SecurityAuditLog;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.auth.repository.PasswordResetTokenRepository;
import com.smartpark.domain.auth.repository.PasswordResetSessionRepository;
import com.smartpark.domain.auth.repository.UserRepository;
import com.smartpark.domain.auth.repository.RoleRepository;
import com.smartpark.domain.customer.entity.Customer;
import com.smartpark.domain.customer.repository.CustomerRepository;
import com.smartpark.domain.notification.email.EmailNotificationService;
import com.smartpark.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final StringRedisTemplate redisTemplate;
    private final SecurityAuditService securityAuditService;
    private final UserDetailsService userDetailsService;
    private final RoleRepository roleRepository;
    private final CustomerRepository customerRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordResetSessionRepository passwordResetSessionRepository;
    private final EmailNotificationService emailNotifications;
    private final PasswordResetRateLimiter passwordResetRateLimiter;
    private final PasswordResetProperties passwordResetProperties;
    private final ApplicationEventPublisher events;

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCK_TIME_DURATION = 15; // minutes

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public AuthDto.TokenResponse login(AuthDto.LoginRequest request) {
        User user = userRepository.findByUsernameWithRoles(request.getUsername())
                .orElseThrow(() -> new BadCredentialsException("Tên đăng nhập hoặc mật khẩu không đúng."));

        if (user.getStatus() == User.UserStatus.DISABLED) {
            throw new BusinessException("ERR-AUTH-001", "Tài khoản đã bị vô hiệu hóa.");
        }

        if (user.getStatus() == User.UserStatus.LOCKED ||
            (user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now()))) {
            throw new BusinessException("ERR-AUTH-001", "Tài khoản đang bị khóa. Vui lòng thử lại sau.");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            int newFailures = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(newFailures);
            if (newFailures >= MAX_FAILED_ATTEMPTS) {
                user.setLockedUntil(LocalDateTime.now().plusMinutes(LOCK_TIME_DURATION));
                user.setStatus(User.UserStatus.LOCKED);
            }
            userRepository.save(user);
            securityAuditService.logAudit(user.getId(), "LOGIN_FAILED");
            throw new BadCredentialsException("Tên đăng nhập hoặc mật khẩu không đúng.");
        }

        // Successful login
        if (user.getFailedLoginAttempts() > 0 || user.getStatus() == User.UserStatus.LOCKED) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
            user.setStatus(User.UserStatus.ACTIVE);
            userRepository.save(user);
        }

        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getUsername());

        String accessToken = jwtService.generateAccessToken(userDetails);
        String refreshToken = jwtService.generateRefreshToken(userDetails);

        // Store refresh token in Redis (7 days TTL)
        redisTemplate.opsForValue().set("RT:" + user.getId() + ":" + request.getDeviceId(), refreshToken, 7, TimeUnit.DAYS);

        securityAuditService.logAudit(user.getId(), "LOGIN_SUCCESS");
        log.info("[USER LOGIN] username={}", user.getUsername());

        AuthDto.UserResponse userResponse = new AuthDto.UserResponse();
        userResponse.setId(user.getId());
        userResponse.setUsername(user.getUsername());
        userResponse.setEmail(user.getEmail());
        userResponse.setStatus(user.getStatus().name());

        java.util.List<String> roleCodes = new java.util.ArrayList<>();
        if (user.getRoles() != null) {
            userResponse.setRoles(user.getRoles().stream().map(r -> {
                AuthDto.RoleDto dto = new AuthDto.RoleDto();
                dto.setId(r.getId());
                dto.setCode(r.getCode());
                dto.setName(r.getName());
                roleCodes.add(r.getCode());
                return dto;
            }).collect(Collectors.toList()));
        } else {
            userResponse.setRoles(java.util.Collections.emptyList());
        }

        return new AuthDto.TokenResponse(
            accessToken,
            refreshToken,
            jwtService.getAccessTokenExpirationMs() / 1000,
            userResponse,
            roleCodes
        );
    }

    @Transactional
    public AuthDto.UserResponse register(AuthDto.RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BusinessException("ERR-AUTH-002", "Tên đăng nhập '" + request.getUsername() + "' đã tồn tại.");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException("ERR-AUTH-003", "Email '" + request.getEmail() + "' đã được sử dụng.");
        }

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .status(User.UserStatus.ACTIVE)
                .build();

        // Assign default CUSTOMER role
        com.smartpark.domain.auth.entity.Role customerRole = roleRepository.findByCode("CUSTOMER")
                .orElseThrow(() -> new IllegalStateException("CUSTOMER role is not configured"));
        user.setRoles(java.util.Collections.singleton(customerRole));

        User saved = userRepository.save(user);
        customerRepository.save(Customer.builder().userId(saved.getId()).fullName(saved.getUsername())
                .status(Customer.CustomerStatus.ACTIVE).build());

        log.info("[USER REGISTERED] username={}", saved.getUsername());

        AuthDto.UserResponse response = new AuthDto.UserResponse();
        response.setId(saved.getId());
        response.setUsername(saved.getUsername());
        response.setEmail(saved.getEmail());
        response.setStatus(saved.getStatus().name());

        // Add roles (usually empty for just-registered user, or default roles)
        if (saved.getRoles() != null) {
            response.setRoles(saved.getRoles().stream().map(r -> {
                AuthDto.RoleDto dto = new AuthDto.RoleDto();
                dto.setId(r.getId());
                dto.setCode(r.getCode());
                dto.setName(r.getName());
                return dto;
            }).collect(Collectors.toList()));
        } else {
            response.setRoles(java.util.Collections.emptyList());
        }

        return response;
    }

    @Transactional(readOnly = true)
    public AuthDto.UserResponse getMe(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", username));

        AuthDto.UserResponse response = new AuthDto.UserResponse();
        response.setId(user.getId());
        response.setUsername(user.getUsername());
        response.setEmail(user.getEmail());
        response.setStatus(user.getStatus().name());

        if (user.getRoles() != null) {
            response.setRoles(user.getRoles().stream().map(r -> {
                AuthDto.RoleDto dto = new AuthDto.RoleDto();
                dto.setId(r.getId());
                dto.setCode(r.getCode());
                dto.setName(r.getName());
                return dto;
            }).collect(Collectors.toList()));
        } else {
            response.setRoles(java.util.Collections.emptyList());
        }

        return response;
    }

    @Transactional
    public AuthDto.TokenResponse refreshToken(AuthDto.RefreshTokenRequest request) {
        String token = request.getRefreshToken();
        String username;
        try {
            username = jwtService.extractUsername(token);
            String type = jwtService.extractClaim(token, claims -> claims.get("type", String.class));
            if (!"refresh".equals(type)) {
                throw new BusinessException("ERR-AUTH-004", "Token không phải là refresh token hợp lệ.");
            }
        } catch (Exception e) {
            throw new BusinessException("ERR-AUTH-005", "Refresh token không hợp lệ hoặc đã hết hạn.");
        }

        User user = userRepository.findByUsernameWithRoles(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", username));

        if (user.getStatus() != User.UserStatus.ACTIVE) {
            throw new BusinessException("ERR-AUTH-006", "Tài khoản không hoạt động.");
        }

        // Check if token exists in Redis
        String savedToken = redisTemplate.opsForValue().get("RT:" + user.getId() + ":" + request.getDeviceId());
        if (savedToken == null || !savedToken.equals(token)) {
            throw new BusinessException("ERR-AUTH-007", "Refresh token đã bị thu hồi hoặc không hợp lệ.");
        }

        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getUsername());

        if (!jwtService.isTokenValid(token, userDetails)) {
            throw new BusinessException("ERR-AUTH-007", "Refresh token không hợp lệ.");
        }

        String newAccessToken = jwtService.generateAccessToken(userDetails);
        String newRefreshToken = jwtService.generateRefreshToken(userDetails);

        // Rotate
        redisTemplate.opsForValue().set("RT:" + user.getId() + ":" + request.getDeviceId(), newRefreshToken, 7, TimeUnit.DAYS);

        log.info("[TOKEN REFRESHED] username={}", username);

        AuthDto.UserResponse userResponse = new AuthDto.UserResponse();
        userResponse.setId(user.getId());
        userResponse.setUsername(user.getUsername());
        userResponse.setEmail(user.getEmail());
        userResponse.setStatus(user.getStatus().name());

        java.util.List<String> roleCodes = new java.util.ArrayList<>();
        if (user.getRoles() != null) {
            userResponse.setRoles(user.getRoles().stream().map(r -> {
                AuthDto.RoleDto dto = new AuthDto.RoleDto();
                dto.setId(r.getId());
                dto.setCode(r.getCode());
                dto.setName(r.getName());
                roleCodes.add(r.getCode());
                return dto;
            }).collect(Collectors.toList()));
        } else {
            userResponse.setRoles(java.util.Collections.emptyList());
        }

        return new AuthDto.TokenResponse(
            newAccessToken,
            newRefreshToken,
            jwtService.getAccessTokenExpirationMs() / 1000,
            userResponse,
            roleCodes
        );
    }

    @Transactional
    public void logout(String username, String accessToken, String deviceId) {
        User user = userRepository.findByUsername(username).orElse(null);
        if (user != null) {
            // Delete refresh token for this device
            if (deviceId != null) {
                redisTemplate.delete("RT:" + user.getId() + ":" + deviceId);
            }
            // Blacklist access token with remaining TTL
            long remainingTime = jwtService.getRemainingTimeInSeconds(accessToken);
            if (remainingTime > 0) {
                redisTemplate.opsForValue().set("BL:" + accessToken, "blacklisted", remainingTime, TimeUnit.SECONDS);
            }
            securityAuditService.logAudit(user.getId(), "LOGOUT");
            log.info("[USER LOGOUT] username={}, deviceId={}", username, deviceId);
        }
    }

    @Transactional
    public void changePassword(String username, AuthDto.ChangePasswordRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", username));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BusinessException("ERR-AUTH-008", "Mật khẩu hiện tại không đúng.");
        }

        if (request.getCurrentPassword().equals(request.getNewPassword())) {
            throw new BusinessException("ERR-AUTH-009", "Mật khẩu mới phải khác mật khẩu hiện tại.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setCredentialsChangedAt(LocalDateTime.now());
        userRepository.save(user);

        // Revoke tokens on password change (delete all devices)
        java.util.Set<String> keys = redisTemplate.keys("RT:" + user.getId() + ":*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }

        securityAuditService.logAudit(user.getId(), "PASSWORD_CHANGE");
        log.info("[PASSWORD CHANGED] username={}", username);
    }

    @Transactional
    public void requestPasswordResetOtp(AuthDto.ForgotPasswordRequest request, String clientIp) {
        createPasswordResetOtp(request.getEmail(), clientIp, false);
    }

    @Transactional
    public void resendPasswordResetOtp(AuthDto.ForgotPasswordRequest request, String clientIp) {
        createPasswordResetOtp(request.getEmail(), clientIp, true);
    }

    private void createPasswordResetOtp(String email, String clientIp, boolean resend) {
        long started = System.nanoTime();
        String canonicalEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
        try {
            if (resend) passwordResetRateLimiter.checkResend(canonicalEmail, clientIp);
            else passwordResetRateLimiter.checkRequest(canonicalEmail, clientIp);
            userRepository.findByEmailForUpdate(canonicalEmail)
                    .filter(user -> user.getStatus() == User.UserStatus.ACTIVE)
                    .ifPresent(user -> {
                        LocalDateTime now = LocalDateTime.now();
                        passwordResetTokenRepository.invalidateActiveForUser(user.getId(), now);
                        passwordResetSessionRepository.invalidateActiveForUser(user.getId(), now);
                        String rawOtp = newOtp();
                        PasswordResetToken token = PasswordResetToken.builder()
                                .user(user)
                                .emailNormalized(canonicalEmail)
                                .otpHash(passwordEncoder.encode(rawOtp))
                                .status(PasswordResetToken.Status.PENDING)
                                .requestIpHash(sha256(clientIp == null ? "unknown" : clientIp))
                                .expiresAt(now.plusMinutes(passwordResetProperties.getOtpTtlMinutes()))
                                .build();
                        passwordResetTokenRepository.saveAndFlush(token);
                        emailNotifications.enqueuePasswordResetOtp(user, rawOtp, token.getId(),
                                passwordResetProperties.getOtpTtlMinutes());
                        securityAuditService.logAudit(user.getId(), resend ? "PASSWORD_RESET_OTP_RESENT" : "PASSWORD_RESET_OTP_REQUESTED");
                    });
        } finally {
            padPasswordResetResponse(started);
        }
    }

    @Transactional
    public AuthDto.ForgotPasswordVerifyResponse verifyPasswordResetOtp(AuthDto.VerifyForgotPasswordOtpRequest request) {
        String canonicalEmail = request.getEmail().trim().toLowerCase(java.util.Locale.ROOT);
        PasswordResetToken token = passwordResetTokenRepository.findByEmailNormalizedForUpdate(canonicalEmail).stream()
                .findFirst().orElseThrow(() -> invalidOtp());
        LocalDateTime now = LocalDateTime.now();
        if (token.getStatus() == PasswordResetToken.Status.LOCKED) {
            throw new BusinessException("ERR-AUTH-OTP-LOCKED", "Mã xác nhận đã bị khóa. Vui lòng yêu cầu mã mới.");
        }
        if (token.getStatus() == PasswordResetToken.Status.USED || token.getStatus() == PasswordResetToken.Status.INVALIDATED
                || token.getStatus() == PasswordResetToken.Status.VERIFIED || token.getStatus() == PasswordResetToken.Status.FAILED) {
            throw invalidOtp();
        }
        if (!token.getExpiresAt().isAfter(now)) {
            token.setStatus(PasswordResetToken.Status.INVALIDATED);
            token.setInvalidatedAt(now);
            passwordResetTokenRepository.save(token);
            throw new BusinessException("ERR-AUTH-OTP-EXPIRED", "Mã xác nhận đã hết hạn. Vui lòng yêu cầu mã mới.");
        }
        if (!passwordEncoder.matches(request.getOtp(), token.getOtpHash())) {
            int attempts = token.getAttemptCount() + 1;
            token.setAttemptCount(attempts);
            if (attempts >= passwordResetProperties.getMaxOtpAttempts()) {
                token.setStatus(PasswordResetToken.Status.LOCKED);
                token.setLockedAt(now);
            }
            passwordResetTokenRepository.save(token);
            if (token.getStatus() == PasswordResetToken.Status.LOCKED) {
                throw new BusinessException("ERR-AUTH-OTP-LOCKED", "Mã xác nhận đã bị khóa. Vui lòng yêu cầu mã mới.");
            }
            throw invalidOtp();
        }
        token.setStatus(PasswordResetToken.Status.VERIFIED);
        token.setVerifiedAt(now);
        passwordResetTokenRepository.saveAndFlush(token);
        passwordResetSessionRepository.invalidateActiveForUser(token.getUser().getId(), now);
        String rawSessionToken = newResetSessionToken();
        passwordResetSessionRepository.save(PasswordResetSession.builder()
                .user(token.getUser()).passwordResetToken(token).tokenHash(sha256(rawSessionToken))
                .expiresAt(now.plusMinutes(passwordResetProperties.getResetSessionTtlMinutes())).build());
        securityAuditService.logAudit(token.getUser().getId(), "PASSWORD_RESET_OTP_VERIFIED");
        return new AuthDto.ForgotPasswordVerifyResponse(rawSessionToken,
                passwordResetProperties.getResetSessionTtlMinutes() * 60L);
    }

    @Transactional
    public void resetPassword(AuthDto.ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException("ERR-AUTH-RESET-PASSWORD-MISMATCH", "Mật khẩu xác nhận không khớp.");
        }
        PasswordResetSession session = passwordResetSessionRepository.findByTokenHashForUpdate(sha256(request.getResetSessionToken()))
                .orElseThrow(() -> new BusinessException("ERR-AUTH-RESET-INVALID", "Phiên đặt lại mật khẩu không hợp lệ."));
        if (session.getUsedAt() != null) throw new BusinessException("ERR-AUTH-RESET-USED", "Phiên đặt lại mật khẩu đã được sử dụng.");
        if (!session.getExpiresAt().isAfter(LocalDateTime.now())) throw new BusinessException("ERR-AUTH-RESET-EXPIRED", "Phiên đặt lại mật khẩu đã hết hạn.");
        PasswordResetToken token = session.getPasswordResetToken();
        if (token.getStatus() != PasswordResetToken.Status.VERIFIED) {
            throw new BusinessException("ERR-AUTH-RESET-INVALID", "Phiên đặt lại mật khẩu không hợp lệ.");
        }
        User user = session.getUser();
        if (user.getStatus() != User.UserStatus.ACTIVE) {
            throw new BusinessException("ERR-AUTH-RESET-ACCOUNT", "Không thể đặt lại mật khẩu cho tài khoản này.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        LocalDateTime changedAt = LocalDateTime.now();
        user.setCredentialsChangedAt(changedAt);
        token.setUsedAt(changedAt);
        token.setStatus(PasswordResetToken.Status.USED);
        session.setUsedAt(changedAt);
        userRepository.save(user);
        passwordResetTokenRepository.saveAndFlush(token);
        passwordResetSessionRepository.saveAndFlush(session);
        passwordResetTokenRepository.invalidateOtherActiveForUser(user.getId(), token.getId(), changedAt);
        passwordResetSessionRepository.invalidateActiveForUser(user.getId(), changedAt);

        java.util.Set<String> keys = redisTemplate.keys("RT:" + user.getId() + ":*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }

        securityAuditService.logAudit(user.getId(), "PASSWORD_RESET_COMPLETED");
        emailNotifications.enqueuePasswordChanged(user, token.getId());
        log.info("[PASSWORD RESET] username={}", user.getUsername());
    }

    private BusinessException invalidOtp() {
        return new BusinessException("ERR-AUTH-OTP-INVALID", "Mã xác nhận không hợp lệ.");
    }

    private String newResetSessionToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String newOtp() {
        return String.format(java.util.Locale.ROOT, "%06d", new SecureRandom().nextInt(1_000_000));
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder();
            for (byte b : digest) builder.append(String.format("%02x", b));
            return builder.toString();
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private void padPasswordResetResponse(long startedNanos) {
        long minimumNanos = java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(passwordResetProperties.getMinimumResponseMillis());
        long remaining = minimumNanos - (System.nanoTime() - startedNanos);
        if (remaining > 0) java.util.concurrent.locks.LockSupport.parkNanos(remaining);
    }

}
