# HirrApp Unified Search Platform (HUSP) — Module 44
## Logging, Audit Trail, and Error Privacy Review

### 1. Log and Error Privacy Mandate
System logs and API error responses are common vectors for inadvertent credential, PII, and infrastructure leakage. In enterprise recruitment search platforms, raw user queries may contain personal identifiers (emails, phone numbers, SSNs), while database exceptions may leak table structures, internal SQL queries, or server hostnames.

Module 44 enforces strict log sanitization, error response abstraction, and privacy-safe audit trails.

---

### 2. Privacy Masking Implementation (`SearchPrivacySanitizer`)
The `SearchPrivacySanitizer` provides high-performance regex replacement patterns targeting sensitive tokens:

```java
public static String maskSensitiveText(String text) {
    if (text == null || text.isBlank()) {
        return text;
    }
    String sanitized = text;
    sanitized = BEARER_PATTERN.matcher(sanitized).replaceAll("Bearer [REDACTED_TOKEN]");
    sanitized = SSN_PATTERN.matcher(sanitized).replaceAll("[REDACTED_SSN]");
    sanitized = EMAIL_PATTERN.matcher(sanitized).replaceAll("[REDACTED_EMAIL]");
    sanitized = PHONE_PATTERN.matcher(sanitized).replaceAll("[REDACTED_PHONE]");
    sanitized = SECRET_KEY_PATTERN.matcher(sanitized).replaceAll("$1=[REDACTED_SECRET]");
    return sanitized;
}
```

#### Masking Verification Results:
| Raw Input | Sanitized Output | Status |
| :--- | :--- | :---: |
| `alice.candidate@hyrrapp.com` | `[REDACTED_EMAIL]` | **MASKED** |
| `+1-555-123-4567` | `[REDACTED_PHONE]` | **MASKED** |
| `(555) 234-5678` | `[REDACTED_PHONE]` | **MASKED** |
| `123-45-6789` (US SSN) | `[REDACTED_SSN]` | **MASKED** |
| `Bearer eyJhbGciOiJIUzI1...` | `Bearer [REDACTED_TOKEN]` | **MASKED** |
| `password=SuperSecret123!` | `password=[REDACTED_SECRET]` | **MASKED** |
| `apiKey=abcdef123456` | `apiKey=[REDACTED_SECRET]` | **MASKED** |
| `Principal Java Engineer AWS` | `Principal Java Engineer AWS` | **INTACT** |

---

### 3. Ingestion and Inbox Privacy Sanitization
In `SearchIngestionWorker`:
```java
private void recordInboxEvent(String eventId, String aggregateType, String aggregateId, String payload, String status) {
    String safePayload = SearchPrivacySanitizer.maskSensitiveText(payload);
    SearchInboxEvent inboxEvent = SearchInboxEvent.builder()
            .id(eventId)
            .eventType(aggregateType)
            .aggregateId(aggregateId)
            .payload(safePayload != null && safePayload.length() > 2000 ? safePayload.substring(0, 2000) : safePayload)
            .processedAt(LocalDateTime.now())
            .status(status)
            .build();
    inboxEventRepository.save(inboxEvent);
}
```
All event payloads stored in `search_inbox_events` are automatically scrubbed of raw PII, credentials, and sensitive parameters.

---

### 4. Client Error Sanitization (`SearchExceptionHandler`)
Client error responses are handled centrally by `SearchExceptionHandler` to ensure no internal technical details leak:
- **400 Bad Request (`SearchRequestValidationException`)**: Returns canonical field error map with safe messages (e.g., `"Query length exceeds maximum allowed length"`).
- **403 Forbidden (`AccessDeniedException`)**: Returns `"Access denied: insufficient permissions to access search domain"`, never revealing internal permission names or cluster configuration.
- **404 Not Found (`ResourceNotFoundException`)**: Returns clean entity not found message.
- **500 Internal Server Error (`Exception.class`)**: Returns generic message `"An unexpected error occurred while processing the search request"`. Stack traces and SQL queries are logged internally at ERROR level with correlation IDs, but are NEVER exposed in the JSON response payload.

