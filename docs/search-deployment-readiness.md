# MODULE 39 — SEARCH SERVICE INDEPENDENT DEPLOYMENT READINESS

## 1. Executive Status & Classification

* **Service Name**: `hyrrapp-search-service`
* **Default Port**: `8088`
* **Artifact**: `hyrrapp-search-service-0.0.1-SNAPSHOT.jar`
* **Packaging**: Spring Boot Executable JAR
* **Independent Deployment Status**: **VERIFIED**

---

## 2. Verification Criteria & Evidence

### 2.1 Independent Build & Packaging: VERIFIED
* Declared as an independent Maven module in `services/pom.xml`.
* Compiles cleanly using Java 21 without requiring classes from the monolith.
* CycloneDX SBOM aggregate generation succeeds (`application.cdx.json`).
* Executable JAR created with `spring-boot-maven-plugin` specifying `mainClass` as `com.hyrrapp.search.SearchServiceApplication`.

### 2.2 Independent Runtime: VERIFIED
* Starts independently on Port `8088`.
* Exposes standard Spring Boot Actuator endpoints:
  * `/actuator/health` (Liveness & Readiness probes enabled).
  * `/actuator/info`
  * `/actuator/metrics`
* Graceful shutdown configured with a 30-second shutdown phase (`spring.lifecycle.timeout-per-shutdown-phase: 30s`).

### 2.3 Externalized Configuration: VERIFIED
* Database URL externalized via Spring Boot properties.
* JWT signing secret externalized via `${JWT_SECRET}`.
* Inter-service communication key externalized via `${INTERNAL_SERVICE_KEY}`.
* Elasticsearch hosts and toggle externalized via `${ELASTICSEARCH_HOSTS}` and `${ELASTICSEARCH_ENABLED}`.
* Zero hardcoded credentials or environment-specific values.

### 2.4 Data Decoupling & Storage Independence: VERIFIED
* Search projections maintain localized read-models: `search_job_projections`, `search_company_projections`, `search_candidate_projections`.
* Zero cross-service JPA entity joins or foreign key constraints.
* Zero reliance on or access to PostgreSQL port 5432.

### 2.5 Gateway Routing & Instant Reversibility: VERIFIED
* Integrated into `hyrrapp-gateway` route registry:
  * Route ID: `search-v1`
  * Path pattern: `/api/v1/search/**`
  * Timeout profile: `COMPLEX_API` (3000ms connect, 8000ms read)
  * Edge rate limiting tier: `search` (30 req/min, burst 45)
* Instant reversibility supported via `hyrrapp.gateway.cutoverSearch` flag:
  * `cutoverSearch: true` redirects inbound search traffic to `http://localhost:8088`.
  * `cutoverSearch: false` immediately reverts traffic to monolith core without service restarts.

---

## 3. Resilience & Failure Isolation

* If the Search Service or Elasticsearch cluster is down, other critical business functions (submitting job applications, scheduling interviews, updating profile data) continue operating without interruption.
* If external Elasticsearch is unreachable, the localized search projection fallback serves requests directly, guaranteeing business continuity.
