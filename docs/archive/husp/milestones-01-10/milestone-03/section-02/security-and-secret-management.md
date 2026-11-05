# MODULE 03: SECURITY AND SECRET MANAGEMENT POLICY

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Security Architecture & Threat Model

The Hirr Unified Search Platform exposes search query capabilities across sensitive recruitment domains (jobs, salaries, applicant profiles, and company hiring metrics). Strict defense-in-depth security policies govern the search infrastructure:

1. **Edge Perimeter Validation**: Direct external ingress to the Search Service (port 8088) is blocked in production. All incoming web queries must traverse the `hyrrapp-gateway` (port 8080).
2. **Dual-Layer Authentication**:
   - **User JWT Bearer Authentication**: Validated via `SearchJwtAuthenticationFilter` using HMAC-SHA256 signatures to extract user identities, roles, and company affiliations.
   - **Internal Service Authentication**: Inter-service communication from the Edge Gateway or Core Monolith requires the HTTP header `X-Internal-Service-Key` validated via `InternalSearchAuthFilter`.
3. **Loopback & VPC Network Isolation**:
   - All Docker Compose ports published on host interfaces bind strictly to `127.0.0.1`.
   - OpenSearch, PostgreSQL, Redis, and Kafka do not expose unauthenticated public interfaces.

---

## 2. Secret Management Protocols

| Secret Classification | Example Keys | Ingestion Mechanism | Redaction / Masking Rule |
| :--- | :--- | :--- | :--- |
| **Cluster Passwords** | `OPENSEARCH_PASSWORD` | Environment / Vault | Never printed in logs or Actuator endpoints |
| **Database Passwords** | `SPRING_DATASOURCE_PASSWORD` | Environment / Secret Manager | Sanitized by HikariCP logger |
| **JWT Signing Keys** | `JWT_SECRET` | Base64 Environment Variable | Filtered by `HyrrAppObservabilityProperties` |
| **Inter-Service Key** | `INTERNAL_SERVICE_KEY` | Environment / Secret Manager | Constant-time string comparison (`MessageDigest.isEqual`) |

---

## 3. Constant-Time Key Verification

To prevent timing-attack side-channel vulnerabilities, `InternalSearchAuthFilter.java` verifies shared secret tokens using constant-time digest equality:
```java
private boolean isAuthorizedInternalCall(HttpServletRequest request) {
    String providedKey = request.getHeader("X-Internal-Service-Key");
    if (providedKey == null || internalServiceKey == null) {
        return false;
    }
    return MessageDigest.isEqual(
            providedKey.getBytes(StandardCharsets.UTF_8),
            internalServiceKey.getBytes(StandardCharsets.UTF_8)
    );
}
```

---

## 4. Secret Auditing & Enforcement

- **No Secrets in Source Control**: CI/CD pipelines run pre-commit secret scanners (TruffleHog / Gitleaks) to detect any hardcoded passwords or API tokens.
- **Default Development Fallbacks**: Where development secrets are supplied as default fallback placeholders (`internal-service-secret-key-min-32-chars-long`), production profiles require environment variable overrides with min 32-character high-entropy strings.

