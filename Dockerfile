# =========================================================
# Stage 1: Build executable Spring Boot JAR with Maven + JDK 21
# =========================================================
FROM maven:3.9.9-eclipse-temurin-21 AS builder
WORKDIR /build

# Use Google's Maven Central mirror to avoid Render's shared-IP 429 rate limits
RUN mkdir -p /root/.m2 && printf '<settings>\n\
  <mirrors>\n\
    <mirror>\n\
      <id>google-maven-central</id>\n\
      <name>Google Maven Central</name>\n\
      <url>https://maven-central.storage-download.googleapis.com/maven2/</url>\n\
      <mirrorOf>central</mirrorOf>\n\
    </mirror>\n\
  </mirrors>\n\
</settings>\n' > /root/.m2/settings.xml

# Copy pom.xml first to leverage Docker layer caching for dependencies
COPY pom.xml .
RUN mvn -B -DskipTests dependency:go-offline || true

# Copy backend source and resources (including finance-guidelines.md & Flyway migrations)
COPY src ./src
RUN mvn -B -DskipTests package

# =========================================================
# Stage 2: Lightweight JRE 21 Runtime tuned for Render Free (512 MB RAM, 0.1 CPU)
# =========================================================
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

# Create a non-root user to run the application securely
RUN addgroup -S spring && adduser -S spring -G spring

# Copy only the repackaged Spring Boot fat JAR from the builder stage
COPY --from=builder --chown=spring:spring /build/target/financewise-backend-1.0.0.jar /app/app.jar

USER spring:spring

# Render injects PORT dynamically (defaulting to 8080 locally)
EXPOSE 8080

# JVM tuning for 512 MB RAM / 0.1 CPU free-tier containers:
# -Xmx384m leaves headroom for metaspace, threads, and OS memory
# -XX:+UseSerialGC reduces native GC memory overhead on a single throttled vCPU
ENV JAVA_OPTS="-Xmx384m -Xss512k -XX:+UseSerialGC -Djava.security.egd=file:/dev/./urandom"
ENV SPRING_PROFILES_ACTIVE="prod"

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- "http://127.0.0.1:${PORT:-8080}/actuator/health" | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -Dserver.port=${PORT:-8080} -jar /app/app.jar"]
