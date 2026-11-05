# INTERNAL SERVICE CREDENTIAL MANAGEMENT

**Document Version:** 1.0.0  
**Effective Date:** 2026-10-24  
**Applies To:** Secret Storage, Startup Validation, Rotation, and Emergency Revocation  

---

## 1. Secret Configuration & Startup Validation

Internal service authentication relies on externalized secrets adhering to Module 07 standards.

### 1.1 Property Binding
All services bind internal authentication keys via Spring Boot configuration properties:
```yaml
hyrrapp:
  services:
    local-service-name: ${SPRING_APPLICATION_NAME:hirrapp-monolith}
    internal-service-key: ${INTERNAL_SERVICE_KEY:internal-service-secret-key-min-32-chars-long}
```

### 1.2 Fail-Fast Startup Validation
[`InternalServiceProperties.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalServiceProperties.java) executes `@PostConstruct validateConfiguration()` at startup:
- Key MUST be present and non-blank.
- Key length MUST be >= 16 characters (recommended 32+ characters for HMAC-SHA256).
- If validation fails, application startup terminates immediately, preventing an unauthenticated or insecure service from starting.

---

## 2. Prohibition on Hardcoded Secrets & Logging

1. **Source Code Hygiene:** No production keys are committed to Git repositories.
2. **Log Redaction:** All logs pass through [`SensitiveDataRedactor.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java), which automatically masks `internalServiceKey`, tokens, and credentials with `[REDACTED]`.
3. **URL Protection:** Secrets and credentials are NEVER passed in URL paths or query parameters.

---

## 3. Credential Rotation Procedure

To rotate the `INTERNAL_SERVICE_KEY` across zero-downtime environments:
1. **Dual-Key Verification Window (Planned for mTLS/Asymmetric Phase):**
   - Receivers support primary and secondary keys during active cutover.
2. **Current Procedure:**
   - Step 1: Update secret in central secrets manager (AWS Secrets Manager / Vault / Kubernetes Secret).
   - Step 2: Perform rolling restart of downstream receiving services (`billing`, `notification`).
   - Step 3: Perform rolling restart of calling services (`gateway`, `monolith`, `workers`).
   - Step 4: Verify zero authentication failures via `InternalCommunicationMetrics`.

---

## 4. Emergency Revocation

If an internal service key is suspected to be compromised:
1. Immediately generate a new cryptographic secret (>= 256 bits of entropy):
   ```bash
   openssl rand -hex 32
   ```
2. Inject the new secret into the deployment environment via `INTERNAL_SERVICE_KEY`.
3. Trigger a synchronized rolling restart of all service deployments.
4. Old signatures will immediately fail verification, isolating any compromised party.
