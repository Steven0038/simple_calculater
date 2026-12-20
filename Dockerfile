# syntax=docker/dockerfile:1

FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine AS runtime-base
WORKDIR /app
RUN addgroup -S -g 1001 appgroup && adduser -S -u 1001 -G appgroup appuser
EXPOSE 8081
HEALTHCHECK --interval=15s --timeout=3s --start-period=5s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8081/calculator/health | grep -q '"UP"' || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]

FROM runtime-base AS runtime-prebuilt
COPY --chown=1001:1001 target/simple-calculator-*.jar /app/app.jar
USER 1001:1001

FROM runtime-base AS runtime
COPY --from=builder --chown=1001:1001 /workspace/target/simple-calculator-*.jar /app/app.jar
USER 1001:1001
