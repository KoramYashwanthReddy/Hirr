# Health Endpoint Contract & Probe Specification

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 08 of 50 — Service Runtime Template & Health Contracts  
**Specification Type:** SRE & Kubernetes Operational Contract  

---

## 1. Executive Summary

This document specifies the authoritative health and probe contracts for all HirrApp services. By standardizing health endpoints across the ecosystem, HirrApp guarantees deterministic load balancing, rapid failure isolation, safe zero-downtime rolling updates, and absolute protection against restart loops during transient infrastructure outages.

---

## 2. Core Operational Probe Philosophy

```mermaid
graph TD
    A[Kubernetes / Container Orchestrator] --> B[Liveness Probe]
    A --> C[Readiness Probe]
    
    B -->|Checks Internal JVM & Deadlocks| D{Is JVM Alive?}
    D -->|YES: 200 OK| E[Keep Container Running]
    D -->|NO: 503 / Timeout| F[Restart Container]
    
    C -->|Checks Authoritative Dependency| G{Can Accept Traffic?}
    G -->|YES: 200 OK| H[Route Traffic to Pod]
    G -->|NO: 503 DOWN| I[Temporarily Remove from Load Balancer]
```

### 2.1 Liveness Probe Contract
* **Question:** *Is this process functioning internally, or has it entered an unrecoverable deadlock/fatal state requiring a process restart?*
* **Endpoint:** `/actuator/health/liveness`
* **HTTP Method:** `GET`
* **Success Status:** `200 OK` (`{"status":"UP"}`)
* **Mandatory Rule:** **Liveness MUST NEVER check external dependencies.**
  * Do NOT check PostgreSQL database connectivity.
  * Do NOT check Redis cache connectivity.
  * Do NOT check Kafka broker availability.
  * *Rationale:* If the database suffers a temporary network glitch or connection pool saturation, restarting 50 microservice instances will exacerbate the outage into a thunderous recovery storm. Liveness checks internal JVM health only.

### 2.2 Readiness Probe Contract
* **Question:** *Is this service currently prepared to receive and successfully process client traffic assigned to it?*
* **Endpoint:** `/actuator/health/readiness`
* **HTTP Method:** `GET`
* **Success Status:** `200 OK` (`{"status":"UP"}`)
* **Failure Status:** `503 SERVICE UNAVAILABLE` (`{"status":"DOWN"}`)
* **Mandatory Rules:**
  1. **Authoritative Dependencies Only:** A service should only check dependencies whose failure renders incoming business requests impossible to fulfill (e.g. authoritative database for that service).
  2. **Bounded Probe Timeout:** Probes must execute within a strict timeout (max 2 seconds). Long queries (e.g., table scans, cross-service RPCs) are strictly forbidden.
  3. **No Circular Readiness Checks:** Service A must never check Service B's readiness if Service B checks Service A. Edge Gateway checks route registry health, not all downstream microservices simultaneously.
  4. **Optional Integration Isolation:** If an optional integration (e.g. SMTP email or external calendar sync) is down, readiness must remain `UP` so core user traffic is not blocked.

---

## 3. Health Endpoint Inventory & Exposure Matrix

| Endpoint Path | Target Consumer | Primary Function | Auth Required? (Prod) | Details Shown (Prod) | Safe for Public LB? |
| :--- | :--- | :--- | :---: | :---: | :---: |
| `/actuator/health` | SRE Monitoring | Aggregated platform health | Anonymous for status; Auth for details | Status only (`UP`/`DOWN`) | Yes (Status only) |
| `/actuator/health/liveness` | Orchestrator (Kubelet) | Process liveness probe | No | `{"status":"UP"}` | Internal Only |
| `/actuator/health/readiness` | Orchestrator / Ingress | Ingress traffic routing probe | No | `{"status":"UP"}` | Internal Only |
| `/actuator/info` | GitOps / CI/CD | Build version, Git commit, JVM version | No | Non-sensitive build info | Yes |
| `/actuator/metrics` | Prometheus Scraper | JVM & HTTP runtime metrics | Yes (`when_authorized`) | Sanitized metric counters | Internal Only |

---

## 4. Response Schemas & Sanitization

### 4.1 Public / Unauthenticated Health Response
In staging and production, unauthenticated requests to `/actuator/health` receive solely high-level status without infrastructure details:
```json
{
  "status": "UP"
}
```

### 4.2 Authorized SRE Health Response
When queried with administrator credentials (`roles: "ADMIN,SUPER_ADMIN"`), detailed diagnostic metadata is returned without leaking credentials:
```json
{
  "status": "UP",
  "components": {
    "db": {
      "status": "UP",
      "details": {
        "database": "PostgreSQL",
        "validationQuery": "isValid()"
      }
    },
    "diskSpace": {
      "status": "UP",
      "details": {
        "total": 512000000000,
        "free": 320000000000,
        "threshold": 10485760
      }
    },
    "livenessState": {
      "status": "UP"
    },
    "readinessState": {
      "status": "UP"
    },
    "serviceObservability": {
      "status": "UP",
      "details": {
        "serviceName": "hyrrapp-billing-service",
        "databaseConnectivity": "UP",
        "requestCorrelation": "ENABLED",
        "w3cTracing": "READY",
        "sensitiveDataRedaction": "ACTIVE"
      }
    }
  }
}
```

### 4.3 Sanitization Rules (Verified by Automated Tests)
Health indicators must NEVER output:
* Database connection URLs containing hostnames or ports (e.g. `jdbc:postgresql://db.internal:5432`).
* Passwords, tokens, or JWT signing secrets.
* Database usernames (e.g. `postgres`, `sa`).
* Raw SQL exception stack traces.
* Verified by `ServiceRuntimeAndHealthContractsTest$HealthContractsTests.testHealthDetailsSanitization()`.
