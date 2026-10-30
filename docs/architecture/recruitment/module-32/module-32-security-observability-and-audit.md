# Module 32: Security Observability & Audit

## 1. Security Event Telemetry Architecture
Observability into authentication attempts, authorization failures, rate-limit threshold breaches, and replay attacks is mandatory for enterprise security operations (SecOps).

HirrApp instruments security observability across four cooperating components:
1. `CorrelationFilter`: Injects `X-Request-ID`, `X-Correlation-ID`, and `traceparent` (W3C standard) into MDC.
2. `SafeHttpLoggingFilter`: Logs ingress and egress HTTP metadata while masking sensitive authorization headers and body fields.
3. `TenantSecurityAuditLogger` & `AuthSecurityAuditLogger`: Records structured security audit events.
4. `GatewayHealthIndicator`: Exposes real-time gateway health status to Spring Boot Actuator (`/actuator/health`).

---

## 2. Monitored Security Events & Alert Thresholds

| Security Event | Trigger Condition | Log Level | MDC Context Captured | Alerting Threshold |
| :--- | :--- | :--- | :--- | :--- |
| **Authentication Failure** | Invalid token signature, expired token, revoked session | WARN | `path`, `remoteAddr`, `correlationId` | > 20 / min |
| **Authorization Denial** | User attempting access to unauthorized recruiter or admin route | WARN | `userEmail`, `path`, `requiredRoles`, `actualRoles` | > 5 / min |
| **Replay Attack Detected** | Duplicate nonce presented within HMAC validity window | WARN | `callerService`, `nonce`, `timestampMs` | **Immediate Critical Alert** |
| **Direct Internal Ingress Blocked** | External client attempting to hit `/internal/**` directly | WARN | `path`, `remoteAddr`, `correlationId` | > 3 / min |
| **Untrusted Header Stripped** | Inbound request containing `X-Internal-Service-Key` or `X-Tenant-ID` | WARN | `headerName`, `path`, `remoteAddr` | > 10 / min |
| **Rate Limit Exceeded** | Client exceeding per-minute tier limit | WARN | `rateType`, `rateKey`, `path` | > 50 / min |

---

## 3. Safe Logging Rules Enforced
1. **Never Log Full JWTs:** `SafeHttpLoggingFilter` replaces tokens with `Bearer [REDACTED]`.
2. **Never Log Secrets or Signatures:** `X-Internal-Service-Key` and `X-Internal-Signature` are completely masked in log outputs.
3. **No PII or Document Payloads in Logs:** Candidate resume text, offer compensation numbers, and background check documents are never dumped to stdout.

