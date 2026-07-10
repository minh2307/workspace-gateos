# SmartPark Backend CI/CD Pipeline Report

## Overview
The SmartPark Backend CI/CD pipeline has been upgraded to a fully automated production-ready workflow using **GitHub Actions**. It now supports automated testing, artifact uploading, and secure container publishing to Docker Hub.

## Workflow Structure
The pipeline is defined in `.github/workflows/backend.yml` and consists of two sequential jobs triggered on pushes and pull requests to the `main` branch.

### 1. `build-and-test` Job
- **Environment**: `ubuntu-latest`
- **JDK**: Eclipse Temurin 17
- **Process**:
  - Checks out the repository.
  - Compiles the source code and runs unit/integration tests using Maven (`./mvnw clean verify`).
  - Upon success, the compiled Spring Boot `.jar` file is packaged and **uploaded as a GitHub Artifact** (`smartpark-backend-jar`) with a 7-day retention period for debugging and historical tracing.

### 2. `docker-build` Job
- **Trigger Condition**: Only executes if the `build-and-test` job is successful AND the branch is `main`.
- **Environment**: `ubuntu-latest` with QEMU and Docker Buildx setup for multi-architecture support.
- **Process**:
  - Downloads the compiled `.jar` artifact from the previous stage.
  - Authenticates securely with Docker Hub using GitHub Secrets.
  - Builds the Docker container using the existing `Dockerfile`.
  - Pushes the image to Docker Hub tagged with both `latest` and the specific Git commit SHA (`${{ github.sha }}`) to enable rollbacks and exact version tracking.

## Environment Variables / Secrets
To ensure security, no hardcoded credentials exist in the source code. The repository administrator **MUST** configure the following secrets in the GitHub Repository Settings (`Settings -> Secrets and variables -> Actions`):

- `DOCKERHUB_USERNAME`: The username for your Docker Hub organization/account.
- `DOCKERHUB_TOKEN`: A Personal Access Token (PAT) generated in Docker Hub for secure automated login.

## Pipeline Diagram

```mermaid
graph TD
    A[Developer Push / PR to main] --> B(GitHub Actions Triggered)
    
    subgraph Job 1: Build & Test
        B --> C[Checkout Code]
        C --> D[Setup JDK 17]
        D --> E[Maven Clean Verify]
        E -->|Success| F[Upload JAR Artifact]
        E -->|Failure| Z[Abort Workflow]
    end
    
    subgraph Job 2: Docker Build & Push
        F --> G{Is branch main?}
        G -->|Yes| H[Download JAR Artifact]
        G -->|No| Y[Skip Docker Build]
        H --> I[Login to Docker Hub via Secrets]
        I --> J[Build Docker Image]
        J --> K[Push Image to Registry]
    end
    
    K --> L((Deploy Ready))
```
