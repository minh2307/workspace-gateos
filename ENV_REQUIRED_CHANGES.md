# Required operator secret changes — password reset OTP

The live Gmail SMTP authentication test on 2026-08-05 reached
`smtp.gmail.com:587` over STARTTLS, but Gmail rejected authentication with
`535 5.7.8 Username and Password not accepted`. The backend container also has
an empty `MAIL_PAYLOAD_ENCRYPTION_KEY`. These are operator-owned secret changes;
Codex did not modify `.env`.

Before recreating the backend, the operator must update the existing local
`.env` or the deployment secret store without printing or committing values:

```env
MAIL_ENABLED=true
MAIL_USERNAME=<gmail-sender-address>
MAIL_PASSWORD=<new-16-character-gmail-app-password-without-spaces>
MAIL_FROM=<same-sender-address-unless-an-approved-alias-is-configured>
MAIL_PAYLOAD_ENCRYPTION_KEY=<new-random-secret-at-least-32-characters>
```

For Gmail, enable 2-Step Verification, revoke the rejected App Password, create
a new SmartPark-only App Password, and store its 16 characters without display
spaces. Do not use the normal Google account password.

Changing `MAIL_PAYLOAD_ENCRYPTION_KEY` makes payloads encrypted with a previous
key unreadable. Do not bulk-delete or repeatedly retry old failed rows; validate
with a newly queued notification created after the backend starts with the new
key.

Do not copy this file over `.env`, and do not commit secrets. The application has safe defaults, but the operator may add these non-secret settings to the existing local `.env` when a policy override is required:

```env
PASSWORD_RESET_OTP_TTL_MINUTES=10
PASSWORD_RESET_SESSION_TTL_MINUTES=10
PASSWORD_RESET_RESEND_COOLDOWN_SECONDS=60
PASSWORD_RESET_MAX_RESENDS_PER_EMAIL_HOUR=5
PASSWORD_RESET_MAX_RESENDS_PER_IP_HOUR=10
PASSWORD_RESET_MAX_OTP_ATTEMPTS=5
```

After the secret update, recreate only the backend with
`docker compose up -d --build --force-recreate backend`, verify health, then run
the real inbox/password-reset procedure documented in the diagnostic report.
