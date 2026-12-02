# JobForMe backend (Spring Boot 4, Java 21) for a Render Docker Web Service.
# Build:  docker build -t jobforme-backend .
# Run:    docker run -p 8080:8080 --env-file <your env file, never committed> jobforme-backend
# Configuration comes only from environment variables (see db/manual/RENDER_DEPLOYMENT.md).

# ---------- Build stage ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Dependencies first, so they are cached between builds.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
# Tests run before deployment on a developer machine / CI (they need no database: H2 in memory).
RUN ./mvnw -B -q -DskipTests package \
    && cp target/JobForMe-*.jar /workspace/app.jar

# ---------- Runtime stage ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Run as an unprivileged user.
RUN groupadd --system jobforme && useradd --system --gid jobforme --no-create-home jobforme
COPY --from=build /workspace/app.jar /app/app.jar
USER jobforme

# Render sets PORT; Spring Boot reads it through server.port=${PORT:8080}.
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
