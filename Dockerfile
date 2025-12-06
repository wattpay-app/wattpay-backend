# # Use official OpenJDK image
# FROM eclipse-temurin:17-jdk AS build
# WORKDIR /app

# # Copy Maven wrapper and pom.xml first for dependency caching
# COPY mvnw .
# COPY .mvn .mvn
# COPY pom.xml .

# RUN ./mvnw dependency:go-offline -B

# # Copy source code and build
# COPY src src
# RUN ./mvnw clean package -DskipTests

# # Stage 2: Run the app
# FROM eclipse-temurin:17-jdk
# VOLUME /tmp
# WORKDIR /app

# # Copy the JAR from the build stage
# COPY --from=build /app/target/*.jar app.jar

# # Expose backend port
# EXPOSE 9011

# # Run Spring Boot
# ENTRYPOINT ["java","-jar","/app/app.jar"]


# ======================================================
# Stage 1 — Build stage (faster incremental builds)
# ======================================================
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app

# Copy Maven wrapper and configuration first (for dependency caching)
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .

# Give execute permission to mvnw (needed on Linux containers)
RUN chmod +x mvnw

# Pre-download dependencies (cached unless pom.xml changes)
#RUN ./mvnw dependency:go-offline -B

# Copy source last to avoid invalidating dependency cache
COPY src src

# Build the app (skip tests for faster builds)
RUN ./mvnw clean package -DskipTests

# ======================================================
# Stage 2 — Runtime stage (lightweight image)
# ======================================================
FROM eclipse-temurin:17-jdk-jammy

WORKDIR /app
VOLUME /tmp

# Copy built JAR from build stage
COPY --from=build /app/target/*.jar app.jar

# Expose backend port
EXPOSE 9011

# Start Spring Boot app
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
