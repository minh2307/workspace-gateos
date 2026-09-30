#!/bin/sh
set -eu

: "${ANALYTICS_DB_NAME:?ANALYTICS_DB_NAME is required}"
: "${ANALYTICS_DB_OWNER:?ANALYTICS_DB_OWNER is required}"
: "${ANALYTICS_DB_READER_USER:?ANALYTICS_DB_READER_USER is required}"
: "${ANALYTICS_DB_READER_PASSWORD:?ANALYTICS_DB_READER_PASSWORD is required}"
: "${ANALYTICS_FORECAST_READER_USER:?ANALYTICS_FORECAST_READER_USER is required}"
: "${ANALYTICS_FORECAST_READER_PASSWORD:?ANALYTICS_FORECAST_READER_PASSWORD is required}"

attempt=0
until [ "$(psql -Atqc "SELECT (to_regclass('analytics.daily_revenue') IS NOT NULL)::int" 2>/dev/null || true)" = "1" ]; do
  attempt=$((attempt + 1))
  if [ "$attempt" -ge 90 ]; then
    echo "Timed out waiting for the analytics Flyway schema." >&2
    exit 1
  fi
  sleep 2
done

psql -v ON_ERROR_STOP=1 \
  --set=analytics_db="$ANALYTICS_DB_NAME" \
  --set=owner_user="$ANALYTICS_DB_OWNER" \
  --set=reader_user="$ANALYTICS_DB_READER_USER" \
  --set=reader_password="$ANALYTICS_DB_READER_PASSWORD" <<'SQL'
SELECT format('CREATE ROLE %I LOGIN PASSWORD %L', :'reader_user', :'reader_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'reader_user')
\gexec

SELECT format(
    'ALTER ROLE %I WITH LOGIN PASSWORD %L NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION',
    :'reader_user', :'reader_password')
\gexec

SELECT format('ALTER ROLE %I SET default_transaction_read_only = on', :'reader_user')
\gexec
SELECT format('ALTER ROLE %I SET timezone = %L', :'reader_user', 'Asia/Ho_Chi_Minh')
\gexec

GRANT CONNECT ON DATABASE :"analytics_db" TO :"reader_user";
GRANT USAGE ON SCHEMA analytics TO :"reader_user";
REVOKE CREATE ON SCHEMA analytics FROM :"reader_user";
GRANT SELECT ON ALL TABLES IN SCHEMA analytics TO :"reader_user";
GRANT SELECT ON ALL SEQUENCES IN SCHEMA analytics TO :"reader_user";
REVOKE INSERT, UPDATE, DELETE, TRUNCATE, REFERENCES, TRIGGER
    ON ALL TABLES IN SCHEMA analytics FROM :"reader_user";

ALTER DEFAULT PRIVILEGES FOR ROLE :"owner_user" IN SCHEMA analytics
    GRANT SELECT ON TABLES TO :"reader_user";
ALTER DEFAULT PRIVILEGES FOR ROLE :"owner_user" IN SCHEMA analytics
    GRANT SELECT ON SEQUENCES TO :"reader_user";
SQL

psql -v ON_ERROR_STOP=1 \
  --set=analytics_db="$ANALYTICS_DB_NAME" \
  --set=owner_user="$ANALYTICS_DB_OWNER" \
  --set=reader_user="$ANALYTICS_FORECAST_READER_USER" \
  --set=reader_password="$ANALYTICS_FORECAST_READER_PASSWORD" <<'SQL'
SELECT format('CREATE ROLE %I LOGIN PASSWORD %L', :'reader_user', :'reader_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'reader_user')
\gexec
SELECT format(
    'ALTER ROLE %I WITH LOGIN PASSWORD %L NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION',
    :'reader_user', :'reader_password')
\gexec
SELECT format('ALTER ROLE %I SET default_transaction_read_only = on', :'reader_user')
\gexec
SELECT format('ALTER ROLE %I SET timezone = %L', :'reader_user', 'Asia/Ho_Chi_Minh')
\gexec
GRANT CONNECT ON DATABASE :"analytics_db" TO :"reader_user";
GRANT USAGE ON SCHEMA analytics TO :"reader_user";
REVOKE CREATE ON SCHEMA analytics FROM :"reader_user";
GRANT SELECT ON ALL TABLES IN SCHEMA analytics TO :"reader_user";
GRANT SELECT ON ALL SEQUENCES IN SCHEMA analytics TO :"reader_user";
REVOKE INSERT, UPDATE, DELETE, TRUNCATE, REFERENCES, TRIGGER
    ON ALL TABLES IN SCHEMA analytics FROM :"reader_user";
ALTER DEFAULT PRIVILEGES FOR ROLE :"owner_user" IN SCHEMA analytics
    GRANT SELECT ON TABLES TO :"reader_user";
ALTER DEFAULT PRIVILEGES FOR ROLE :"owner_user" IN SCHEMA analytics
    GRANT SELECT ON SEQUENCES TO :"reader_user";
SQL

echo "Analytics Metabase and Forecast read-only roles are ready."
