# ==============================================================================
# HirrApp Microservice Template Dockerfile (Java 21 LTS)
# ==============================================================================

FROM eclipse-temurin:21-jre-alpine AS runtime

LABEL maintainer="HirrApp Platform Engineering <platform@hyrrapp.internal>" \
      service="hyrrapp-template-service" \
      runtime="openjdk-21"

WORKDIR /app

RUN addgroup -g 10001 -S hyrrapp && \
    adduser -u 10001 -S hyrrapp -G hyrrapp && \
    mkdir -p /app/logs && \
    chown -R hyrrapp:hyrrapp /app

ARG JAR_FILE=target/hyrrapp-template-service-0.0.1-SNAPSHOT.jar
COPY --chown=hyrrapp:hyrrapp ${JAR_FILE} /app/app.jar

USER 10001:10001

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=3 \
  CMD wget --quiet --tries=1 --spider http://localhost:8080/actuator/health/liveness || exit 1

ENTRYPOINT ["java", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=75.0", \
  "-XX:+ExitOnOutOfMemoryError", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "/app/app.jar"]

