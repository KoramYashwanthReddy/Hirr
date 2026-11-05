# Hirr Unified Search Platform (HUSP) — Module 50: Deployment Runbook

## 1. Overview
This runbook provides the step-by-step operational procedure for deploying and updating `hyrrapp-search-service` in staging and production environments using Docker Compose and container images.

---

## 2. Pre-Deployment Checklist

Before initiating deployment:
1. Verify CI build passed on `main`: `git rev-parse HEAD`.
2. Confirm CycloneDX SBOM generated and verified: `target/bom.json`.
3. Verify release gate reports `readyForRelease: true`: `evaluateGate()`.
4. Ensure target PostgreSQL database is healthy and has executed any backward-compatible schema scripts (`schema.sql`).
5. Ensure Kafka cluster and OpenSearch 2.x cluster are reachable.

---

## 3. Step-by-Step Deployment Procedure

### Step 1: Package Artifact and Build Container Image
```bash
# 1. Compile, run tests, and package service jar
./mvnw -f services/pom.xml -pl hyrrapp-search-service -am clean package -DskipTests

# 2. Build local container image with commit SHA tag
COMMIT_SHA=$(git rev-parse --short HEAD)
docker build -t hyrrapp-search-service:${COMMIT_SHA} -t hyrrapp-search-service:latest \
  -f services/hyrrapp-search-service/Dockerfile services/hyrrapp-search-service
```

### Step 2: Deploy Container via Docker Compose
In environments utilizing `docker-compose.microservices.yml`:
```bash
# Deploy search service container with rolling recreate
docker-compose -f docker-compose.microservices.yml up -d --no-deps --build hyrrapp-search-service
```

### Step 3: Monitor Container Startup and Probes
```bash
# Inspect container startup logs
docker-compose -f docker-compose.microservices.yml logs -f --tail=100 hyrrapp-search-service

# Wait for healthy container state
until [ "$(docker inspect -f '{{.State.Health.Status}}' hyrrapp-search-service)" = "healthy" ]; do
    echo "Waiting for hyrrapp-search-service to become healthy..."
    sleep 3
done
echo "hyrrapp-search-service is HEALTHY!"
```

### Step 4: Execute Post-Deployment Smoke Tests
Run the non-destructive smoke tests outlined in `post-deployment-verification.md`:
```bash
# 1. Liveness & Readiness check
curl -f http://localhost:8088/actuator/health/readiness || exit 1

# 2. Public job search smoke test
curl -f "http://localhost:8088/api/v1/search/jobs?q=engineer&size=1" || exit 1

# 3. Public autocomplete smoke test
curl -f "http://localhost:8088/api/v1/search/autocomplete?q=dev&domain=job" || exit 1
```

---

## 4. Emergency Contacts & Halt Triggers
If any of the following occur during deployment:
- Container exits with non-zero status code or OOM.
- Healthcheck fails for 3 consecutive intervals (45 seconds).
- Core search queries return HTTP 500 or crash.
- Cross-tenant data leakage is suspected.

**ACTION**: Immediately trigger rollback procedures specified in `rollback-and-recovery-runbook.md`.

