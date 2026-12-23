# Stage 1: Build the Spring Boot executable JAR using the Maven Wrapper
FROM eclipse-temurin:21-jdk AS build

WORKDIR /app

COPY backend/mvnw ./
COPY backend/.mvn ./.mvn
COPY backend/pom.xml ./

# Ensure LF line endings and executable bit on mvnw (committed as 100644 on Windows)
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY backend/src ./src

RUN ./mvnw -B -DskipTests package && cp target/*.jar app.jar

# Stage 2: Lean Java 21 runtime image
FROM eclipse-temurin:21-jre

WORKDIR /app

RUN groupadd --system appgroup && useradd --system --gid appgroup appuser

COPY --from=build --chown=appuser:appgroup /app/app.jar /app/app.jar

USER appuser

ENV PORT=8080
EXPOSE 8080

ENTRYPOINT ["sh", "-c", "exec java ${JAVA_OPTS:--XX:MaxRAMPercentage=75.0} -Dserver.port=${PORT:-8080} -jar /app/app.jar"]
