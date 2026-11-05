# Hirr Unified Search Platform (HUSP) — Module 50: Pre-Release Validation

## 1. Automated Release Gate Evaluation

HUSP enforces an automated, programmatic release gate implemented by `SearchReleaseGateEvaluator` and exposed to platform administrators and CI/CD pipelines via `GET /api/v1/search/admin/governance/release-gate`.

```mermaid
flowchart TD
    Start([Pre-Release Verification Initiated]) --> BuildCheck[1. Build & Maven Enforcer Gate]
    BuildCheck -->|Pass| TestCheck[2. Unit & Integration Test Suite - 720 Tests]
    TestCheck -->|Pass| SecCheck[3. Secret Entropy & Hygiene Gate]
    SecCheck -->|Pass| StorageCheck[4. PostgreSQL Authoritative Connectivity]
    StorageCheck -->|Pass| EngineCheck[5. OpenSearch / Local Fallback Check]
    EngineCheck -->|Pass| CacheCheck[6. Multi-Tier Cache Readiness]
    CacheCheck -->|Pass| IngestCheck[7. Ingestion Pipeline & Consumer Health]
    IngestCheck -->|Pass| GateDecision{All Mandatory Passed?}

    GateDecision -->|Yes, zero warnings| StatusPassed[Status: PASSED - Release Approved]
    GateDecision -->|Yes, with fallback| StatusWarn[Status: PASSED_WITH_WARNINGS - Release Approved]
    GateDecision -->|No, mandatory failure| StatusFail[Status: FAILED - Release Blocked]
```

---

## 2. Release Gate Decision Matrix

| Gate Category | Subsystem Check | Mandatory? | Success Condition | Failure Behavior |
|---|---|---|---|---|
| **Build & Packaging** | `maven-enforcer-plugin` | **YES** | Java >= 21, Maven >= 3.8.0, zero banned dependencies | Build aborted; no artifact produced. |
| **Test Verification** | Full Search Test Suite | **YES** | 100% pass rate across 720 backend tests | Pipeline halts with non-zero exit code. |
| **Security Hygiene** | JWT Key Entropy | **YES** | Secret non-blank and length >= 32 characters | Status `FAILED`; deployment blocked. |
| **Security Hygiene** | Internal Service Secret | **YES** | Key non-blank and length >= 32 characters | Status `FAILED`; deployment blocked. |
| **Storage Layer** | PostgreSQL Projections | **YES** | Database reachable, projections table readable | Status `FAILED`; deployment blocked. |
| **Derived Index** | OpenSearch Integration | **NO** | Clustered ping UP or safe local projection fallback | If cluster down but enabled -> Warning/Failed. If disabled -> `PASSED_WITH_WARNINGS`. |
| **Cache Tier** | L1/L2 Redis & Caffeine | **YES** | DualTierSearchCacheManager initialized | Status `FAILED`; deployment blocked. |
| **Event Pipeline** | Kafka CDC Ingestion | **YES** | Kafka consumer initialized, topics valid | Status `FAILED`; deployment blocked. |
| **Schema Integrity** | Canonical Index Families | **YES** | All 4 families (`JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT`) registered | Status `FAILED`; deployment blocked. |

---

## 3. Pre-Release Verification Sign-off Criteria

A release is marked `readyForRelease = true` **only if**:
1. Zero mandatory checks have failed.
2. All 720 service automated tests have completed with status `BUILD SUCCESS`.
3. The generated CycloneDX SBOM v1.6 is non-empty and validates against the official schema.
4. The deployment artifact checksum is recorded in the release manifest.

