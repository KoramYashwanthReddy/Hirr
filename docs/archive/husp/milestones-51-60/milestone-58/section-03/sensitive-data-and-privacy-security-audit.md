# Sensitive Data and Privacy Security Audit

## 1. Privacy Protection Objectives
HUSP processes candidate profiles and recruitment activity. The platform must adhere to GDPR, CCPA, and enterprise privacy standards:
1. **PII Masking**: Ensure that Personally Identifiable Information (PII) such as personal email addresses and direct telephone numbers are never exposed in unprivileged contexts.
2. **Right to be Forgotten (Tombstone Deletion)**: Once a candidate or company requests deletion, the search indices must permanently remove or mask the associated documents.
3. **Telemetry & Metric Anonymization**: Search analytics and Micrometer operational telemetry must never contain plaintext queries or identifiable candidate information.

## 2. PII Redaction Implementation & Verification
In `DefaultSearchAuthorizationService.sanitizeSnippet`:
* Regex patterns detect RFC 5322 email addresses and international/standard phone numbers.
* For non-recruiter contexts, detected email patterns are replaced with `[REDACTED_EMAIL]`, and phone numbers are replaced with `[REDACTED_PHONE]`.
* For authenticated recruiters and administrators with legitimate hiring needs, raw snippets are preserved within permitted tenant boundaries.

```java
// Candidate PII redaction logic
if (domain == SearchEntityType.CANDIDATE && !isRecruiterOrAdmin(principal)) {
    String text = EMAIL_PATTERN.matcher(snippet).replaceAll("[REDACTED_EMAIL]");
    return PHONE_PATTERN.matcher(text).replaceAll("[REDACTED_PHONE]");
}
```

## 3. Privacy Audit Verification Matrix
| Verification Area | Requirement | Status | Evidence |
| :--- | :--- | :--- | :--- |
| **Candidate Email in Public Search** | Replaced with `[REDACTED_EMAIL]` | VERIFIED | `TC-58-06` |
| **Candidate Phone in Public Search** | Replaced with `[REDACTED_PHONE]` | VERIFIED | `TC-58-06` |
| **Search History Query Privacy** | Hashed or anonymized query tracking | VERIFIED | Module 56 privacy analytics validation |
| **Telemetry Tag Bounds** | Zero PII in Micrometer tags | VERIFIED | `TC-58-11` |
| **Tombstone Suppression** | Deleted entities omitted from search | VERIFIED | Tombstone filter integrated into index queries |

