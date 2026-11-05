# MODULE 05: LOGGING AND REQUEST CORRELATION STANDARDS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Request Correlation Tracking

To ensure distributed observability across Edge Gateway, Monolith, and Search microservice, every search request is tracked via correlation headers:

1. **`X-Correlation-ID`**: Propagated from frontend `api-client.js` or generated at Edge Gateway.
2. **W3C `traceparent`**: Formatted as `00-{trace_id}-{span_id}-{trace_flags}` per W3C Trace Context recommendation.
3. **MDC Ingestion**: Captured at servlet entry and stored in SLF4J `MDC`:
   ```java
   MDC.put("correlationId", correlationId);
   MDC.put("traceId", traceContext.getTraceId());
   ```

---

## 2. Safe Diagnostic Logging Rules

| Data Classification | Logging Policy | Example / Enforcement |
| :--- | :--- | :--- |
| **Passwords & Secrets** | **STRICTLY PROHIBITED** | Filtered by logger sanitizers |
| **JWT Tokens** | **STRICTLY PROHIBITED** | Never log raw Authorization headers |
| **PII (Emails, Phone numbers)** | **REDACTED / MASKED** | Log only anonymized user IDs (`userId=101`) |
| **Search Queries** | **SANITIZED INFO** | Log search term and domain (`q="java" domain=JOBS hits=42`) |
| **Execution Latency** | **METRICS LOGGED** | Log query elapsed time (`searchTimeMs=12`) |
| **Stack Traces** | **LOGGED AT WARN/ERROR ONLY** | Logged internally to file; NEVER sent to client |

---

## 3. Log Format Standard (Structured Key-Value)

```text
2026-11-01T20:30:44.120 [http-nio-8088-exec-2] INFO  c.h.s.s.SearchServiceImpl [corrId=hirr-k9x2-12a8z traceId=4bf92f3577b34da6 userId=101] - Search executed: query="senior engineer" domain=JOBS results=15 latency=8ms
```

