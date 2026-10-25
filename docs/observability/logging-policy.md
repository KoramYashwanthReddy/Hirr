# HirrApp Enterprise Logging Policy & Architecture

## 1. Objectives & Principles

This policy defines the structured logging, request correlation, sensitive data protection, and retention standards for **HirrApp** (`careertrack-backend`).

Logging must provide immediate, high-fidelity diagnostic observability across distributed service boundaries while strictly enforcing data privacy, zero credential exposure, and low operational overhead.

---

## 2. Environment-Specific Log Output Architecture

HirrApp configures Spring Boot via [logback-spring.xml](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/logback-spring.xml) with environment profile segregation:

### 2.1 Local Development Profile (`dev`, `test`, `default`)
Human-readable, colored console format optimized for developer productivity:
```
2026-10-25 20:30:15.123  INFO [http-nio-8080-exec-1] [traceId=4bf92f3577b34da6a3ce929d0e0e4736] [corrId=hirr-k1a9bc2-38d01] com.hyrrapp.modules.job.service.impl.JobServiceImpl - Successfully published job posting id=1001 for companyId=50
```

### 2.2 Production & Staging Profiles (`prod`, `staging`)
Single-line, structured JSON format optimized for log forwarders (Fluent Bit, Vector, Promtail/Loki, Datadog):
```json
{
  "timestamp": "2026-10-25T20:30:15.123+00:00",
  "level": "INFO",
  "service": "hyrrapp-backend",
  "thread": "http-nio-8080-exec-1",
  "logger": "com.hyrrapp.modules.job.service.impl.JobServiceImpl",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "spanId": "00f067aa0ba902b7",
  "correlationId": "hirr-k1a9bc2-38d01",
  "tenantId": "50",
  "clientIp": "192.168.1.100",
  "message": "Successfully published job posting id=1001 for companyId=50",
  "exception": ""
}
```

---

## 3. Request Correlation & Context Invariants

1. **Correlation Header Standard**:
   - `X-Correlation-ID`: Incoming client correlation identifier.
   - `X-Request-ID`: Generated server-side request identifier.
   - `traceparent`: W3C distributed trace context header (`00-<trace-id>-<span-id>-<flags>`).
2. **Sanitization Against Log Injection**:
   - [CorrelationContext.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/CorrelationContext.java) inspects all incoming correlation IDs. Any carriage return (`\r`) or line feed (`\n`) characters are stripped to prevent CRLF log-splitting attacks.
3. **Guaranteed MDC Cleanup**:
   - [CorrelationFilter.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/CorrelationFilter.java) populates MDC attributes in `doFilterInternal()` and invokes `MDC.clear()` inside a mandatory `finally` block, guaranteeing zero context leakage across reused thread pool workers.

---

## 4. Log Levels & Operational Semantics

| Level | Semantic Usage | Production Default Action |
|---|---|---|
| **TRACE** | Verbose byte-level or query-level diagnostics. | Disabled in production. Activated only during targeted incident isolation. |
| **DEBUG** | Detailed system flow, cache hits/misses, parameter valuations. | Disabled by default. Enabled on specific packages during staging tests. |
| **INFO** | Normal business operations (e.g., job published, user registered, payment verified). | Enabled globally. Primary diagnostic baseline. |
| **WARN** | Recoverable operational deviations (e.g., rate limit reached, Redis fallback activated, retry triggered). | Enabled globally. Monitored for trend regressions. |
| **ERROR** | Unhandled exceptions, downstream network timeouts, transaction rollback failures. | Enabled globally. Triggers SRE alerts. |

---

## 5. Sensitive Data Redaction & Masking Rules

[SensitiveDataRedactor.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java) automatically redacts the following patterns:

| Sensitive Category | Redaction Regex Pattern | Replacement Output |
|---|---|---|
| **Passwords** | `(?i)("?(?:password\|pass\|newPassword)"?\s*[:=]\s*")([^"]+)(")` | `"password": "[REDACTED]"` |
| **Bearer Tokens / JWT** | `Bearer\s+[A-Za-z0-9-_=]+\.[A-Za-z0-9-_=]+\.?...` | `Bearer [REDACTED]` |
| **API Keys & Secrets** | `(?i)("?(?:refreshToken\|apiKey\|secret)"?\s*[:=]\s*")([^"]+)(")` | `"apiKey": "[REDACTED]"` |
| **Credit Card Numbers** | Visa, Mastercard, Amex, Discover 13–19 digits | `[REDACTED]` |
| **CVV / CVC** | `(?i)("?(?:cvv\|cvc)"?\s*[:=]\s*"?)([0-9]{3,4})("?)` | `"cvv": "[REDACTED]"` |
| **Email Addresses** | Masked for audit logs | `john.doe@corp.com` -> `j***@corp.com` |
| **Internal SQL Exceptions** | Strip HikariCP, PostgreSQL, and Hibernate internals | `"A database operation failed while processing the request"` |

---

## 6. Audit Logs vs. Diagnostic Logs Separation

* **Diagnostic Logs**: Streamed to container `stdout` in JSON format, ingested by log forwarders into transient log storage (retention: 14 to 30 days).
* **Compliance Audit Logs**: Stored in PostgreSQL `super_admin_audit_logs` and replicated to cold WORM storage (retention: 7 years) for regulatory compliance. Diagnostic log failures must never drop audit records.
