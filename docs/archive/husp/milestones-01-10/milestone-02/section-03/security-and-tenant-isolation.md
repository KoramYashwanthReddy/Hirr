# Hirr Unified Search Platform (HUSP) — Module 02: Security & Tenant Isolation

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_SECURITY_AND_TENANT_ISOLATION.md`

---

## 2. Threat Modeling & Attack Surface Evaluation

The security architecture of HUSP is designed against sixteen documented enterprise threat vectors:

| Threat ID | Threat Vector | Attack Scenario | Impact | Architectural Mitigation & Defense |
|---|---|---|---|---|
| **THREAT-01** | Unauthenticated Search Access | Attacker attempts to access private talent or pipeline searches without valid credentials. | Unauthorized data exposure of private hiring workflows. | Endpoints mapped in `SecurityConfig`; private routes require `authenticated()`. |
| **THREAT-02** | Role Escalation | General candidate user (`ROLE_USER`) attempts to call recruiter talent search (`/api/v1/search/candidates`). | Candidates scraping peer profiles or discovering competitor applications. | Method-level authorization (`@PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")`); returns HTTP 403. |
| **THREAT-03** | Cross-Tenant Data Leakage | Recruiter from Company A crafts query to view job applications or internal requisitions belonging to Company B. | Severe multi-tenant compliance breach; legal liability. | Non-removable query predicate injection (`AND company_id = :authCompanyId`) derived from server-side JWT claims. |
| **THREAT-04** | Candidate PII Exposure | Sourced talent query returns candidate phone numbers, personal email, or private recruiter evaluation notes. | GDPR / DPDP regulatory penalty; identity theft. | **Projection-Level Isolation**: Candidate PII fields are completely excluded from the OpenSearch document schema. |
| **THREAT-05** | Direct Search Engine Exposure | Attacker attempts to query OpenSearch REST API directly on Port 9200 from external internet. | Bypass of all application authentication, authorization, and tenant filters. | OpenSearch binds strictly to private Docker bridge network (`hyrrapp-ms-net`) on `127.0.0.1`. No public ingress. |
| **THREAT-06** | Forged Tenant Identifiers | Attacker sends arbitrary `X-Tenant-ID: 99` header to spoof company context. | Unauthorized data extraction from another tenant. | `GatewayHeaderSanitizationFilter` strips client-supplied tenant headers at edge; tenant context derived exclusively from verified JWT. |
| **THREAT-07** | Facet Count Disclosure | Attacker inspects facet counts (e.g. salary ranges or headcount per department) on private company data. | Leakage of confidential compensation benchmarks or hiring quotas. | Facet aggregations strictly inherit the same tenant and status filter clauses as document hit queries. |
| **THREAT-08** | Autocomplete Information Leakage | Unauthenticated user types single character into search bar and receives suggestions of confidential project codenames. | Internal strategic initiative leakage. | Autocomplete dictionaries are built exclusively from published, active public records. |
| **THREAT-09** | Cache Poisoning | Attacker injects malicious search query payload designed to populate Redis with crafted fake records. | Downstream users served incorrect or manipulated search results. | Search service only writes responses that originate from authenticated OpenSearch queries. |
| **THREAT-10** | Cache-Context Collisions | Tenant A and Tenant B submit identical search query ("Java"), and Tenant B is served cached results containing Tenant A data. | Cross-tenant data exposure via shared cache. | Cache keys are deterministically namespaced by tenant ID: `husp:cache:<tenant_id>:<query_hash>`. |
| **THREAT-11** | Event Replay & Duplicate Ingestion | Attacker replays intercepted Kafka domain event to force duplicate projection creation. | Inconsistent document counts and corrupted facet summaries. | `SearchIndexingServiceImpl` enforces idempotency via `search_inbox_events` table; duplicate IDs are skipped. |
| **THREAT-12** | Query Syntax Injection (ReDoS / Lucene DoS) | Attacker submits complex wildcards (`*.*.*.*`) or unescaped regexes to exhaust search cluster CPU. | OpenSearch cluster CPU spike; denial of service for all platform users. | Query terms are strictly sanitized; wildcard leading tokens are stripped; maximum clause count capped at 1024. |
| **THREAT-13** | Excessive Deep Pagination OOM | Attacker requests `page=50000&size=100`, forcing OpenSearch to score and sort 5,000,000 documents in heap. | OpenSearch node Out-of-Memory (OOM) crash. | Deep paging is bounded to `max_result_window = 10000`; deeper traversal requires cursor-based `search_after`. |
| **THREAT-14** | Keystroke Flooding DoS | Script rapidly fires hundreds of search queries per second to saturate search workers. | API Gateway and OpenSearch thread pool exhaustion. | Token-bucket rate limiting at Gateway: 100 RPM global, 20 RPM talent search. |
| **THREAT-15** | Sensitive PII Logging | Search service logs full queries, capturing candidate names, credit card numbers, or passwords. | Log aggregation system stores unencrypted PII in violation of privacy laws. | `SafeHttpLoggingFilter` redacts Authorization headers; Logback masks recognized email, phone, and card patterns. |
| **THREAT-16** | Indexing of Deleted / Revoked Records | User invokes GDPR "Right to be Forgotten", but candidate document remains visible in search. | Non-compliance with legal erasure deadlines. | Deletion events (`EntityDeletedEvent`) trigger immediate synchronous delete calls to OpenSearch within <= 2.0s. |

