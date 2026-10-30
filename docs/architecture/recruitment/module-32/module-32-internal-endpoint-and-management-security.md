# Module 32: Internal Endpoint & Management Security

## 1. Management & Actuator Security Posture
Spring Boot Actuator endpoints expose deep application diagnostics, telemetry, and environment properties. Left unprotected, they represent severe information disclosure and remote code execution vulnerabilities.

HirrApp enforces strict role-based tiering on all Actuator and internal operational endpoints.

---

## 2. Actuator Endpoint Authorization Tiering

| Endpoint Path | Access Level | Permitted Caller | Exposed Information |
| :--- | :--- | :--- | :--- |
| `/actuator/health` | Public | Anonymous / K8s Probes | Overall status (`UP`/`DOWN`). Internal database/redis connection strings hidden. |
| `/actuator/health/liveness` | Public | Kubernetes Liveness Probe | Basic process responsiveness. |
| `/actuator/health/readiness` | Public | Kubernetes Readiness Probe | Application readiness to accept ingress traffic. |
| `/actuator/info` | Public | Anonymous | Basic application metadata and version. |
| `/actuator/metrics/**` | Privileged | `ROLE_ADMIN`, `ROLE_SUPER_ADMIN` | Detailed JVM metrics, request timers, GC statistics. |
| `/actuator/env/**` | Privileged | `ROLE_SUPER_ADMIN` | Environment properties (secrets and passwords masked). |
| `/actuator/mappings` | Privileged | `ROLE_ADMIN`, `ROLE_SUPER_ADMIN` | Full Spring MVC request mapping inventory. |
| `/actuator/threaddump` | Privileged | `ROLE_SUPER_ADMIN` | Live JVM thread states and diagnostic stacks. |
| `/actuator/heapdump` | Privileged | `ROLE_SUPER_ADMIN` | Diagnostic memory snapshots. |

---

## 3. Internal Service Endpoint Protection (`/internal/**`)
- All endpoints rooted under `/internal/**` are isolated:
  - Spring Security enforces `.requestMatchers("/internal/**").hasRole("INTERNAL_SERVICE")`.
  - Filter chain intercepts requests via `InternalServiceSecurityFilter`.
  - Callers must provide:
    1. A signed Service JWT with `typ: "SERVICE"` and audience `hirrapp-monolith`, OR
    2. A time-bound HMAC signature (`X-Internal-Signature`, `X-Internal-Timestamp`, `X-Internal-Nonce`), OR
    3. An authorized pre-shared internal service key.
  - End-user tokens (`typ: "USER"`) presented on `/internal/**` are strictly rejected with HTTP 403.
  - Ingress filter `GatewayHeaderSanitizationFilter` rejects direct external access when `blockDirectInternalAccess` is true.

