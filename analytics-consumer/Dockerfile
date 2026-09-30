FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S smartpark && adduser -S smartpark -G smartpark
COPY target/analytics-consumer-*.jar app.jar
USER smartpark
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
