# SmartPark Backend Deployment Guide

This document outlines how to configure, deploy, and manage the SmartPark backend in both local and production environments. The infrastructure utilizes Docker Compose for orchestration, Spring Boot for the application logic, and GitHub Actions for continuous integration.

## 1. Environment Variables Configuration

The SmartPark backend no longer contains hardcoded credentials. It relies entirely on environment variables.

### Production Variables

| Variable | Description | Example |
| :--- | :--- | :--- |
| `SPRING_DATASOURCE_URL` | MySQL JDBC Connection String | `jdbc:mysql://mysql:3306/smartpark_db` |
| `SPRING_DATASOURCE_USERNAME` | Database User | `root` |
| `SPRING_DATASOURCE_PASSWORD` | Database Password | `your-secure-password` |
| `SPRING_REDIS_HOST` | Redis Server Host | `redis` |
| `SPRING_REDIS_PORT` | Redis Server Port | `6379` |
| `SPRING_REDIS_PASSWORD` | Redis Password | `redis-secure-password` |
| `JWT_SECRET` | Secret key for JWT signing (Minimum 64 characters) | `SmartPark-Super-Secret-Key...` |
| `FRONTEND_URL` | The permitted CORS origin | `https://smartpark.com` |
| `VNPAY_TMN_CODE` | VNPay Merchant Code | `DEMO1234` |
| `VNPAY_HASH_SECRET` | VNPay Secret Hash | `DEMO_SECRET_KEY` |
| `VNPAY_RETURN_URL` | User redirection URL after payment | `https://api.domain.com/.../return` |
| `VNPAY_IPN_URL` | Server-to-server webhook URL | `https://api.domain.com/.../ipn` |
| `AI_SERVICE_URL` | Internal FastAPI service for GenAI | `http://ai-service:8000` |
| `BIGQUERY_ENABLED` | Flag to enable/disable GCP BigQuery | `true` |
| `GCP_PROJECT_ID` | GCP Project ID for BigQuery | `smartpark-prod` |
| `BIGQUERY_DATASET` | Target dataset for analytical events | `smartpark_dw` |

> [!WARNING]
> Never commit actual values for these variables to version control. They should be injected via your CI/CD runner secrets or defined securely on your host machine.

---

## 2. Local Setup (Development)

To run the application locally without Docker for active development:

1. Copy the `.env` template to a `.env.local` file (or just rely on your IDE's environment variable injector).
2. Start local instances of MySQL 8.0 and Redis.
3. Configure your IDE to run `SmartParkApplication` with the active profile set to `dev` (if applicable) or use the default.
4. Set the environment variables locally.
5. Run the application:
```bash
cd backend
./mvnw spring-boot:run
```

---

## 3. Docker Setup (Production / Staging)

The project includes a multi-stage `Dockerfile` and a `docker-compose.yml` that provisions the backend, MySQL, Redis, and a BigQuery Emulator.

### Deployment Steps:

1. **Clone the repository** on your host server.
2. **Create the environment file**:
   ```bash
   cp .env.example .env
   # Edit .env with your production credentials using nano/vim
   nano .env
   ```
3. **Build and start the containers**:
   ```bash
   docker-compose up -d --build
   ```
4. **Verify Health**:
   Wait a few seconds for the application to start, then verify using the Spring Actuator endpoint:
   ```bash
   curl -i http://localhost:8080/actuator/health
   ```
   You should receive a `{"status":"UP"}` response.

---

## 4. Continuous Integration (CI/CD)

The repository includes a GitHub Actions workflow `.github/workflows/backend.yml`. 
- Triggers on `push` or `pull_request` to the `main` branch.
- **Steps:**
  - Checks out the code.
  - Sets up JDK 17 (Eclipse Temurin).
  - Runs all unit and integration tests using Maven (`./mvnw clean verify`).
  - Upon successful tests, builds the Docker image.

> [!TIP]
> If you wish to automatically deploy to a remote server, extend the `backend.yml` file to include a Docker push command targeting your Container Registry (e.g., GHCR or Docker Hub) and a remote SSH trigger to pull and restart the updated containers.

---

## 5. Rollback Process

In the event of a critical failure following a deployment, execute the following rollback steps:

1. **Identify the previous stable image tag:**
   Look at your container registry or local docker history to identify the last known working image tag (e.g., `smartpark-backend:v1.0.2`).
2. **Update the orchestration manifest:**
   Modify `docker-compose.yml` (or your overriding environment variables) to point to the stable tag instead of `latest`.
3. **Redeploy the stable tag:**
   ```bash
   docker-compose down
   docker-compose up -d
   ```
4. **Database Rollback (If applicable):**
   If the faulty deployment included breaking database migrations (e.g., dropped columns), you must restore the database from your automated backups.
   ```bash
   docker exec -i smartpark-mysql mysql -u root -p"password" smartpark_db < /path/to/backup.sql
   ```
5. **Verify health:**
   Confirm the application has stabilized via `/actuator/health`.
