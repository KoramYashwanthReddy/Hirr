# IDENTITY EVENT CONTRACTS SPECIFICATION

**Service:** `hyrrapp-identity-service`
**Module:** 27 of 50
**Topic Prefix:** `hirr.identity.events`

---

## 1. Domain Event Types

1. `USER_REGISTERED` (v1.0.0): Published when a new user account is successfully registered.
2. `AUTHENTICATION_SUCCESS` (v1.0.0): Published upon successful user authentication.
3. `AUTHENTICATION_FAILED` (v1.0.0): Published when invalid credentials or blocked accounts attempt login.
4. `PASSWORD_RESET_REQUESTED` (v1.0.0): Published when password reset workflow is initiated.
5. `PASSWORD_RESET_COMPLETED` (v1.0.0): Published when user successfully updates credentials.
6. `REFRESH_TOKEN_ROTATED` (v1.0.0): Published on refresh token rotation.
7. `REPLAY_ATTACK_DETECTED` (v1.0.0): High-priority security audit event triggered on revoked token replay.

---

## 2. Privacy & Secret Hygiene Invariants

* **ZERO SENSITIVE DATA:** Events must NEVER contain raw passwords, password hashes, JWT signing keys, raw refresh tokens, or password reset tokens.
* **Redaction:** IP addresses and user agents may be included in security audit events for forensics, but personal identifiers are restricted to scalar `userId` and normalized email.\n