---

## 3. Defense-in-Depth Security Layers

```
[ INCOMING HTTPS REQUEST ]
            |
            v
+-----------------------------------------------------------------------------------+
| LAYER 1: GATEWAY SANITIZATION & RATE LIMITING                                     |
|  - Drops unverified 'X-Tenant-ID', 'X-User-ID', 'X-Roles' headers                 |
|  - Applies Token-Bucket Rate Limiter (20 RPM Talent, 100 RPM Global)              |
+-----------------------------------------------------------------------------------+
            |
            v
+-----------------------------------------------------------------------------------+
| LAYER 2: CRYPTOGRAPHIC JWT VALIDATION (JwtAuthenticationFilter)                  |
|  - Validates HMAC-SHA256 signature against JWT_SECRET                             |
|  - Verifies token expiration (86400000 ms) and not-before claims                  |
|  - Populates SecurityContextHolder with validated Principal & Authorities         |
+-----------------------------------------------------------------------------------+
            |
            v
+-----------------------------------------------------------------------------------+
| LAYER 3: TRUSTED TENANT CONTEXT DERIVATION (TenantContextFilter)                  |
|  - Extracts 'companyId' claim directly from cryptographically validated token     |
|  - Binds verified TenantContext to ThreadLocal request scope                      |
+-----------------------------------------------------------------------------------+
            |
            v
+-----------------------------------------------------------------------------------+
| LAYER 4: METHOD-LEVEL AUTHORIZATION (@PreAuthorize)                               |
|  - Public Discovery: PermitAll (Enforces 'status = ACTIVE' in query)              |
|  - Sourced Talent Discovery: Requires ROLE_RECRUITER or ROLE_COMPANY_ADMIN        |
|  - Administrative Search: Requires ROLE_ADMIN or ROLE_SUPER_ADMIN                 |
+-----------------------------------------------------------------------------------+
            |
            v
+-----------------------------------------------------------------------------------+
| LAYER 5: MANDATORY PREDICATE INJECTION (OpenSearchQueryBuilder)                   |
|  - Private Queries: Injects MUST clause: 'term: { company_id: <tenantContext> }'  |
|  - Public Queries: Injects MUST clause: 'term: { status: "ACTIVE" }'              |
+-----------------------------------------------------------------------------------+
            |
            v
+-----------------------------------------------------------------------------------+
| LAYER 6: PROJECTION-LEVEL PII EXCLUSION (Physical Schema Protection)             |
|  - Candidate search documents contain ZERO sensitive contact fields               |
|  - Physical impossibility of leaking phone/email from search cluster              |
+-----------------------------------------------------------------------------------+
```

---

## 4. Role-Based Search Authorization Matrix

| User Role | Public Jobs | Public Companies | Talent Discovery (`/search/candidates`) | Application Pipeline (`/applications/search`) | Admin Search (`/search/global`) |
|---|---|---|---|---|---|
| **Anonymous / Public** | Allowed (`ACTIVE` only) | Allowed (`VERIFIED` only) | **Denied (401)** | **Denied (401)** | **Denied (401)** |
| **`ROLE_USER` (Candidate)**| Allowed | Allowed | **Denied (403)** | Allowed (Own applications only) | **Denied (403)** |
| **`ROLE_RECRUITER`** | Allowed | Allowed | Allowed (Public cards only) | Allowed (Tenant scoped) | **Denied (403)** |
| **`ROLE_HIRING_MANAGER`** | Allowed | Allowed | Allowed (Tenant scoped) | Allowed (Assigned jobs only) | **Denied (403)** |
| **`ROLE_INTERVIEWER`** | Allowed | Allowed | **Denied (403)** | Allowed (Assigned interviews only) | **Denied (403)** |
| **`ROLE_COMPANY_ADMIN`** | Allowed | Allowed | Allowed | Allowed (Full company scope) | **Denied (403)** |
| **`ROLE_ADMIN`** | Allowed | Allowed | Allowed | Allowed (Platform-wide audit) | Allowed |
| **`ROLE_SUPER_ADMIN`** | Allowed | Allowed | Allowed | Allowed (Full access) | Allowed |

