# HirrApp Unified Search Platform (HUSP) — Module 42
## Known Gaps, Limitations, and Future Roadmap Handoff

### 1. Documented Gaps & Non-Functional Boundaries

In accordance with strict architectural boundaries for Module 42, the following areas remain intentionally out of scope:

1. **Search Cache Invalidation (Reserved for Module 43)**:
   - Module 42 verifies that cache keys incorporate authorization attributes (e.g. `effectiveTenantId`, `candidateAccess`). However, distributed Redis caching, time-to-live policies, and real-time cache invalidation hooks triggered by entity change data capture are deferred to **Module 43 — Search Caching and Cache Invalidation**.
2. **Local In-Memory Projection for DOCUMENT Domain**:
   - In offline/hermetic test modes where OpenSearch is unavailable, `DefaultUnifiedSearchExecutionAdapter` provides local projection fallbacks for `JOB`, `COMPANY`, and `CANDIDATE`. Single-domain `DOCUMENT` retrieval in hermetic offline mode returns HTTP 503 (`SearchExecutionUnavailableException`) because documents require full OpenSearch index ingestion. When multi-domain search is invoked with `JOB` and `DOCUMENT`, HUSP returns HTTP 200 with partial success semantics.
3. **Dynamic ABAC Rules Engine**:
   - Current search authorization is RBAC-centered with server-side tenant boundary enforcement. Fine-grained Attribute-Based Access Control (ABAC) policies (e.g. restricting candidate views based on requisition assignment status or NDA signing status) are planned for advanced recruitment governance modules.
4. **Third-Party OIDC / SAML SSO Multi-IdP Federation**:
   - Authentication relies on HirrApp's internal JWT token infrastructure. External identity federation and SCIM directory synchronization remain part of platform identity infrastructure.

---

### 2. Forward Compatibility with Module 43
* **Module 43 Handoff Point**: `SearchAutocompleteEngine` currently includes a local concurrent-map cache that partitions keys by `normQuery|domainFilter|effectiveTenantId|candidateAccess`.
* Module 43 will elevate this to an enterprise distributed cache architecture with tenant-aware cache keys and automated invalidation upon write operations.

