# HirrApp Module 34 — Structured Logging and Sensitive Data Redaction

## 1. Overview

HirrApp enforces a strict JSON-structured logging policy coupled with multi-layered, automated sensitive data redaction to ensure compliance with SOC 2, ISO 27001, GDPR, and CCPA standards. Telemetry logs must provide exhaustive diagnostic detail for incident triage without exposing authentication credentials, tokens, or personal identifiers.

---

## 2. Structured Log Format

In production and staging environments, HirrApp configures `logback-spring.xml` with JSON layout. Every log record contains standard contextual metadata:

```json
{
  "timestamp": "2026-10-31T13:45:12.823Z",
  "level": "INFO",
  "thread": "http-nio-8080-exec-4",
  "logger": "com.hyrrapp.modules.jobs.controller.JobController",
  "message": "Job publication request processed successfully for company [COMP-810]",
  "context": {
    "requestId": "REQ-7b8192a0",
    "correlationId": "CORR-992384a1",
    "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
    "spanId": "00f067aa0ba902b7",
    "userId": "1042",
    "tenantId": "COMP-810",
    "clientIp": "198.51.100.4"
  }
}
```

---

## 3. Sensitive Data Redaction Policy

### 3.1 Redaction Implementation
Sanitization is enforced at two distinct boundaries:
1. **Log Interception Layer**: `SensitiveDataRedactor` scans log messages, HTTP payloads, and exception stack traces before serialization.
2. **Span Tag Sanitizer**: `DefaultTracer` strips and sanitizes any attribute keys or values matching forbidden tokens (`password`, `secret`, `authorization`, `cookie`, `cvv`).

### 3.2 Target Patterns and Replacement Rules

| Category | Detection Regex Pattern | Replacement Rule |
| :--- | :--- | :--- |
| **Passwords** | `(?i)(\"?(?:password\|pass\|newPassword\|confirmPassword)\"?\s*[:=]\s*\")([^\"]+)(\")` | `"[REDACTED]"` |
| **Bearer Tokens & JWTs** | `Bearer\s+[A-Za-z0-9-_=]+\.[A-Za-z0-9-_=]+\.?.*` | `Bearer [REDACTED]` |
| **API Keys & Secrets** | `(?i)(\"?(?:apiKey\|secret\|privateKey\|internalServiceKey)\"?\s*[:=]\s*\")([^\"]+)(\")` | `"[REDACTED]"` |
| **One-Time Passwords (OTPs)** | `(?i)(\"?(?:otp\|verificationCode\|securityCode)\"?\s*[:=]\s*\")([^\"]+)(\")` | `"[REDACTED]"` |
| **Payment Card Numbers** | Luhn-matched Visa, Mastercard, Amex, Discover regex | `[REDACTED]` |
| **Card Verification Values (CVV)**| `(?i)(\"?(?:cvv\|cvc\|cardVerificationValue)\"?\s*[:=]\s*\"?)([0-9]{3,4})(\"?)` | `"[REDACTED]"` |
| **Email Addresses (PII)** | `([a-zA-Z0-9_.+-])[a-zA-Z0-9_.+-]*@([a-zA-Z0-9-]+\.[a-zA-Z0-9-.]+)` | Masked local part: `j***@company.com` |

---

## 4. Verification and Diagnostic Sandbox

Super Administrators can test string sanitization in real time through the Observability Console (`/app/superadmin/observability/`) or via REST:
```http
POST /api/v1/observability/redaction/test
Content-Type: application/json

{
  "text": "Payload contains password=SecretPassword123! and otp=994821"
}
```

**Response:**
```json
{
  "success": true,
  "data": {
    "original": "Payload contains password=SecretPassword123! and otp=994821",
    "redacted": "Payload contains password=[REDACTED] and otp=[REDACTED]",
    "redactionDetected": true
  }
}
```

