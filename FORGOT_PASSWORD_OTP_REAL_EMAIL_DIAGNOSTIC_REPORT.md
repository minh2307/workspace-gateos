# SmartPark — Forgot Password Email OTP Real-System Diagnostic

## Status

`BLOCKED_OPERATOR_SECRET_UPDATE`

Underlying delivery state: `BLOCKED_SMTP_AUTHENTICATION`.

The public request path, user lookup, OTP transaction, durable email queue and
scheduled worker all worked on the running Docker system. Gmail rejected the
configured credentials before accepting the message, so no real inbox delivery
or password-reset completion is claimed.

## Root cause

1. **Primary:** Gmail SMTP authentication rejected the backend credential with
   `535 5.7.8 Username and Password not accepted`. The live container has a
   non-empty `MAIL_PASSWORD` of length 17 with no spaces. A Gmail App Password
   must be replaced by the operator with a newly generated 16-character value
   stored without display spaces. Codex did not and must not change this secret.
2. **Required security configuration:** the backend container receives
   `MAIL_PAYLOAD_ENCRYPTION_KEY`, but it is empty. The deployed code previously
   fell back silently to the JWT secret, so this was not the cause of the
   observed `535`; it is nevertheless unsafe key separation. The new code
   requires an explicit key of at least 32 characters and fails fast when email
   is enabled.

## Evidence

### Baseline and container configuration

- `docker compose config --quiet`: PASS.
- Backend and frontend were healthy before diagnosis and remain healthy.
- Backend actuator: HTTP 200, `{"status":"UP"}`.
- Frontend forgot-password route: HTTP 200.
- SMTP flags in the live backend container:
  - `MAIL_ENABLED`: present and `true`.
  - `EMAIL_NOTIFICATION_ENABLED`: present and `true`.
  - `MAIL_HOST`: present and matches `smtp.gmail.com`.
  - `MAIL_PORT`: present and matches `587`.
  - `MAIL_AUTH`: present and `true`.
  - `MAIL_STARTTLS`: present and `true`.
  - `MAIL_USERNAME`: present, length 21.
  - `MAIL_PASSWORD`: present, length 17, no spaces.
  - `MAIL_FROM`: present, length 21, equals `MAIL_USERNAME`.
  - `MAIL_FROM_NAME`: present, length 9.
  - `MAIL_PAYLOAD_ENCRYPTION_KEY`: **empty**, length 0.
  - Poll delay, retry count and retry delays: present.
  - The active TTL variable is `PASSWORD_RESET_OTP_TTL_MINUTES`; it is present.
    The legacy/requested name `PASSWORD_RESET_TOKEN_TTL_MINUTES` is not used by
    the application.
- Compose correctly maps the mail variables into the backend; this is not a
  Compose propagation defect.

### Frontend request and backend response

- Frontend base URL: `http://localhost:8080/api/v1` by default.
- Frontend service path: `POST /auth/forgot-password/request`, producing the
  full endpoint `POST /api/v1/auth/forgot-password/request`.
- JSON contract: `{ "email": "<normalized email>" }`.
- Headers: `Content-Type: application/json` and generated `X-Request-ID`.
- Real-system request timestamp: `2026-08-05T20:08:39+07:00`.
- Request ID: `forgot-e2e-1785935319`.
- Test account: `v***@gmail.com` (masked).
- Response: HTTP 200 with the generic anti-enumeration message:
  `Nếu email hợp lệ và tồn tại trong hệ thống, mã xác nhận sẽ được gửi.`
- The frontend advances to OTP entry only after a successful API response,
  supports changing email and resend countdown, keeps OTP/session out of URL
  and browser storage, and now explicitly suggests checking Spam and Promotions.

### User lookup and normalization

- `USER_FOUND=true`.
- `USER_ACTIVE=true`.
- Role: `CUSTOMER`; this was not the primary admin account.
- A local password hash is present.
- Persisted email is already lowercase/trimmed.
- Backend trims and lowercases input and uses a case-insensitive locked lookup.
- The public response remains identical for existing and missing accounts.

### OTP record

- `OTP_RECORD_CREATED=true`.
- Diagnostic OTP row ID: 14; user ID: 141.
- Initially created as `PENDING` in the same transaction as the queue record.
- Final `OTP_STATUS=FAILED` after permanent SMTP authentication failure.
- `attempt_count=0`; `verified_at`, `used_at` and `locked_at` remain unset.
- Neither the OTP nor its hash was printed or copied into this report.

### Email queue and worker

- Actual table: `email_notifications`.
- `QUEUE_RECORD_CREATED=true`.
- Diagnostic queue row ID: 33; code `EML-9188FB6BA8A64C62`.
- Template/reference: `PASSWORD_RESET` / `PASSWORD_RESET_OTP` / OTP row 14.
- The worker claimed it approximately six seconds after the API request.
- Final queue status: `FAILED`; attempts: 1 of 4; `sent_at` unset;
  `next_attempt_at` unset; `last_error_code=SMTP_AUTH_FAILED`.
