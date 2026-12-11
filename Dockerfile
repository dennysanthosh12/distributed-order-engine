# Stage 1: Build the multi-module Maven project
FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /build

# Copy POMs first to cache Maven dependencies across builds
COPY pom.xml .
COPY common-contracts/pom.xml common-contracts/
COPY api-gateway/pom.xml api-gateway/
COPY order-service/pom.xml order-service/
COPY inventory-service/pom.xml inventory-service/
COPY payment-service/pom.xml payment-service/
COPY outbox-relay/pom.xml outbox-relay/

RUN mvn dependency:go-offline -B

# Copy source code and package the target service module
ARG SERVICE_NAME
COPY common-contracts/src common-contracts/src
COPY ${SERVICE_NAME}/src ${SERVICE_NAME}/src

RUN mvn package -pl ${SERVICE_NAME} -am -DskipTests -B

# Stage 2: Minimal Java 21 JRE Runtime
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

# Run as non-root user for security
RUN groupadd -r spring && useradd -r -g spring spring
USER spring:spring

ARG SERVICE_NAME
COPY --from=builder /build/${SERVICE_NAME}/target/*.jar app.jar

ENTRYPOINT ["java", "-jar", "/app/app.jar"]