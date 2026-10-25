# PROFILE & IDENTITY SERVICE INTEGRATION SPECIFICATION

**Identity Service Port:** 8084
**Profile Service Port:** 8085

---

## 1. Trust Model & Token Validation

1. **Authentication Token Source:** `hyrrapp-identity-service` issues signed HS256 JWT tokens containing `userId`, `sub` (email/username), and `role`.
2. **Profile Service Validation:** `hyrrapp-profile-service` validates the incoming Bearer JWT using the identical shared HMAC secret key without contacting the database of the Identity Service.
3. **Principal Mapping:**
   - Token claim `userId` -> Maps to `ProfilePrincipal.userId`.
   - Token claim `sub` -> Maps to `ProfilePrincipal.username`.
   - Security context is populated per request in `ProfileAuthenticationFilter`.

---

## 2. Service-to-Service Lifecycle Integration

1. **Registration:**
   - User registers via `POST /api/v1/identity/register`.
   - Identity Service creates `IdentityUser` record.
   - Identity Service calls `POST /internal/v1/profile/users/{userId}/init` with HMAC service credentials to provision the candidate's initial profile record.
2. **Deactivation / Deletion:**
   - Identity deactivation propagates an event or internal call to set profile `publicVisibility = false`.\n