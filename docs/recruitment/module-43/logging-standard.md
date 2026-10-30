# HirrApp Module 43: Structured Logging & Log Redaction Standard

## 1. Structured Logging Architecture

HirrApp standardizes logging across all recruitment workflows using SLF4J, Logback, and Mapped Diagnostic Context (MDC).

### Log Formatting Strategy by Environment
1. **Development / Test Profile (`dev`, `test`, `default`):**
   - Human-readable colored console layout:
     ```text
     %d{yyyy-MM-dd HH:mm:ss.SSS} %highlight(%-5level) [%thread] [%cyan(traceId=%X{traceId:-})] [%magenta(corrId=%X{correlationId:-})] %logger{36} - %msg%n
     ```
2. **Production / Staging Profile (`prod`, `staging`):**
   - High-throughput structured JSON output formatted for aggregation systems (Elasticsearch, Loki, CloudWatch):
     ```json
     {
       "timestamp": "2026-10-29T19:55:00.123+05:30",
       "level": "INFO",
       "service": "hyrrapp-backend",
       "thread": "http-nio-8080-exec-1",
       "logger": "c.h.m.r.o.RecruitmentOperationalLogger",
       "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
       "spanId": "00f067aa0ba902b7",
       "correlationId": "c5a782b1-6b83-4a0d-9b19-f9c34a2e5891",
       "tenantId": "42",
       "clientIp": "192.168.1.100",
       "message": "[RECRUITMENT-OP] operation=STAGE_TRANSITION | status=SUCCESS | latency=42ms | companyId=42 | jobId=10 | appId=361 | detail=Advanced from APPLIED to SCREENING",
       "exception": ""
     }
     ```

---

## 2. Standard Mapped Diagnostic Context (MDC) Keys

Every incoming HTTP request and asynchronous task is populated with MDC contextual tokens via `CorrelationFilter` and `MdcTaskDecorator`:

| MDC Key | Header / Source | Description | Example Value |
|---|---|---|---|
| `traceId` | `traceparent` (W3C) | Distributed trace identifier | `4bf92f3577b34da6a3ce929d0e0e4736` |
| `spanId` | `traceparent` (W3C) | Current execution span identifier | `00f067aa0ba902b7` |
| `correlationId` | `X-Correlation-ID` / `X-Request-ID` | Business correlation tracking ID | `c5a782b1-6b83-4a0d-9b19-f9c34a2e5891` |
| `tenantId` | `TenantContext` | Authenticated tenant / company ID | `42` |
| `clientIp` | `X-Forwarded-For` / remote addr | Sanitized client IP address | `192.168.1.100` |

---

## 3. Recruitment Operational Log Standard

All recruitment domain state mutations emit structured operational logs via `RecruitmentOperationalLogger` with the standard header:
`[RECRUITMENT-OP] operation={OP} | status={STATUS} | latency={MS}ms | companyId={CID} | jobId={JID} | appId={AID} | detail={DETAIL}`

### Status Codes
- `SUCCESS`: Normal execution of state mutation or query.
- `CONFLICT`: Version mismatch, optimistic lock collision, or concurrent update collision.
- `VALIDATION_FAILED`: Business rule violation, missing required input, or closed job.
- `ERROR`: System or database unexpected exception.

---

## 4. Sensitive Data Redaction Rules (`SensitiveDataRedactor`)

To comply with enterprise GDPR, SOC2, and data privacy regulations, log messages automatically redact:
1. **Passwords & Secrets:** Any fields matching `password`, `pass`, `clientSecret`, `privateKey`.
2. **Tokens:** JWTs (`Bearer eyJ...`), API keys, session tokens, refresh tokens.
3. **One-Time Passwords:** Verification codes, OTP digits (`"otp": "[REDACTED]"`).
4. **Payment Cards:** 13–19 digit credit card numbers and CVV codes.
5. **PII Contact Details:** Candidate email addresses and personal phone numbers in unstructured log strings.

---

## 5. Log Retention & Volume Control

- Log levels in production: `com.hyrrapp: INFO`, `org.springframework: WARN`, `org.hibernate: WARN`, `io.lettuce: WARN`.
- Retain operational logs for 30 days in hot storage; archive compressed audit logs for 1 year in cold storage.
- SQL parameter binding logs (`org.hibernate.type.descriptor.sql: TRACE`) are **strictly prohibited** in production to prevent candidate resume and PII leaks.

