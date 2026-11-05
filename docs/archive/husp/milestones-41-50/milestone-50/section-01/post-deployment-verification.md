# Hirr Unified Search Platform (HUSP) — Module 50: Post-Deployment Verification

## 1. Post-Deployment Verification Framework

Following any deployment or rolling update of `hyrrapp-search-service`, the post-deployment verification sequence executes synthetic, read-only smoke tests to confirm operational integrity without polluting production data.

```mermaid
sequenceDiagram
    participant Deployer as Deployment Pipeline / SRE
    participant Actuator as /actuator/health
    participant Gate as /api/v1/search/admin/governance/release-gate
    participant SearchApis as Public Search APIs

    Deployer->>Actuator: 1. Poll /actuator/health/liveness (HTTP 200)
    Deployer->>Actuator: 2. Poll /actuator/health/readiness (HTTP 200)
    Deployer->>Gate: 3. Query Release Gate (readyForRelease == true)
    Deployer->>SearchApis: 4. Smoke Test GET /api/v1/search/jobs?q=engineer
    SearchApis-->>Deployer: HTTP 200 OK + Valid Payload
    Deployer->>SearchApis: 5. Smoke Test GET /api/v1/search/facets
    SearchApis-->>Deployer: HTTP 200 OK + Valid Facets
    Deployer->>SearchApis: 6. Smoke Test GET /api/v1/search/autocomplete?q=dev
    SearchApis-->>Deployer: HTTP 200 OK + Valid Suggestions
    Note over Deployer: Deployment Verified & Marked Active
```

---

## 2. Post-Deployment Verification Test Steps

### Step 1: Health Probes & Platform Readiness
Verify that container probes respond with HTTP 200:
```bash
curl -s -f http://localhost:8088/actuator/health/liveness | grep '"status":"UP"'
curl -s -f http://localhost:8088/actuator/health/readiness | grep '"status":"UP"'
```

### Step 2: Release Gate Integrity
Inspect the release gate status using an administrative token:
```bash
curl -s -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  http://localhost:8088/api/v1/search/admin/governance/release-gate | jq .data.readyForRelease
```
*Expected Value*: `true`.

### Step 3: Non-Destructive Public Search Smoke Tests
1. **Public Job Search**:
   ```bash
   curl -s -f "http://localhost:8088/api/v1/search/jobs?q=engineer&size=5" | jq .success
   ```
   *Expected Value*: `true`.
2. **Public Company Search**:
   ```bash
   curl -s -f "http://localhost:8088/api/v1/search/companies?q=tech&size=5" | jq .success
   ```
   *Expected Value*: `true`.
3. **Public Facet Aggregation**:
   ```bash
   curl -s -f "http://localhost:8088/api/v1/search/facets" | jq .success
   ```
   *Expected Value*: `true`.
4. **Public Autocomplete Typeahead**:
   ```bash
   curl -s -f "http://localhost:8088/api/v1/search/autocomplete?q=dev&domain=job" | jq .success
   ```
   *Expected Value*: `true`.

### Step 4: Security & Boundary Verification
Confirm that privileged candidate search fails closed for anonymous calls:
```bash
HTTP_STATUS=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8088/api/v1/search/candidates?q=sarah)
test "$HTTP_STATUS" = "403" || (echo "Security failure: expected 403, got $HTTP_STATUS" && exit 1)
```

---

## 3. Post-Deployment Sign-off Matrix

| Verification Check | Target Endpoint | Expected Status | Automation Tool |
|---|---|---|---|
| Liveness Probe | `/actuator/health/liveness` | HTTP 200 (`UP`) | Docker / K8s probe |
| Readiness Probe | `/actuator/health/readiness` | HTTP 200 (`UP`) | Docker / K8s probe |
| Composite Health | `/actuator/health` | HTTP 200 (`UP`) | SRE dashboard |
| Release Gate | `/api/v1/search/admin/governance/release-gate` | HTTP 200 (`PASSED`) | CI/CD gate |
| Public Job Search | `/api/v1/search/jobs` | HTTP 200 | Synthetic probe |
| Public Company Search | `/api/v1/search/companies` | HTTP 200 | Synthetic probe |
| Facets Aggregation | `/api/v1/search/facets` | HTTP 200 | Synthetic probe |
| Autocomplete Typeahead | `/api/v1/search/autocomplete` | HTTP 200 | Synthetic probe |
| Security Fail-Closed | `/api/v1/search/candidates` | HTTP 403 (unauth) | Security audit probe |

