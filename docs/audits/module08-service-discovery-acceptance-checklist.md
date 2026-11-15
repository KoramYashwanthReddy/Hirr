# Module 8 Acceptance Checklist — Service Discovery, Registration & Internal Service Communication

| Item # | Verification Criteria | Expected Outcome | Actual Outcome | Status |
| :--- | :--- | :--- | :--- | :--- |
| **AC-01** | Prerequisite review | Grounded in verified Module 1–7 deliverables and ADR-0001 | Reused modular monolith baseline, configuration catalog, and roadmap | **PASS** |
| **AC-02** | Service discovery strategy | Justified discovery decision without unnecessary infrastructure | Hybrid strategy selected: in-process interfaces + direct config; no registry | **PASS** |
| **AC-03** | Service inventory | Authoritative catalog of services, environments, and strategies | 8 services cataloged with explicit ownership, strategies, and health probes | **PASS** |
| **AC-04** | Communication relationships | Documented communication paths, protocols, and purposes | 5 directed relationships cataloged with timeout and retry policies | **PASS** |
| **AC-05** | Service identity & addressing | Logical identities distinct from physical IP addresses | Services identified by logical IDs; addresses resolved via safe resolver | **PASS** |
| **AC-06** | SSRF & URL safety | Unknown service IDs rejected; arbitrary URL calls prevented | `InternalServiceEndpointResolver` strictly validates allowed service IDs | **PASS** |
| **AC-07** | Timeouts & performance | Explicit connection and read timeouts configured | 3000ms connect / 5000ms read (8000ms for AI); no infinite blocking | **PASS** |
| **AC-08** | Failure handling & retries | Non-idempotent operations protected against blind retries | `REL-SUPPORT-TO-BILLING` strictly forbids automated retries | **PASS** |
| **AC-09** | Service authentication | Internal calls authenticated via service key or JWT | Supported via `X-Internal-Service-Key` or `SecurityContextHolder` | **PASS** |
| **AC-10** | Tenant context propagation | Tenant boundaries preserved across services | Validated via authenticated context, never via unverified caller headers | **PASS** |
| **AC-11** | Machine-readable registry | Version-controlled JSON registry artifact | Created `service-discovery-inventory.json` under `src/main/resources/architecture/` | **PASS** |
| **AC-12** | Backend validation engine | Automated verification of services, relationships, and retries | `ServiceDiscoveryServiceImpl` validates relationships and retry safety | **PASS** |
| **AC-13** | Backend REST APIs | Endpoints for summary, services, relationships, endpoints, diagnostics, validate | Implemented under `/api/v1/support/discovery/*` secured via Spring Security | **PASS** |
| **AC-14** | Frontend discovery center UI | Interactive 5-tab dashboard in existing admin console | Built in `frontend/app/admin/service-discovery/` with KPI cards and drawer | **PASS** |
| **AC-15** | Backend automated tests | Unit and MockMvc test coverage for service and controller | 10 tests run: 10 passed, 0 failures, 0 errors | **PASS** |
| **AC-16** | Frontend automated tests | Automated test suite verifying dashboard exports and DOM elements | 5 tests run: 5 passed, 0 failures, 0 errors | **PASS** |
| **AC-17** | Documentation deliverables | Architecture specification and implementation reports delivered | Created docs in `docs/architecture/` and `docs/audits/` | **PASS** |
| **AC-18** | Strict scope boundary | No premature implementation of Module 9 gateway routing | Maintained strict boundary within Module 8 scope | **PASS** |

