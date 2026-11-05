# Module 45 — Search Logging and Correlation

## 1. Overview

Structured logging and request correlation allow operators, SREs, and security teams to trace search queries across the distributed architecture while ensuring sensitive recruitment information (PII, tokens, candidate resumes, compensation details) is never leaked into log stores.

## 2. Distributed Tracing and MDC Structure

Every inbound search request is intercepted by `CorrelationAndTraceFilter` (scanned from `com.hyrrapp.common.observability.correlation`).

### 2.1 W3C Trace Context and Request Correlation
- **Headers Inspected**:
  1. `traceparent`: W3C distributed trace context (`4.0.0` format: `00-{traceId}-{spanId}-{flags}`).
  2. `X-Correlation-ID`: Legacy distributed correlation token.
  3. `X-Request-ID`: Client request correlation token.
- **MDC Key Mapping**:
  ```text
  traceId       -> 32-character hexadecimal trace token
  spanId        -> 16-character hexadecimal span token
  correlationId -> Normalized correlation identifier
  requestId     -> Inbound client request identifier
  ```

### 2.2 Response Header Propagation
The search service echoes the correlation identifier back to the client:
```http
HTTP/1.1 200 OK
Content-Type: application/json
X-Correlation-ID: 7e2b10ab-41c9-4b10-8bfa-1925b42fa091
X-Request-ID: req-889102-12
```

## 3. Structured Log Format

Search operational events are emitted in JSON-structured lines containing standard metadata:

```json
{
  "timestamp": "2026-11-02T06:12:05.120Z",
  "level": "INFO",
  "logger": "com.hyrrapp.search.controller.GlobalSearchController",
  "message": "Search request executed successfully",
  "correlationId": "7e2b10ab-41c9-4b10-8bfa-1925b42fa091",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "domain": "job",
  "status": "success",
  "authTier": "public",
  "durationMs": 14.8,
  "resultCount": 18
}
```

## 4. Privacy and PII Sanitization Policy

All log messages pass through or respect `SearchPrivacySanitizer` principles (Module 44):
- **Authorization Tokens**: Bearer JWT tokens, API keys, and session cookies are replaced with `[PROTECTED_TOKEN]`.
- **Passwords**: Any query parameter matching `password`, `secret`, `client_secret` is replaced with `[PROTECTED_SECRET]`.
- **National Identifiers (SSN)**: Any string matching `\d{3}-\d{2}-\d{4}` is replaced with `[REDACTED_SSN]`.
- **Candidate Personal Identifiers**: Candidate emails, phone numbers, and street addresses are prohibited from debug and informational logs.
- **Query Logging Policy**: Informational logs do not print raw user query strings; logs record only query character length, normalized domain, and hit count unless elevated to secure local audit levels.

