# Docker Guide

## Stack

The root `docker-compose.yml` is the only supported Compose definition. It runs frontend, backend, MySQL, Redis, Kafka KRaft, Kafka UI, MailHog, the dedicated analytics consumer and PostgreSQL analytics warehouse. Persistent analytics data and database backups use separate named volumes; no cloud analytics service is required.

All configurable values originate from root `.env`. Compose uses explicit variable mappings so credentials are only passed to services that need them.

## First start

```bash
cp .env.example .env
# Fill required database, Redis, JWT and PayOS values.
cd backend && ./mvnw clean verify && cd ..
docker compose down -v
docker compose up -d --build
docker compose ps
```

`down -v` destroys local databases and broker data. Do not use it against an environment whose volumes must be retained.

## Health verification

```bash
curl -fsS http://localhost:8080/actuator/health
curl -fsS http://localhost:3000/
curl -fsS http://localhost:8025/
curl -fsS http://localhost:8081/api/clusters
docker compose exec -T redis redis-cli -a "$SPRING_REDIS_PASSWORD" ping
docker compose exec -T kafka kafka-metadata-quorum --bootstrap-server kafka:29092 describe --status
docker compose exec -T kafka kafka-topics --bootstrap-server kafka:29092 --list
```

Compose health checks cover frontend, backend, MySQL, Redis, Kafka and MailHog. Kafka uses controller/broker roles in one local node and persists metadata under `kafka_data`.

## Logs and shutdown

```bash
docker compose logs -f backend kafka
docker compose stop
docker compose down
```

Kafka UI is exposed at `localhost:8081`; MailHog is exposed at `localhost:8025`. Neither service should be exposed publicly without authentication and network controls.
