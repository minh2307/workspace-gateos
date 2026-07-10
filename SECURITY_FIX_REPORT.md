# Security Fix Report

## 1. CORS Security
- **Vulnerability**: System allowed wildcard `*` for all origins.
- **Root cause**: `CorsConfiguration` was set with `setAllowedOriginPatterns(List.of("*"))`.
- **Solution**: Replaced wildcard with exact domains loaded from `application.yml` (`app.cors.allowed-origins`).
- **Changed files**: `SecurityConfig.java`, `application.yml`

## 2. RBAC Authorization
- **Vulnerability**: Lack of granular access control on sensitive endpoints.
- **Root cause**: Method-level and class-level `@PreAuthorize` annotations were missing.
- **Solution**: Added `@PreAuthorize` to critical controllers (`EmployeeController`, `TicketController`, `BookingController`, `PaymentController`, `BiController`) based on user roles (`ADMIN`, `ANALYST`, `STAFF`, `CUSTOMER`).
- **Changed files**: `EmployeeController.java`, `TicketController.java`, `BookingController.java`, `PaymentController.java`, etc.

## 3. Security Audit Logging
- **Vulnerability**: Incomplete audit logs, missing client IP address tracking.
- **Root cause**: No centralized auditing service, IP address extraction logic was absent.
- **Solution**: Created `SecurityAuditService` to extract client IP from `X-Forwarded-For` and `RemoteAddr` headers. Injected this service into `AuthService` to log authentication events.
- **Changed files**: `SecurityAuditService.java`, `AuthService.java`

## 4. Password Policy
- **Vulnerability**: Weak passwords could be used during registration or password change.
- **Root cause**: No custom validation logic for strong passwords in DTOs.
- **Solution**: Implemented `@ValidPassword` constraint and `PasswordConstraintValidator` to enforce min 8 chars, 1 uppercase, 1 lowercase, 1 number. Applied to `RegisterRequest` and `ChangePasswordRequest`.
- **Changed files**: `ValidPassword.java`, `PasswordConstraintValidator.java`, `AuthDto.java`

## 5. Redis Rate Limiting
- **Vulnerability**: In-memory `ConcurrentHashMap` for rate limiting could lead to memory leaks and wasn't distributed across nodes.
- **Root cause**: `RateLimitFilter` used local caching.
- **Solution**: Integrated Bucket4j with Redis via `LettuceBasedProxyManager` in `RateLimitConfig` and updated `RateLimitFilter` to use distributed rate limiting for `/auth/login`, `/auth/register`, and `/auth/refresh`.
- **Changed files**: `RateLimitConfig.java`, `RateLimitFilter.java`

## 6. JWT Improvement
- **Vulnerability**: Revoked/logged out tokens were blacklisted with a hardcoded TTL (15 minutes).
- **Root cause**: `AuthService.logout()` did not check the token's actual expiration time.
- **Solution**: Added `getRemainingTimeInSeconds` to `JwtService`. `AuthService` now sets the Redis TTL equal to the token's exact remaining lifetime.
- **Changed files**: `JwtService.java`, `AuthService.java`

## 7. Multi-Device Refresh Token
- **Vulnerability**: Refresh tokens were stored as `RT:{username}`, restricting users to one active device.
- **Root cause**: Key design didn't account for device identifiers.
- **Solution**: Added `deviceId` field to `LoginRequest`, `RefreshTokenRequest`, and `Device-Id` header to `/logout` API. Refresh tokens are now stored as `RT:{userId}:{deviceId}` in Redis.
- **Changed files**: `AuthDto.java`, `AuthService.java`, `AuthController.java`
