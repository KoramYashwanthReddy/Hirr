# HirrApp Module 45: Architecture & Deployment Readiness Assessment

## 1. Actual Architecture Classification

Based on empirical inspection of the Maven reactor configuration, Java package structure, deployment manifests, and runtime dependencies, HirrApp's actual production architecture is definitively classified as:

> **A high-performance Modular Monolith with an extracted transitional microservices reactor tree.**

### 1.1 Dual Maven Reactor Topology

The codebase maintains two distinct Maven reactors:
1. **Root Reactor (`pom.xml`):**
   - Packages the core enterprise monolithic application into a standalone Spring Boot fat JAR: `target/hyrrapp.jar` (size: ~95.8 MB).
   - Contains all domain modules (`modules/auth`, `modules/company`, `modules/jobs`, `modules/application`, `modules/interview`, `modules/recruitment`, `modules/automation`, `modules/notification`, `modules/billing`, `modules/calendar`).
   - Serves all vanilla JavaScript frontends from `src/main/resources/static/`.
   - Runs database migrations directly via manual SQL scripts (`src/main/resources/db/manual/`).
2. **Services Reactor (`services/pom.xml`):**
   - Standalone aggregator POM (`<packaging>pom</packaging>`) managing 15 extracted candidate microservices (`hyrrapp-common`, `hyrrapp-gateway`, `hyrrapp-jobs-service`, `hyrrapp-applications-service`, `hyrrapp-interview-service`, `hyrrapp-notification-service`, `hyrrapp-billing-service`, etc.).
   - Shares common data transfer objects, security filters, and exception models via `hyrrapp-common`.

---

## 2. Independent Build vs. Independent Deployment Reality

A central objective of the Module 44 and Module 45 audits was to empirically distinguish between **Independent Buildability** and **Independent Deployability**:

```
+-----------------------------------------------------------------------------------+
|                           BUILD & DEPLOYMENT REALITY MATRIX                       |
+------------------------------------+-----------------------+----------------------+
| Component / Service                | Independent Build     | Independent Deploy   |
+------------------------------------+-----------------------+----------------------+
| hyrrapp Monolith (target/hyrrapp)  | YES (Standalone Fat)  | YES (Production Unit)|
| hyrrapp-common                     | YES (Shared JAR)      | N/A (Library)        |
| hyrrapp-gateway                    | YES (Standalone Fat)  | YES (Routing Proxy)  |
| hyrrapp-applications-service       | YES (Standalone Fat)  | NO (Shared DB)       |
| hyrrapp-jobs-service               | YES (Standalone Fat)  | NO (Shared DB)       |
| hyrrapp-billing-service            | YES (Standalone Fat)  | YES (Private Schema) |
| hyrrapp-notification-service       | YES (Standalone Fat)  | YES (Queue Driven)   |
+------------------------------------+-----------------------+----------------------+
```

### 2.1 The Data Ownership Blocker

While `hyrrapp-applications-service` and `hyrrapp-jobs-service` can be compiled and packaged into independent runnable fat JARs, **they cannot be deployed independently in production**.

* **Root Cause:** Both candidate services access the same shared PostgreSQL database tables (`job_applications`, `job_postings`, `users`, `companies`) using direct Spring Data JPA entities.
* **Release Impact:** Any schema change or migration in the monolithic kernel immediately breaks or desynchronizes the candidate services unless both are released in lockstep.
* **Architectural Invariant:** A service cannot be considered truly microservice-ready until it owns a private, decoupled datastore with zero cross-database table joins.

---

## 3. Production Deployment Topology

The certified and supported production deployment topology for HirrApp is:

```
[ Internet / Candidates / Recruiters ]
                  | (HTTPS / TLS)
[ Ingress Controller / Reverse Proxy (Port 443 -> 8080) ]
                  |
[ HirrApp Modular Monolith Container (`hyrrapp.jar`) ]
      |                      |                     |
      | (JDBC / HikariCP)    | (Lettuce / RESP)    | (Local Disk / S3)
[ PostgreSQL 16+ ]       [ Redis 7+ ]        [ Document Store ]
   Port: 5432              Port: 6379           Surrogate Docs
```

* **Runtime Container:** Multi-stage Docker container based on `eclipse-temurin:21-jre-alpine`.
* **Process Security:** Runs as non-root user `appuser` (`USER 10001:10001`).
* **Graceful Termination:** Spring lifecycle shutdown timeout set to `30s`.
* **State Management:** Stateless application layer; session tokens governed by cryptographically signed stateless JWTs.
* **Cache & Rate Limiter:** Backed by Redis with in-memory local fallback limiters.

