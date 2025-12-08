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
# RUN apt-get update && \
#     apt-get install -y maven && \
#     mvn -B clean package -DskipTests

RUN mvn -B clean package -DskipTests

# ======================================================
# Stage 2 — Runtime stage
# ======================================================
FROM eclipse-temurin:17-jdk-jammy
WORKDIR /app
VOLUME /tmp

COPY --from=build /app/target/*.jar app.jar

EXPOSE 9011
ENTRYPOINT ["java", "-jar", "/app/app.jar"]








# # ======================================================
# # Stage 1 — Build stage
# # ======================================================
# FROM eclipse-temurin:17-jdk AS build
# WORKDIR /app

# # Install Maven only once
# RUN apt-get update && apt-get install -y maven

# # Copy only pom.xml first to leverage Docker cache
# COPY pom.xml .
# COPY .mvn .mvn
# COPY mvnw mvnw

# # Pre-download dependencies (cached unless pom.xml changes)
# RUN ./mvnw dependency:go-offline

# # Copy full project
# COPY src src

# # Build app
# RUN ./mvnw -B clean package -DskipTests

# # ======================================================
# # Stage 2 — Runtime stage
# # ======================================================
# FROM eclipse-temurin:17-jdk-jammy
# WORKDIR /app
# VOLUME /tmp

# COPY --from=build /app/target/*.jar app.jar

# EXPOSE 9011
# ENTRYPOINT ["java", "-jar", "/app/app.jar"]
