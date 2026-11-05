# Module 28 — Cross-Service Authorization & Fail-Closed Security

## 1. Overview

In HirrApp's microservices architecture, services communicate across process boundaries (e.g., API Gateway to Billing Service, Interview Service to Billing Service, Recruitment Pipeline Service to Billing Service). Direct exposure of internal endpoints to public clients or untrusted internal callers presents severe security and isolation risks.

Module 28 establishes a strict, **fail-closed cross-service security model** governing all internal entitlement endpoints under `/internal/v1/entitlements/**`.

---

## 2. Authentication Protocol & Headers

All cross-service calls must provide authenticated service credentials in HTTP headers:

| Header Name | Alternative Header | Purpose | Example |
| :--- | :--- | :--- | :--- |
| `X-Internal-Service` | `X-Caller-Service` | Identity of the calling microservice. | `recruitment-service`, `api-gateway` |
| `X-Internal-Secret` | `X-Internal-Service-Key` | Cluster shared secret or HMAC key. | `careertrack-internal-dev-key-...` |
| `X-Company-Id` | `X-Tenant-ID` | Forwarded tenant context. | `1001` |
| `X-Correlation-ID` | `X-Request-ID` | Distributed tracing correlation ID. | `c874df12-4c28-4ef1-9860-91a5dbf97ad1` |

---

## 3. Defense Against Header Spoofing

External attackers may attempt to bypass security by injecting `X-Internal-Service` or `X-Company-Id` directly from the public internet.

To eliminate this vulnerability:
1. **Public Endpoint Header Sanitization:**
   - Any request received on public endpoints (`/api/**`) has all internal headers (`X-Internal-*`, `X-Caller-*`, `X-Tenant-*`) ignored and overwritten with the authenticated `UserPrincipal` context.
   - For `/api/v1/entitlements/**`, the caller's membership in the target company is evaluated against PostgreSQL; client-supplied company headers are disregarded.
2. **Internal Endpoint Perimeter:**
   - All endpoints under `/internal/v1/entitlements/**` are filtered by `RecruitmentCrossServiceSecurityFilter`.
   - Requests without a valid service name and valid secret are blocked with `HTTP 403 Forbidden` before reaching any controller or service logic.

---

## 4. Constant-Time Secret Verification

To defend against timing attacks on cryptographic secrets, `CrossServiceAuthorizationService` employs `MessageDigest.isEqual(...)`:
```java
byte[] expectedBytes = expectedKey.getBytes(StandardCharsets.UTF_8);
byte[] actualBytes = secret.trim().getBytes(StandardCharsets.UTF_8);

return MessageDigest.isEqual(expectedBytes, actualBytes);
```
This ensures execution time remains independent of secret length or matching character prefixes.

---

## 5. Microservices Fast-Path Check API

Other microservices query company entitlements via:
```http
GET /internal/v1/entitlements/enforce/check/{companyId}/{featureKey}?units=1
X-Internal-Service: recruitment-service
X-Internal-Secret: careertrack-internal-dev-key-change-in-production
```

### Response:
```json
{
  "success": true,
  "message": "Internal entitlement check successful",
  "data": {
    "allowed": true,
    "tenantId": 1001,
    "featureKey": "INTERVIEW_SCHEDULING",
    "reasonCode": "PERMITTED",
    "reasonMessage": "Access permitted with metered quota",
    "unitsRequested": 1,
    "unitsRemaining": 33,
    "resetAt": "2026-11-25T00:00:00Z"
  }
}
```
If the calling service is not recognized or the secret is invalid, the request fails closed with HTTP 403.

