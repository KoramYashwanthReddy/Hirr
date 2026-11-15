# Module 9 Acceptance Checklist: API Gateway, Request Routing & External API Entry Points

| Item # | Acceptance Criterion | Verification Method | Status |
| :--- | :--- | :--- | :--- |
| **AC-01** | Gateway architecture aligns with ADR-0001 (Modular Monolith Baseline, no redundant gateway servers) | Inspected `gateway-routing-registry.json` and `GatewaySummaryDto` | **PASSED** |
| **AC-02** | External entry points audited and mapped across monolith and candidate services | Verified 22 routes in `gateway-routing-registry.json` | **PASSED** |
| **AC-03** | Rate limiting policies defined with key strategies and burst capacities | Verified 9 rate limiting tiers in `RateLimitingPolicyDto` | **PASSED** |
| **AC-04** | Header sanitization strips untrusted headers at gateway entry | Validated `GatewayHeaderSanitizationFilter` and policy assertions | **PASSED** |
| **AC-05** | Distributed correlation tracing (`X-Correlation-Id`, `X-Trace-Id`) enforced | Validated `CorrelationFilter` integration and policy mapping | **PASSED** |
| **AC-06** | SSRF prevention blocks internal loopback and metadata access on proxy routes | Verified `GatewayGovernanceServiceImpl.validateGatewayGovernance()` | **PASSED** |
| **AC-07** | Gateway REST API protected with `ADMIN` and `SUPER_ADMIN` roles | Verified `SecurityConfig.java` and `GatewayGovernanceController` | **PASSED** |
| **AC-08** | Frontend Gateway Control Center provides 5 governance tabs and drawer | Verified `frontend/app/admin/gateway-control-center/` | **PASSED** |
| **AC-09** | Backend automated tests execute green | `GatewayGovernanceServiceTest` & `GatewayGovernanceControllerTest` | **PASSED** |
| **AC-10** | Frontend automated tests execute green | `frontend/tests/gateway-control-center-dashboard.test.mjs` (5/5 pass) | **PASSED** |

