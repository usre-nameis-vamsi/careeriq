# ==============================================================================
# CareerIQ — Backend Production Dockerfile for Render Web Service
# Multi-stage build: Java 21 LTS, Spring Boot 3.3.5, Non-root User, Render $PORT
# ==============================================================================

# ------------------------------------------------------------------------------
# Stage 1: Build application using the project Maven wrapper
# ------------------------------------------------------------------------------
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /build

# Copy Maven wrapper configuration and dependencies descriptor
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

# Grant executable permission and download project dependencies to cache layer
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

# Copy application source code
COPY src/ src/

# Build production executable JAR (tests verified separately in CI/pre-deployment)
RUN ./mvnw clean package -DskipTests -B

# ------------------------------------------------------------------------------
# Stage 2: Minimal, secure JRE 21 production runtime
# ------------------------------------------------------------------------------
FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

# Install curl for container health check probes
RUN apk --no-cache add curl tzdata

# Create dedicated unprivileged system user and group (UID/GID 10001)
RUN addgroup -g 10001 -S careeriq && \
    adduser -u 10001 -S careeriq -G careeriq

# Create uploads directory structure and assign non-root ownership
RUN mkdir -p /app/uploads/resumes && \
    chown -R careeriq:careeriq /app

# Copy built Spring Boot executable JAR from builder stage
COPY --from=builder --chown=careeriq:careeriq /build/target/careeriq-backend-*.jar /app/app.jar

# Switch to unprivileged container user
USER careeriq

# Render routes HTTP traffic dynamically; default local port is 8080
EXPOSE 8080

# Container health-check probe targeting CareerIQ unauthenticated health endpoint
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD curl -f http://localhost:${PORT:-8080}/api/health || exit 1

# Container-aware JVM memory tuning tailored for Render 512 MB memory constraint:
# -XX:+UseContainerSupport: Detects container cgroups memory limit
# -XX:MaxRAMPercentage=75.0: Allocates up to ~384 MB heap within 512 MB container, leaving 128 MB for Metaspace/OS
# -XX:+UseSerialGC: Minimizes GC thread and native memory overhead on small heaps (< 512MB)
# -XX:+ExitOnOutOfMemoryError: Ensures fast failure and container restart upon memory exhaustion
# -Djava.security.egd=file:/dev/./urandom: Fast startup entropy generation
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom"

# Listen on Render-assigned $PORT, binding to all container interfaces (0.0.0.0)
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dserver.port=${PORT:-8080} -Dserver.address=0.0.0.0 -jar /app/app.jar"]
