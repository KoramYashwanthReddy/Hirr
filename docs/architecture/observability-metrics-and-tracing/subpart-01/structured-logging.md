# PHASE B — STRUCTURED LOGGING & DATA REDACTION

## 1. Overview & Principles

Structured logging in HirrApp provides machine-parseable, secure, and operationally informative diagnostic context across the entire distributed system.

All services follow consistent logging standards:
1. **Zero Secret Leakage:** Never log raw credentials, JWTs, refresh tokens, HMAC keys, credit card numbers, CVVs, or unmasked PII.
2. **Log Injection Prevention:** Sanitize all untrusted incoming headers and parameters before attaching to logging MDC or log statements.
3. **Bounded Cardinality Context:** MDC context attributes are kept to bounded operational identifiers (service name, correlation ID, trace ID, span ID, route template).
4. **Structured Request Completion:** Every completed HTTP request outputs a structured single-line completion record including method, normalized route template, status code, latency duration, correlation ID, and trace ID.

---

## 2. Standard Structured Log Fields

| Field Name | Source | Description | Example Value |
|---|---|---|---|
| `@timestamp` | Logback / Log4j2 | ISO-8601 UTC timestamp with millisecond precision | `2026-10-23T20:36:44.639Z` |
| `level` | Logger | Logging level: `INFO`, `WARN`, `ERROR`, `DEBUG` | `INFO` |
| `service` | Application Property | Name of the executing service (`spring.application.name`) | `hyrrapp-gateway` |
| `correlationId` | `X-Correlation-ID` | Global end-to-end trace identifier | `bc4c59d1-a0d0-46e2-997a-47ff974d1698` |
| `requestId` | `X-Request-ID` | Hop-specific HTTP request identifier | `req-8472-abcd` |
| `traceId` | W3C `traceparent` | 32-character hexadecimal trace identifier | `d773f97f9c247394830d88e7c3e1da0b` |
| `spanId` | W3C `traceparent` | 16-character hexadecimal span identifier | `a514e704c219bb8d` |
| `method` | HttpServletRequest | HTTP request method | `POST` |
| `uri` | HttpServletRequest | Normalized endpoint URI template | `/api/v1/jobs/{id}/apply` |
| `status` | HttpServletResponse | HTTP response status code | `200` |
| `durationMs` | StopWatch / NanoTime | Total processing duration in milliseconds | `42` |
| `message` | Logger statement | Human-readable log description | `HTTP POST /api/v1/jobs/{id}/apply -> 200 in 42ms` |

---

## 3. Sensitive Data Redaction Engine

The centralized [SensitiveDataRedactor.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java) utility guards all logging pipelines and error envelopes.

### Redaction Rules Matrix

| Target Pattern | Detection Mechanism | Unredacted Example | Redacted Result |
|---|---|---|---|
| **Passwords** (JSON / Query) | `PASSWORD_PATTERN` & `UNQUOTED_PARAM_PATTERN` | `{"password": "Secret123!"}` or `password=Secret123!` | `{"password": "[REDACTED]"}` or `password=[REDACTED]` |
| **Bearer Tokens / JWTs** | `JWT_BEARER_PATTERN` | `Bearer eyJhbGciOiJIUzI1NiIsIn...` | `Bearer [REDACTED]` |
| **API Keys / HMAC Secrets** | `TOKEN_PATTERN` & `UNQUOTED_PARAM_PATTERN` | `apiKey="hyrr_sec_999888"` or `internalServiceKey=sec_123` | `apiKey="[REDACTED]"` or `internalServiceKey=[REDACTED]` |
| **OTP / Verification Codes** | `OTP_PATTERN` & `UNQUOTED_PARAM_PATTERN` | `{"otp": "481920"}` or `otp=481920` | `{"otp": "[REDACTED]"}` or `otp=[REDACTED]` |
| **Credit Card Numbers** | `CREDIT_CARD_PATTERN` (Luhn-compatible regex) | `card=4111222233334444` | `card=[REDACTED]` |
| **CVV / CVC Security Codes** | `CVV_PATTERN` | `cvv=987` or `{"cvv": "987"}` | `cvv=[REDACTED]` or `{"cvv": "[REDACTED]"}` |
| **Email Addresses (PII)** | `EMAIL_PATTERN` | `alice.recruiter@company.com` | `a***@company.com` |
| **Database Connection URLs** | `sanitizeExceptionMessage(...)` | `Connection to jdbc:postgresql://db:5432/hyrrapp?user=admin&password=sec` | `A database operation failed while processing the request` |

---

## 4. Log Injection Mitigation

Untrusted user input in request headers (such as `X-Correlation-ID` or `User-Agent`) can be leveraged for log forging (CRLF injection) or script injection:

```java
// Sanitization in CorrelationFilter and CorrelationAndTraceFilter:
String rawCorrelationId = request.getHeader(CorrelationContext.HEADER_CORRELATION_ID);
if (rawCorrelationId != null && !rawCorrelationId.isBlank()) {
    String sanitized = rawCorrelationId.trim().replaceAll("[\\r\\n]", "");
    if (sanitized.length() > 64 || !sanitized.matches("^[a-zA-Z0-9_\\-]+$")) {
        sanitized = UUID.randomUUID().toString(); // Discard malicious header and replace with safe UUID
    }
    CorrelationContext.setCorrelationId(sanitized);
}
```

This prevents malicious actors from splitting log lines or injecting counterfeit audit records into log forwarders (FluentBit / Logstash / CloudWatch).

---

## 5. Asynchronous Context Propagation

When executing background threads or reactive tasks, standard Java `ThreadLocal` context does not inherit parent thread context by default. 

HirrApp solves this via [MdcTaskDecorator.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/async/MdcTaskDecorator.java):
```java
public class MdcTaskDecorator implements TaskDecorator {
    @Override
    public Runnable decorate(Runnable runnable) {
        Map<String, String> contextMap = MDC.getCopyOfContextMap();
        String correlationId = CorrelationContext.getCorrelationId().orElse(null);
        String traceId = CorrelationContext.getTraceId().orElse(null);

        return () -> {
            try {
                if (contextMap != null) MDC.setContextMap(contextMap);
                if (correlationId != null) CorrelationContext.setCorrelationId(correlationId);
                runnable.run();
            } finally {
                MDC.clear();
                CorrelationContext.clear();
            }
        };
    }
}
```
This guarantees that worker threads inherit correlation attributes without cross-thread contamination or memory leaks in thread pools.
