# ======================================================
# Stage 1 — Build stage
# ======================================================
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app

# Copy Maven settings (mirror)
COPY .mvn/settings.xml /root/.m2/settings.xml

# Copy POM and project files
COPY pom.xml .
COPY src src

# Build using system Maven (NOT mvnw)
RUN apt-get update && \
    apt-get install -y maven && \
    mvn -B clean package -DskipTests

# ======================================================
# Stage 2 — Runtime stage
# ======================================================
FROM eclipse-temurin:17-jdk-jammy
WORKDIR /app
VOLUME /tmp

COPY --from=build /app/target/*.jar app.jar

EXPOSE 9011
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
