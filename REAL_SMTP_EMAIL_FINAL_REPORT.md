# SmartPark — Real SMTP Email Final Report

## Status

`BLOCKED_REAL_SMTP_VERIFICATION`

The application has been changed to use real SMTP only. A new Gmail App Password and operator-controlled real inbox verification are still required, so this report does not claim real-email completion.

## Changes completed

- Removed the MailHog service, ports, health dependency, and default host from `docker-compose.yml`.
- Docker and Spring Mail defaults now target `smtp.gmail.com:587` with authentication and required STARTTLS.
- Added fail-fast validation when email is enabled but SMTP host, username, App Password, or sender address is missing. Local SMTP hosts are rejected; there is no silent fallback.
- Kept the existing transactional email outbox/worker, idempotency keys, retry lifecycle, inline ticket QR generation, and admin diagnostics.
- Added `POST /api/v1/admin/mail/test`, guarded by `MAIL_TEST_ENABLED`, an exact recipient allowlist, ADMIN authorization, a one-minute rate limit, durable queueing, and audit logging.
- Reworked email E2E mailbox configuration to require an operator-provided real SMTP inbox API (`E2E_SMTP_INBOX_API_URL`). No local mailbox server is used.
- `.env.example` contains placeholders only. Local `.env` was pointed at `smtp.gmail.com:587`; existing credentials must be replaced with a newly generated App Password before any send test.

## SMTP configuration

Required local secret values (never commit or report them):

```env
MAIL_ENABLED=true
MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=<sender address>
MAIL_PASSWORD=<new Gmail App Password>
MAIL_FROM=<sender address>
MAIL_FROM_NAME=SmartPark
MAIL_REPLY_TO=<support address>
MAIL_AUTH=true
MAIL_STARTTLS=true
```

Timeouts are 5 seconds connection and 15 seconds read/write. The backend rejects missing values or local SMTP hosts at startup.

## Verification

- `docker compose config --quiet`: PASS.
- Backend compile and test-compile: PASS.
- Targeted notification/password-reset tests: PASS.
- Frontend `npm run typecheck`: PASS.
- Frontend `npm run build`: PASS (existing large-bundle warning only).
- Real SMTP authentication, test email, password-reset email, password-changed email, ticket email, QR scan, and duplicate-webhook inbox verification: **NOT RUN** pending new credentials and real inbox confirmation.

## Required operator steps

1. Revoke any previously exposed Gmail App Password, enable 2FA, and create a new SmartPark-only App Password.
2. Set the secret values in local `.env` or a secret store without displaying them in logs, Git, screenshots, or reports.
3. Recreate the backend without deleting volumes.
4. Verify a test message, password-reset flow, password-changed notice, and signed PayOS ticket email in a real inbox (including Spam).
5. Confirm the ticket QR decodes to the persisted ticket code and duplicate webhooks produce one email.

Until those steps are evidenced, the correct status remains `BLOCKED_REAL_SMTP_VERIFICATION`.
