# Module 33 — Data Classification and Minimization

## 1. Principles of Data Minimization
Under GDPR Article 5(1)(c) and CCPA § 1798.100, personal data processed within audit records must be adequate, relevant, and limited to what is strictly necessary in relation to the purposes for which they are processed.

---

## 2. Automated Sanitization and Redaction Engine

When recruitment events or metadata dictionaries are serialized into `recruitment_audit_logs.sanitized_metadata`, the engine inspects all key-value entries:

```java
private static final Set<String> SENSITIVE_KEYS = Set.of(
    "password", "secret", "token", "accesstoken", "refreshtoken",
    "authorization", "apikey", "credential", "creditcard", "cvv", "ssn"
);
```

### Invariant Redaction Rules:
1. **Credentials & Keys:** Any dictionary key matching or containing sensitive keywords has its value replaced with `"[REDACTED]"`.
2. **Payload Size Guard:** Metadata JSON is serialized into structured JSON with non-null entries and stored in `TEXT` column format.
3. **Immutability Protection:** All fields in `RecruitmentAuditLog` are marked `@Column(updatable = false)`. No update methods exist in the service, repository, or controller layer.

---

## 3. Data Classification Enforcement

```mermaid
flowchart TD
    Inbound["Event Payload"] --> Check{"Key Inspection"}
    Check -- "Matches SENSITIVE_KEYS" --> Redact["Value = '[REDACTED]'"]
    Check -- "Non-sensitive" --> Keep["Retain Value"]
    Redact --> JSON["Serialize sanitized_metadata"]
    Keep --> JSON
    JSON --> Persist["Append to recruitment_audit_logs (updatable=false)"]
```

