# AnvoraX backend — Spring Boot 3.5 / Java 21.
#
# Both stages use eclipse-temurin, which publishes linux/arm64 as well as amd64.
# That matters: the target is an Oracle Ampere A1 (aarch64) instance, and the
# Alpine variants of these tags are x86_64-only — picking one would build fine
# on a laptop and fail to start on the VM with "exec format error".

# ----------------------------------------------------------------- build stage
FROM eclipse-temurin:21-jdk AS build
WORKDIR /build

# The wrapper and pom come first, on their own layer. Dependency resolution is
# the slow part of this build (minutes), and it only needs to re-run when the
# pom changes — copying src/ first would invalidate it on every source edit.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src/ src/
# Tests are skipped here deliberately. This image is built on the deploy host,
# where a test run would need the Mongo and Postgres credentials that are only
# available at runtime; the test suite belongs in CI, against its own fixtures.
RUN ./mvnw -B -q clean package -DskipTests

# --------------------------------------------------------------- runtime stage
FROM eclipse-temurin:21-jre
WORKDIR /app

# curl is here for the healthcheck; a shell-less distroless base would be leaner
# but leaves no way for the container runtime to probe the app.
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/*

# Unprivileged. A media-upload endpoint that writes caller-supplied bytes to
# disk is exactly the thing you do not want running as uid 0.
RUN groupadd --system --gid 1001 anvorax \
 && useradd --system --uid 1001 --gid anvorax anvorax \
 && mkdir -p /var/lib/anvorax/storage \
 && chown -R anvorax:anvorax /var/lib/anvorax

COPY --from=build /build/target/anvorax-0.0.1-SNAPSHOT.jar app.jar
USER anvorax

EXPOSE 8080
VOLUME ["/var/lib/anvorax/storage"]

# MaxRAMPercentage, not -Xmx: the JVM then respects whatever the container is
# limited to, so the compose memory cap is the single place that number lives.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70"
ENV SPRING_PROFILES_ACTIVE=prod

# start-period is generous because a cold Spring Boot start on a shared-core ARM
# instance takes 40-60s; a shorter window would kill the container mid-boot and
# loop forever.
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=5 \
  CMD curl -fsS http://localhost:8080/actuator/health/liveness || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
