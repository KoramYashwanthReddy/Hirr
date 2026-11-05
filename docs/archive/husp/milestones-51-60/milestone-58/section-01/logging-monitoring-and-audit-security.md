# Logging, Monitoring, and Audit Security

## 1. Zero-Secrets & Zero-PII Policy in Observability
In modern distributed systems, logging frameworks and monitoring agents are prime vectors for unintended credential and personal data leakage. HUSP enforces strict observability invariants:
1. **Zero Secret Logging**: Database passwords, JWT bearer tokens, cloud API keys, and Kafka certificates must never appear in application logs or stack traces.
2. **Zero PII in High-Cardinality Metrics**: Micrometer tags must never record candidate names, email addresses, phone numbers, or free-form search query strings.
3. **Structured Audit Trail**: Administrative mutations (ranking changes, migration triggers, disaster recovery actions) generate structured audit entries with caller identity, timestamp, action type, and IP address.

## 2. Low-Cardinality Metric Tag Enforcement
Micrometer metrics in `SearchOperationMetrics` use strictly enumerated, low-cardinality tags:
* `domain`: `job`, `candidate`, `company`, `document`
* `status`: `success`, `error`, `unauthorized`, `fallback`
* `role_tier`: `public`, `recruiter`, `admin`
* `cache_tier`: `l1`, `l2`, `miss`

Unbounded strings such as raw queries, user IDs, or email addresses are strictly forbidden from metric dimensions, preventing both metric explosion (OOM in Prometheus) and privacy breaches.

## 3. Verification Evidence
* `SearchSecurityAuditAndComplianceTest.testZeroSecretsInTelemetryAndLogs` (`TC-58-11`):
  * Verified that generated audit records and telemetry outputs contain no instances of `password=`, `secret=`, `Bearer eyJ...`, `sk_live_`, or `aws_secret`.

