# Multi-stage Dockerfile for Spring Boot Multi-Module goticket application
FROM gradle:8.14-jdk21-alpine AS builder
WORKDIR /app

# Copy project files
COPY . .

# Build executable JAR excluding tests
RUN gradle :goticket-start:bootJar --no-daemon -x test

# Runtime stage
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Create non-root user
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

# Copy built jar from builder stage
COPY --from=builder /app/goticket-start/build/libs/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