- Authentication failure is intentionally non-retryable, so it was not left in
  `PENDING`/`RETRY` and did not loop indefinitely.
- Scheduling is enabled in the production profile. ShedLock uses Redis, not a
  MySQL `shedlock` table. The observed worker attempt proves the scheduler,
  Redis lock provider, eligible-status query and transaction boundaries ran.
- Worker logs contain queue code/template/reference and safe error code only;
  they do not contain recipient, OTP, message body or credentials.

### Encryption

- Payload protection is AES-GCM with a random 12-byte IV; the configured secret
  is SHA-256-derived into an AES key.
- Newly added startup validation requires a dedicated, non-empty secret of at
  least 32 characters whenever email is enabled. JWT fallback was removed.
- Tests prove encrypt/decrypt success and safe failure with a changed key.
- Old rows must not be bulk-deleted or repeatedly retried after key rotation.
  Validation must use a newly queued notification created with the new key.

### SMTP/Gmail result

- DNS resolution from the backend container: PASS.
- TCP connection from the backend container to `smtp.gmail.com:587`: PASS.
- STARTTLS negotiation: PASS.
- Gmail advertised SMTP AUTH: PASS.
- Authentication: **FAIL**, Gmail response
  `535 5.7.8 Username and Password not accepted`.
- `SMTP accepted=false`; no provider message ID was created.
- This is not a connection timeout, refusal, TLS/PKIX failure, sender rejection,
  recipient rejection or Gmail mailbox-delivery classification issue.

## Code and documentation changes

- `backend/src/main/java/com/smartpark/config/SmtpMailConfigurationValidator.java`
  - Fail fast for Gmail passwords that are not exactly 16 non-whitespace
    characters.
- `backend/src/main/java/com/smartpark/domain/notification/email/EmailSensitiveDataCipher.java`
  - Remove JWT-secret fallback and require a dedicated explicit encryption key.
- `backend/src/main/java/com/smartpark/domain/notification/email/EmailNotificationWorker.java`
  - Add safe `errorCode` observability without sensitive content.
- `backend/src/test/java/com/smartpark/config/SmtpMailConfigurationValidatorTest.java`
- `backend/src/test/java/com/smartpark/domain/notification/email/EmailComposerTest.java`
- `backend/src/test/java/com/smartpark/domain/notification/email/EmailNotificationWorkerTest.java`
- `frontend/src/pages/auth/ForgotPasswordOtpPage.tsx`
- `frontend/src/test/authPasswordReset.test.tsx`
- `frontend/src/test/authServicePasswordResetContract.test.ts`
- `.env.example` — placeholders only.
- `ENV_REQUIRED_CHANGES.md` — operator instructions without secret values.
- This report.

The worktree contained many pre-existing modified/untracked files before this
diagnosis. No unrelated changes were restored, cleaned or overwritten.

## Tests and build

- Targeted backend password-reset/email tests: PASS.
- `cd backend && ./mvnw test`: PASS — 195 tests, 0 failures/errors.
- `cd frontend && npm test -- --run`: PASS — 10 files, 34 tests.
- `cd frontend && npm run typecheck`: PASS.
- `cd frontend && npm run build`: PASS; existing non-blocking large-chunk warning.
- `docker compose build backend frontend`: PASS.
- `docker compose config --quiet`: PASS.

The new images were built but the backend/frontend containers were deliberately
not force-recreated. The hardened backend is expected to fail fast with the
currently invalid 17-character Gmail credential and empty encryption key.
Recreating before the operator secret update would intentionally take the
currently healthy service offline.

## Real inbox and password-reset E2E result

- Real inbox result: **NOT DELIVERED**; Gmail rejected authentication before
  accepting the message.
- OTP verification: NOT RUN (no delivered OTP).
- New password set: NOT RUN.
- Login with new password: NOT RUN.
- Old password rejected: NOT RUN.
- OTP reuse rejected: NOT RUN.
- Reset-session reuse rejected: NOT RUN.
- Password-changed notification delivered: NOT RUN.

Therefore the completion marker `COMPLETED_REAL_EMAIL_OTP_E2E` is not valid.

## `.env` integrity

- Checksum before:
  `57db7da457ed997bb999e105fcf057a662ccd0471f2d0aab704facbf36df1dab`
- Checksum after:
  `57db7da457ed997bb999e105fcf057a662ccd0471f2d0aab704facbf36df1dab`
- Result: identical. `.env` was not printed, edited, staged, renamed, restored or
  regenerated. It was already shown as modified in the pre-existing worktree.

## Remaining blocker and exact operator action

Follow `ENV_REQUIRED_CHANGES.md` to rotate the rejected Gmail App Password and
set a dedicated mail payload encryption key. Then recreate **only** the backend,
confirm health, request a fresh OTP, and complete inbox → verify → reset → new
login → old-password rejection → one-time-use checks → password-changed email.
Until that evidence exists, the status remains `BLOCKED_OPERATOR_SECRET_UPDATE`.
