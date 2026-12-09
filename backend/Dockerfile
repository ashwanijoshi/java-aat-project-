# Stage 1: Build Java Application using Maven
FROM maven:3.9.15-eclipse-temurin-25-alpine AS builder
WORKDIR /app

# Cache dependencies
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Build application
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Minimal Production Runtime
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

# Create unprivileged user for security
RUN addgroup -S fintrack && adduser -S fintrack -G fintrack
USER fintrack

COPY --from=builder /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
