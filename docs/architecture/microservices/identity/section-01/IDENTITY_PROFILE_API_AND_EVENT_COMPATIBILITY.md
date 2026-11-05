# IDENTITY & PROFILE API AND EVENT COMPATIBILITY

**Document:** API and Event Compatibility Matrix
**Phase:** F — Identity & Profile Service Extraction
**Module:** 29 of 50
**Status:** Certified

---

## 1. REST API Inventory & Route Compatibility

| Endpoint Pattern | Method | Authoritative Owner | Gateway Cutover Target | Authentication | Backward Compatibility Status |
|:---|:---|:---|:---|:---|:---|
| `/api/auth/register` | `POST` | Identity Service | `identity` (via override) | Public | Fully compatible with monolith frontend |
| `/api/auth/login` | `POST` | Identity Service | `identity` (via override) | Public | Fully compatible with monolith frontend |
| `/api/auth/refresh` | `POST` | Identity Service | `identity` (via override) | Public | Fully compatible with monolith frontend |
| `/api/auth/reset-password` | `POST` | Identity Service | `identity` (via override) | Public | Fully compatible with monolith frontend |
| `/api/v1/identity/register` | `POST` | Identity Service | `identity` (canonical) | Public | New canonical microservice route |
| `/api/v1/identity/login` | `POST` | Identity Service | `identity` (canonical) | Public | New canonical microservice route |
| `/internal/v1/identity/users/{id}` | `GET` | Identity Service | Internal only | HMAC + Allowlist | Internal S2S only; blocked at Gateway |
| `/api/profile` | `GET`, `PUT` | Profile Service | `profile` (via override) | Bearer JWT | Fully compatible with existing frontend |
| `/api/profile/me` | `GET` | Profile Service | `profile` (via override) | Bearer JWT | Fully compatible with existing frontend |
| `/api/profile/experiences/**` | `GET`, `POST`, `PUT`, `DELETE` | Profile Service | `profile` (via override) | Bearer JWT | Fully compatible with existing frontend |
| `/api/profile/educations/**` | `GET`, `POST`, `PUT`, `DELETE` | Profile Service | `profile` (via override) | Bearer JWT | Fully compatible with existing frontend |
| `/api/profile/skills/**` | `GET`, `POST`, `PUT`, `DELETE` | Profile Service | `profile` (via override) | Bearer JWT | Fully compatible with existing frontend |
| `/api/profile/preferences` | `GET`, `PUT` | Profile Service | `profile` (via override) | Bearer JWT | Fully compatible with existing frontend |
| `/api/profile/completeness` | `GET` | Profile Service | `profile` (via override) | Bearer JWT | Fully compatible with existing frontend |
| `/api/v1/profile/**` | ALL | Profile Service | `profile` (canonical) | Bearer JWT | New canonical microservice route |
| `/internal/v1/profile/users/{id}/init`| `POST` | Profile Service | Internal only | HMAC + Allowlist | Internal S2S only; blocked at Gateway |

---

## 2. Request & Response Payload Compatibility

### 2.1 User Registration (`POST /api/auth/register`)
- **Request:**
  ```json
  {
    "email": "user@example.com",
    "password": "Password123!",
    "firstName": "Alex",
    "lastName": "Morgan",
    "role": "USER"
  }
  ```
- **Response (HTTP 201 Created):**
  ```json
  {
    "success": true,
    "message": "User registered successfully",
    "data": {
      "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
      "refreshToken": "7c1b3f94-...",
      "userId": 2026,
      "email": "user@example.com",
      "role": "USER"
    }
  }
  ```

### 2.2 S2S Profile Provisioning (`POST /internal/v1/profile/users/{userId}/init`)
- **Request:**
  ```json
  {
    "userId": 2026,
    "email": "user@example.com",
    "fullName": "Alex Morgan",
    "headline": "Professional Member"
  }
  ```
- **Response (HTTP 200 OK):**
  ```json
  {
    "id": 105,
    "userId": 2026,
    "fullName": "Alex Morgan",
    "headline": "Professional Member",
    "publicVisibility": false,
    "completionPercentage": 25
  }
  ```

---

## 3. Event & Messaging Compatibility

Where asynchronous messaging via Kafka is utilized (Modules 18-22):
- **Topic:** `hyrrapp.identity.user-registered.v1`
- **Envelope:** Standard CloudEvents/HirrApp DomainEvent format with `eventId`, `timestamp`, `aggregateId` (`userId`), and `payload`.
- **Consumer Idempotency:** Managed by Profile Service's consumer inbox to deduplicate registration events.
- **Synchronous Fallback:** `ProfileProvisioningClient` provides immediate synchronous init on HTTP registration, guaranteeing zero delay for interactive users.
