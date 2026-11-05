# Report 4 — Security and Tenant Isolation Audit

**Document ID:** HIRR-AUDIT-NOTIF-04  
**Target Ecosystem:** HirrApp Notification & Email Microservices Ecosystem  
**Audit Scope:** Authentication, Authorization, Tenant Boundary Enforcement, PII & Injection  
**Date of Audit:** October 31, 2026  
**Auditor Lead:** Application Security Engineer & Principal Architect  

---

## 1. Authentication Architecture

The notification microservice implements defense-in-depth authentication through two independent filter chains configured in `NotificationSecurityConfiguration`:

### 1.1 External User Traffic (JWT Authentication)
- **Filter:** `NotificationJwtAuthenticationFilter` intercepts all `/api/**` requests.
- **Verification Mechanism:** Validates HMAC-SHA256 / RSA signatures using `NotificationJwtTokenProvider`.
- **Claims Extraction:** Extracts `sub` (userId), `email`, `roles`, and optional `tenant_id` / `company_id`.
- **Security Context:** Populates Spring Security's `SecurityContextHolder` with `NotificationPrincipal`, making identity accessible to downstream controllers via `@AuthenticationPrincipal`.
- **Token Expiry & Revocation:** Rejects expired tokens with HTTP 401 Unauthorized; logs authentication anomalies with correlation IDs.

### 1.2 Internal Microservice Traffic (Service-to-Service Authentication)
- **Filter:** `InternalNotificationAuthFilter` guards `/internal/**` endpoints.
- **Header Contract:** Demands `X-Internal-Service-Key` header matching the environment secret (`HIRR_INTERNAL_SERVICE_SECRET`).
- **Mutual Verification:** Rejects requests lacking valid internal tokens with HTTP 403 Forbidden.
- **IP / Network Whitelisting:** Can be configured to reject internal calls originating outside the trusted microservice subnet.

---

## 2. Multi-Tenancy and Data Isolation

### 2.1 Scalar Tenant & User Isolation
Unlike the monolith which relied on ORM entity navigations, the microservice enforces tenant isolation at the SQL query level:
```java
// Example from NotificationRepository
@Query("SELECT n FROM Notification n WHERE n.userId = :userId AND (:tenantId IS NULL OR n.tenantId = :tenantId) ORDER BY n.createdAt DESC")
Page<Notification> findByUserIdAndTenantId(@Param("userId") Long userId, @Param("tenantId") String tenantId, Pageable pageable);
```

### 2.2 Cross-Tenant Access Prevention Tests
The test suite `Module15NotificationSecurityAndConsentTest.java` and `Module23NotificationInboxPreferencesQuietHoursDigestTest.java` explicitly verify:
- User A cannot view User B's notifications (returns HTTP 404 or empty page).
- User A cannot mark User B's notification as read (returns HTTP 403 Forbidden or 404 Not Found).
- Tenant X admin cannot inspect Tenant Y's notification delivery logs.

---

## 3. Sensitive Data & PII Protection

### 3.1 PII Logging Sanitization
- **Rule:** Plaintext recipient email addresses, phone numbers, and security tokens must NEVER appear in application logs.
- **Implementation:** `EmailDeliveryService` and logging interceptors apply algorithmic masking:
  ```java
  public static String maskEmail(String email) {
      if (email == null || !email.contains("@")) return "***";
      String[] parts = email.split("@");
      String name = parts[0];
      String maskedName = name.length() <= 2 ? name.charAt(0) + "***" : name.charAt(0) + "***" + name.charAt(name.length() - 1);
      return maskedName + "@" + parts[1];
  }
  ```
- **Audit Finding:** Verified that INFO and DEBUG logs output masked strings (e.g. `k***s@example.com`).

### 3.2 Ephemeral SSE Authentication (URL Token Leakage Prevention)
- Traditional SSE connections authenticate via query parameters (`/api/notifications/stream?token=JWT`), which exposes credentials in browser history, proxy access logs, and referrer headers.
- **Mitigation Implemented:** Clients execute `POST /api/notifications/stream-ticket` with their Authorization header to acquire a cryptographically random, 60-second UUID ticket. The subsequent SSE connection passes this single-use ticket:
  `/api/notifications/stream?ticket=4f3c7b2a-...`.
- The ticket is immediately invalidated upon consumption.

---

## 4. Injection Prevention

### 4.1 SQL Injection
All persistence interactions utilize Spring Data JPA repository methods or strictly parameterized JPQL/native queries with `@Param` bindings. No dynamic SQL concatenation was discovered in the microservice codebase.

### 4.2 Email HTML/CSS Injection & Cross-Site Scripting (XSS)
- **Template Engine:** Email rendering engine (`EmailTemplateStudioService` & `EmailDesignTokens`) processes dynamic variables through an HTML entity escaping pipeline before merging variables into HTML boilerplate.
- **Sanitization:** Disallows raw `<script>`, `<iframe>`, or JavaScript URI schemes in template variables.
- **Verification:** Verified by `Module18EmailDesignSystemAndRenderingEngineTest.java` which injects malicious payload `<script>alert('xss')</script>` and confirms it renders as `&lt;script&gt;alert('xss')&lt;/script&gt;`.
