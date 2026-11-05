# Module 35 — Administrative Audit Trail Architecture

## 1. Overview
Auditability is mandatory for enterprise SaaS compliance (SOC 2, ISO 27001, GDPR, and HIPAA compliance baselines). Module 35 guarantees that every privileged action—incident lifecycle modifications, configuration proposals, approvals, rollbacks, and emergency kill-switch toggles—is recorded immutably in the administrative audit log.

---

## 2. Audit Event Schema & Storage
All administrative mutations invoke `SuperAdminAuditLogService.logAction(...)` storing structured records in `super_admin_audit_logs`:
- **`actorEmail`**: Authenticated email of the operator initiating the action.
- **`action`**: High-cardinality action identifier (e.g., `INCIDENT_DECLARED`, `INCIDENT_STATUS_CHANGE`, `CONFIGURATION_PROPOSAL`, `CONFIGURATION_APPROVED`, `CONFIGURATION_ROLLBACK`, `EMERGENCY_CONTROL_TOGGLE`).
- **`category`**: Operational category (`SECURITY_INCIDENT`, `CONFIGURATION_GOVERNANCE`, `EMERGENCY_OPERATIONS`).
- **`severity`**: Audit severity level (`CRITICAL`, `HIGH`, `MEDIUM`, `LOW`, `INFO`).
- **`outcome`**: `SUCCESS` or `FAILURE` (capturing failed authorization or validation attempts).
- **`sanitizedMetadata`**: Redacted JSON metadata payload detailing resource identifiers, change deltas, and justification.

---

## 3. Sensitive Data Redaction Pipeline
Module 35 integrates `SensitiveDataRedactor` before persisting any operational log, timeline note, or configuration delta:
```java
String safeTitle = SensitiveDataRedactor.redact(request.getTitle());
String safeDesc = SensitiveDataRedactor.redact(request.getDescription());
String safeReason = SensitiveDataRedactor.redact(request.getReason());
```

### Redaction Rules:
- **Authorization Tokens**: JWTs (`ey...`), Bearer headers, refresh tokens, and basic auth credentials are masked to `[REDACTED_TOKEN]`.
- **Secrets & Passwords**: Values associated with `password=`, `secret=`, `apiKey=`, or `privateKey` are masked to `[REDACTED_SECRET]`.
- **Candidate PII**: Social security numbers, national IDs, and unmasked credit cards are strictly purged.

