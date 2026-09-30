# syntax=docker/dockerfile:1.7
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN --mount=type=cache,target=/root/.m2 \
    chmod +x mvnw && \
    for attempt in 1 2 3; do \
      ./mvnw -DskipTests dependency:go-offline && exit 0; \
      if [ "$attempt" -eq 3 ]; then exit 1; fi; \
      sleep 3; \
    done
COPY src src
RUN --mount=type=cache,target=/root/.m2 \
    for attempt in 1 2 3; do \
      ./mvnw -DskipTests package && exit 0; \
      if [ "$attempt" -eq 3 ]; then exit 1; fi; \
      sleep 3; \
    done

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring && mkdir -p /app/uploads && chown -R spring:spring /app/uploads
COPY --from=build /workspace/target/gateos-backend-1.0.0-SNAPSHOT.jar app.jar
USER spring:spring

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
