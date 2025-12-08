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


# # ======================================================
# # Stage 1 — Dependency caching (this layer almost never rebuilds
# # ======================================================
# FROM eclipse-temurin:17-jdk-jammy AS deps

# WORKDIR /app

# # Install Maven once (cached)
# RUN apt-get update && \
#     apt-get install -y maven && \
#     rm -rf /var/lib/apt/lists/*

# # Copy only dependency-related files first
# COPY pom.xml .
# COPY .mvn .mvn
# COPY mvnw .
# COPY mvnw.cmd .

# # Download dependencies (this layer is cached unless pom.xml or .mvn/ changes)
# RUN ./mvnw -B dependency:go-offline -DskipTests

# # ======================================================
# # Stage 2 — Build stage (only runs when source or pom changes)
# # ======================================================
# FROM deps AS build

# # Now copy source code
# COPY src ./src

# # Build the JAR (skip tests for faster CI/CD)
# RUN ./mvnw -B clean package -DskipTests

# # ======================================================
# # Stage 3 — Final runtime image (super small & fast)
# # ======================================================
# FROM eclipse-temurin:17-jdk-jammy

# WORKDIR /app
# VOLUME /tmp

# # Copy only the built JAR from the previous stage
# COPY --from=build /app/target/*.jar app.jar

# EXPOSE 9011

# # Optional: smaller memory footprint
# ENV JAVA_OPTS="-Xmx512m -Xms256m"

# ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]