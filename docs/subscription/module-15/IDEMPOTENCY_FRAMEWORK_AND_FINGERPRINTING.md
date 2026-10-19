# IDEMPOTENCY FRAMEWORK & REQUEST FINGERPRINTING

---

## 1. Request Fingerprinting Architecture

When a client submits an idempotency key with a payload, the system must verify that any retry with the same key matches the exact business intent of the original request. Altering sensitive parameters (amount, planId, billingCycle, currency) while keeping the same key indicates payload tampering or client-side key collision.

### Canonicalization Algorithm

1. **JSON Object Traversal**: The input payload (DTO or map) is converted into a Jackson `JsonNode`.
2. **Recursive Key Sorting**: For every `ObjectNode`, field keys are sorted lexicographically (`treeMap` equivalent), rendering the serialization independent of field order.
3. **Volatile Field Exclusion**: Volatile headers, timestamps, trace spans, request IDs, and nonces are excluded so legitimate retries compute identical hashes.
4. **SHA-256 Digest**: The canonical JSON string is hashed using `MessageDigest.getInstance("SHA-256")` and formatted as a 64-character lowercase hex string.

```java
// Example Fingerprint Computation
String canonicalJson = canonicalize(payloadNode);
String fingerprint = sha256Hex(canonicalJson);
```

---

## 2. Key Validation & Scoping Rules

### Validation Criteria (`IdempotencyKeyValidator`)
- **Null / Empty Check**: Key must be non-blank.
- **Length Constraint**: Length must be between `1` and `128` characters. Unbounded keys are rejected with HTTP 400.
- **Allowed Character Set**: Regex `^[a-zA-Z0-9_.:-]+$` allows alphanumeric characters, underscores, dots, colons, and hyphens. Spaces, control characters, or SQL injection vectors are rejected.

### Security Scoping
To prevent tenant cross-talk or IDOR vulnerabilities where Tenant B submits an idempotency key previously used by Tenant A:
- **Tenant Operations**: Scoped with `ACCOUNT:{billingAccountId}` or `USER:{userId}` resolved strictly from the authenticated Spring Security `SecurityContext`.
- **Global Webhooks**: Scoped with `GLOBAL:WEBHOOK` where event uniqueness is tied to provider event IDs.
- **System Tasks**: Scoped with `SYSTEM:{jobName}`.

---

## 3. Atomic Registration & Result Caching

The `IdempotencyService` registers each request atomically:

```java
public <T> T execute(String key, String scope, IdempotencyOperationType operationType,
                     Long billingAccountId, Object requestPayload, Class<T> responseClass,
                     Supplier<T> executionAction) {
    // 1. Validate key
    keyValidator.validate(key);
    
    // 2. Compute canonical fingerprint
    String fingerprint = fingerprintService.computeFingerprint(requestPayload);
    
    // 3. Atomically register or lookup existing record
    // If SUCCEEDED -> deserialize cached result and return immediately
    // If IN_PROGRESS -> throw IdempotencyInProgressException (409)
    // If Fingerprint mismatch -> throw IdempotencyConflictException (409)
    // If OUTCOME_UNKNOWN -> throw IdempotencyReconciliationRequiredException (409)
    // If lease expired -> reclaim lease and proceed
    
    // 4. Execute action, update record status to SUCCEEDED and store serialized response
}
```
