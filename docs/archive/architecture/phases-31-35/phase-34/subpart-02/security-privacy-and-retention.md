# HirrApp Module 34 — Security, Privacy, and Telemetry Retention Policy

## 1. Compliance Mandates

HirrApp processes sensitive recruitment, enterprise billing, applicant personally identifiable information (PII), and proprietary hiring score matrices. The observability architecture enforces strict privacy, data minimization, access control, and data retention policies compliant with GDPR (Articles 5, 25, 32), CCPA, SOC 2 Type II, and PCI-DSS (Requirement 3.4).

---

## 2. Sensitive Data Redaction & Guardrails

### 2.1 Automatic Field Interception
`SensitiveDataRedactor` performs pre-serialization sanitization across all structured log lines and distributed trace span attributes:
- **Zero-Secret Guarantee**: Passwords, client secrets, API tokens, JWT signatures, session cookies, and OTPs are stripped and replaced with `[REDACTED]`.
- **Payment Card Data Protection**: PAN numbers (Visa, Mastercard, Amex, Discover) and 3-4 digit CVVs are masked immediately. Unencrypted card numbers are never stored in log files, database tables, or APM collectors.
- **Candidate PII Anonymization**: Candidate email addresses are masked as `c***@domain.com` in diagnostic logs. Resumes and candidate notes are never serialized into span attributes.

### 2.2 Access Control & Privilege Separation
1. **Actuator Exposure**: Endpoints `/actuator/metrics`, `/actuator/prometheus`, and `/actuator/health` details are restricted to `ADMIN` and `SUPER_ADMIN` roles. Unauthenticated callers receive only basic liveness/readiness indicators without internal infrastructure topology.
2. **Observability REST API**: `/api/v1/observability/**` requires administrative JWT credentials (`ROLE_SUPER_ADMIN` or `ROLE_ADMIN`).
3. **Auditability**: Administrative access to the Observability Console and test redaction utilities are logged to the platform security audit trail.

---

## 3. Telemetry Retention & Storage Policies

| Telemetry Type | Hot Storage (Active Query) | Warm / Cold Storage | Purge Schedule | Storage Engine |
| :--- | :--- | :--- | :--- | :--- |
| **In-Memory Spans** | 5,000 Spans (Circular Ring Buffer) | None | Evicted in FIFO order | `InMemorySpanExporter` |
| **Distributed Traces (OTLP)**| 7 Days | 30 Days (Compressed) | 30-Day TTL Hard Delete | Grafana Tempo / S3 / GCS |
| **Application JSON Logs** | 14 Days | 90 Days | 90-Day TTL Hard Delete | Grafana Loki / CloudWatch |
| **Prometheus Metrics** | 30 Days (15s scrape interval) | 1 Year (Downsampled 5m) | 1-Year Roll-off | VictoriaMetrics / Prometheus |
| **Alert History Records** | 500 Events | 180 Days | 180-Day TTL Hard Delete | PostgreSQL / In-Memory Deque |

