# API Gateway, Request Routing & External API Entry Points

## 1. Executive Summary

This architecture document formally specifies the API Gateway architecture, routing policies, rate-limiting tiers, and security entry safeguards for the HirrApp recruitment and enterprise support platform.

In alignment with **ADR-0001 (Modular Monolith Baseline)** and **ADR-0002 (In-Process Domain Event Bus)** established in Module 5, the primary API entry point for HirrApp is an **In-Application Modular Monolith Gateway**. External reverse proxies (such as Spring Cloud Gateway, Kong, or Envoy) are deliberately omitted for monolith-internal interactions to prevent redundant network serialization hops, unneeded infrastructure failure domains, and operational overhead. 

For candidate microservices (`SVC-TRUST-SAFETY` and `SVC-SUPPORT-AI`), the gateway functions as an edge reverse proxy and facade, enforcing uniform authentication, correlation tracing, rate limiting, and SSRF prevention.

---

## 2. Gateway Architecture & Path Conventions

### 2.1 Ingress Path Topology

```
                  ┌──────────────────────────────────────────────┐
                  │          External Clients / Browser          │
                  └──────────────────────┬───────────────────────┘
                                         │ HTTPS / REST
                                         ▼
                  ┌──────────────────────────────────────────────┐
                  │    HirrApp Modular Monolith Gateway Entry    │
                  │   (SecurityFilterChain + SanitizationFilter) │
                  └──────┬────────────────┬──────────────┬───────┘
                         │                │              │
        ┌────────────────┘                │              └────────────────┐
        ▼                                 ▼                               ▼
┌──────────────┐                 ┌────────────────┐               ┌──────────────┐
│ Public APIs  │                 │ Authenticated  │               │ Reverse      │
│ (/api/auth,  │                 │ Domain Routes  │               │ Proxy Routes │
│  search)     │                 │ (/api/v1/*)    │               │ (Candidate)  │
└──────────────┘                 └────────────────┘               └──────┬───────┘
                                                                         │
                                                          ┌──────────────┴──────────────┐
                                                          ▼                             ▼
                                                ┌──────────────────┐          ┌──────────────────┐
                                                │ SVC-TRUST-SAFETY │          │  SVC-SUPPORT-AI  │
                                                │ (Candidate Svc)  │          │ (Candidate Svc)  │
                                                └──────────────────┘          └──────────────────┘
```

### 2.2 Path Versioning Conventions
- Canonical REST endpoints are prefixed with `/api/v1/`.
- Unversioned endpoints (`/api/auth/**`) are maintained for backward compatibility.
- Internal-only routes are prefixed with `/internal/**` and strictly isolated from public internet ingress.
- Infrastructure and probe endpoints are exposed under `/actuator/health/**`.

---

## 3. Rate Limiting & Throttling Tiers

To safeguard platform stability, multi-tier rate limiting is enforced based on route classification:

| Rate Limit Tier | RPM Limit | Burst Capacity | Key Strategy | Primary Protection Objective |
| :--- | :--- | :--- | :--- | :--- |
| `AUTH_STRICT` | 60 | 10 | `CLIENT_IP` | Brute-force credential and credential stuffing defense. |
| `STANDARD_API` | 300 | 50 | `USER_ID_OR_IP` | General authenticated user and candidate queries. |
| `PAYMENT_SECURE` | 60 | 5 | `USER_ID` | Double-charging and duplicate checkout transaction prevention. |
| `WEBHOOK_INGRESS` | 600 | 100 | `WEBHOOK_ORIGIN_IP` | Signed third-party payment (Stripe/Razorpay) notifications. |
| `SEARCH_PUBLIC` | 300 | 30 | `CLIENT_IP` | Aggressive web bot and data scraping mitigation. |
| `AI_COPILOT` | 30 | 5 | `USER_ID` | High-cost LLM compute quota management. |
| `ADMIN_DIAGNOSTICS` | 180 | 20 | `USER_ID` | Administrative audit queries and architecture telemetry. |
| `INTERNAL_UNLIMITED`| 30,000 | 1,000 | `SERVICE_NAME` | High-throughput internal cluster backpressure. |
| `HEALTH_PROBE` | 1,200 | 100 | `PROBE_IP` | Kubernetes readiness/liveness probing without throttling. |

---

## 4. Security Enforcement & Header Governance

### 4.1 Header Sanitization
The gateway enforces strict header sanitization at the external perimeter. Untrusted client headers that could lead to privilege spoofing or authentication bypass are stripped:
- `X-Forwarded-User`: Stripped to prevent identity forgery.
- `X-Internal-Service-Key`: Stripped to prevent external impersonation of microservice mesh credentials.
- `X-User-Roles`: Stripped; roles are exclusively derived from validated JWT claims.
- `X-Tenant-Override`: Stripped; tenancy context is derived strictly from tenant tokens.

### 4.2 Distributed Tracing & Observability
The gateway guarantees propagation of distributed correlation identifiers across all synchronous and asynchronous boundaries:
- `X-Correlation-Id`: Generated if absent, preserved across all downstream calls.
- `X-Trace-Id` & `X-Request-Id`: Maintained for OpenTelemetry and structured logging.

### 4.3 SSRF Mitigation for Reverse Proxies
For candidate microservice routes (`REMOTE_REVERSE_PROXY`), the gateway applies strict destination verification:
- Only whitelisted internal schemes (`http`, `https`) are permitted.
- Hostnames resolving to loopback (`127.0.0.1`), link-local metadata (`169.254.169.254`), or unapproved IP subnets are actively rejected.

---

## 5. Verification & Acceptance

The gateway routing configuration and security policies are governed via the automated registry in [gateway-routing-registry.json](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/architecture/gateway-routing-registry.json) and inspected in real time via the **HirrApp API Gateway & Routing Control Center** frontend dashboard.

