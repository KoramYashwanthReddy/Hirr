# Module 34: Notification Structured Logging Standard & Privacy Specification

## 1. Structured Logging Schema

The notification microservices architecture mandates consistent, machine-parseable, structured logging across all environments.

### Logback Configuration (`logback-spring.xml`)

1. **Development & Test Environments (`dev,default,test`)**:
   Human-readable ANSI-highlighted console logs displaying thread, severity, logger name, and MDC correlation identifiers:
   ```
   %d{yyyy-MM-dd HH:mm:ss.SSS} %highlight(%-5level) [%thread] [%cyan(traceId=%X{traceId:-})] [%magenta(corrId=%X{correlationId:-})] [%yellow(tenantId=%X{tenantId:-})] %logger{36} - %msg%n
   ```

2. **Staging & Production Environments (`prod,staging`)**:
   Structured JSON logs directly ingestible by log forwarders (FluentBit, Vector, Filebeat) into Elasticsearch, OpenSearch, or Grafana Loki:
   ```json
   {
     "timestamp": "2026-10-31T23:45:00.123+05:30",
     "level": "INFO",
     "service": "hyrrapp-notification-service",
     "thread": "http-nio-8082-exec-1",
     "logger": "com.hyrrapp.notification.service.NotificationServiceImpl",
     "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
     "spanId": "00f067aa0ba902b7",
     "correlationId": "req-98214-abc",
     "tenantId": "1001",
     "clientIp": "192.168.1.10",
     "message": "Notification ID 402 created for user ID 892 via Decision Engine",
     "exception": ""
   }
   ```

---

## 2. Standardized Log Levels & Usage Criteria

| Level | Severity Criteria | Typical Operational Event |
|---|---|---|
| `ERROR` | Unrecoverable failures, unexpected exceptions, persistent external provider outages, or fatal transaction rollbacks requiring immediate triage. | Downstream email provider returning 500 across all retries, unhandled SQL exceptions. |
| `WARN` | Recoverable or degradable issues, circuit breaker transitions, rate limit exhaustion, quiet-hours defers, or validation drops. | Email delivery failed on primary provider and failed over to secondary; quiet-hours deferral. |
| `INFO` | Milestone business events and operational state changes. Keep volume bounded. | Notification accepted, dispatched, or successfully delivered; rule updated (`version++`). |
| `DEBUG` | Granular internal execution details for controlled diagnosis in staging or development. | Decision engine rule matching steps, condition AST branch evaluation. |
| `TRACE` | Verbose low-level wire diagnostics and byte buffers. Disabled by default in production. | Raw Redis ping roundtrips, internal header maps. |

---

## 3. Sensitive Data Redaction Guardrails (`SensitiveDataRedactor`)

To strictly protect personal identifiable information (PII) and security credentials, `SensitiveDataRedactor` applies regex patterns before writing to logs:

1. **Passwords & Secrets**:
   - `password`, `pass`, `clientSecret`, `newPassword`: replaced with `[REDACTED]`.
2. **Authentication & Authorization Tokens**:
   - `Bearer eyJ...`: replaced with `Bearer [REDACTED]`.
   - `refreshToken`, `token`, `apiKey`, `internalServiceKey`: replaced with `[REDACTED]`.
3. **Multi-Factor & One-Time Passwords**:
   - `otp`, `verificationCode`, `securityCode`: replaced with `[REDACTED]`.
4. **Financial & Payment Data**:
   - 13-19 digit credit card numbers (Visa, Mastercard, Amex, Discover): replaced with `[REDACTED]`.
   - `cvv`, `cvc`, `cardVerificationValue`: replaced with `[REDACTED]`.
5. **Recipient Email Masking**:
   - `alice.smith@example.com` masked to `a***@example.com`.
6. **Exception Message Sanitization**:
   - Strips raw PostgreSQL JDBC internal hostnames, credentials, and SQL syntax fragments, replacing with safe generalized errors: `"A database operation failed while processing the request"`.

