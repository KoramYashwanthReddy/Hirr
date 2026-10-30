# HirrApp Module 09 — Microservices Security & Trust Boundaries

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-microservices-security-and-trust-boundaries.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Microservices Security Consultant & Distributed Systems Architect  

---

## 1. Target Microservices Security Architecture

As established in **Module 06 (Recruitment Microservices Architecture & Migration Strategy)**, HirrApp is evolving from a modular monolith into independently deployable microservices:
1. `auth-identity-service`
2. `recruitment-application-service`
3. `interview-coordination-service`
4. `offer-management-service`
5. `recruitment-analytics-service`

In this distributed model, the security architecture adopts a **Zero-Trust Network Architecture (ZTNA)**. Every internal service boundary must independently authenticate callers, enforce authorization, and validate tenant ownership:

```
[ External Client (Web / Mobile) ]
                 |
             (TLS 1.3)
                 v
+-----------------------------------------------------------------------------+
| API GATEWAY PERIMETER (Spring Cloud Gateway / Envoy)                        |
| - Terminates client TLS 1.3                                                 |
| - Validates Client JWT (Auth Service Public Key / JWKS)                     |
| - Strips client Authorization header before internal proxying               |
| - Injects Cryptographically Signed Internal Identity Headers:                |
|     X-User-Id, X-Tenant-Id, X-User-Roles, X-Correlation-Id                  |
+-----------------------------------------------------------------------------+
                 |
      (mTLS + Internal Service JWTs)
                 |
   +-------------+---------------------+---------------------+
   |                                   |                     |
   v                                   v                     v
+----------------------+     +----------------------+  +---------------------+
| APPLICATION SERVICE  |     | INTERVIEW SERVICE    |  | OFFER SERVICE       |
| - Verifies Gateway   |     | - Verifies Caller    |  | - Verifies Approval |
|   Signature          |     |   Certificate (mTLS) |  |   Decision          |
| - Owns app DB schema |     | - Owns interview DB  |  | - Encrypted Salary  |
+----------------------+     +----------------------+  +---------------------+
```

---

## 2. API Gateway Responsibilities vs. Downstream Service Responsibilities

A catastrophic vulnerability in naive microservice architectures is assuming that "if a request passed the API Gateway, it must be authorized." HirrApp enforces a strict division of responsibility:

### 2.1 API Gateway Responsibilities
1. **Edge TLS & DDoS Mitigation:** Enforces IP rate limiting and WAF rules.
2. **User Authentication:** Validates user JWT expiry, signature, and blacklist status.
3. **Header Sanitization:** Strips any incoming client-supplied `X-User-Id`, `X-Tenant-Id`, or internal gateway secret headers to prevent identity spoofing.
4. **Header Signing:** Injects verified context headers signed with a Gateway HMAC secret:
   - `X-User-Id: 302`
   - `X-Tenant-Id: 12`
   - `X-Roles: RECRUITER`
   - `X-Gateway-Signature: <HMAC-SHA256>`

### 2.2 Downstream Service Responsibilities (Zero-Trust Enforcement)
1. **Signature Verification:** The service's `InternalServiceSecurityFilter` verifies that `X-Gateway-Signature` was signed by the authoritative Gateway.
2. **Resource-Level Authorization (ReBAC):** The service verifies that the resource (`applicationId = 1042`) belongs to `X-Tenant-Id = 12`.
3. **Workflow State & Capability Validation:** The service checks whether the application's current state permits the requested operation.
4. **Local Audit Logging:** Emits business-level audit records tagged with `X-Correlation-Id`.

---

## 3. Service-to-Service Authentication & Mutual TLS (mTLS)

When internal services communicate directly (e.g. `Application Service` calling `Interview Service` via Spring HTTP Client / Feign):

1. **Transport Layer: Mutual TLS (mTLS):**
   - Both producer and consumer authenticate using X.509 certificates issued by an internal HashiCorp Vault Private CA.
   - Traffic is encrypted using TLS 1.3 with forward secrecy. Plaintext internal HTTP is strictly forbidden.
2. **Application Layer: Scoped Service JWTs:**
   - The calling service requests a short-lived (5-minute) service token signed by the Auth Service:
     ```json
     {
       "iss": "hirrapp-application-service",
       "sub": "svc-app-engine",
       "aud": "hirrapp-interview-service",
       "scope": ["interviews:schedule", "interviews:read"],
       "tenantId": 12,
       "exp": 1761823800
     }
     ```
   - The recipient service asserts that `aud` matches its own service identifier and that the requested operation is within the granted `scope`.

---

## 4. Confused Deputy Protection & Identity Impersonation Defense

The **Confused Deputy Problem** occurs when an authorized service is tricked into performing an action on behalf of an unauthorized user (e.g., Service A has permission to read all offers, and Service B asks Service A to fetch an offer for a candidate who is not authorized).

### 4.1 Delegation Token Architecture
To prevent confused deputy attacks:
- Internal service-to-service calls must carry both the **Service Identity** (mTLS certificate) and the **Originating User Identity** (`X-User-Id`, `X-Tenant-Id`).
- The target service evaluates authorization against the *originating user*, ensuring that Service A cannot perform an action that the original user is forbidden from executing.

---

## 5. Event Bus Security & Message Integrity

Asynchronous domain events published via Kafka or Redis Streams cross service boundaries:

1. **Producer Identity:** Every published event envelope includes a signed producer signature header (`X-Event-Signature`).
2. **Consumer Authorization:** Consumer groups are granted read access only to topics necessary for their function (e.g. `Notification Service` can read `recruitment.interview.*`, but cannot read `recruitment.offer.drafted`).
3. **Payload Data Minimization:** Event payloads omit raw candidate contact information and salary amounts. Consumers must invoke authenticated REST APIs to retrieve sensitive attributes.

---

**Next Artifact:** `module-09-threat-model-and-security-risk-register.md`

