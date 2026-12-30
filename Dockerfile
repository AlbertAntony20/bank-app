# ── Stage 1: build ──
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src

# Cache dependencies first
COPY pom.xml .
RUN mvn -q dependency:go-offline -B

# Build fat jar (skip tests — CI runs them separately)
COPY src/ src/
RUN mvn -q clean package -Dmaven.test.skip=true

# ── Stage 2: runtime ──
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Non-root user for security
RUN addgroup -S app && adduser -S app -G app
USER app

COPY --from=build /src/target/bank-app-*.jar app.jar

EXPOSE 8080

# Production profile by default; override with SPRING_PROFILES_ACTIVE
ENV SPRING_PROFILES_ACTIVE=prod
ENV JAVA_OPTS="-Xms256m -Xmx512m"

ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar /app/app.jar"]
