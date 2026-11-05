# IDENTITY SERVICE ARCHITECTURE SPECIFICATION

**Service Name:** `hyrrapp-identity-service`
**Module:** 27 of 50
**Layer:** Core Identity, Authentication & Credential Authority
**Standard Port:** `8084` (`IDENTITY_SERVICE_PORT`)

---

## 1. Architectural Role & Responsibilities

`hyrrapp-identity-service` is the central authoritative microservice for:
1. **User Identity & Principal Authority:** Unique email registration, identity verification, account active/disabled lifecycle status.
2. **Credential Storage & Verification:** Single-writer ownership of BCrypt password hashes.
3. **Token Issuance:** Canonical issuer of signed JWT access tokens (HMAC-SHA256).
4. **Refresh Token Lifecycle Management:** Opaque SHA-256 hashed refresh tokens with cryptographic rotation lineage and replay attack invalidation.
5. **Password Recovery Workflows:** Time-bounded, cryptographically unguessable password reset tokens.
6. **Internal Principal Resolution:** S2S endpoints providing verified `UserPrincipalDto` objects to downstream services.

---

## 2. Component Diagram

```
                 +---------------------------------------+
                 |             HirrApp Gateway            |
                 |               (Port 8080)             |
                 +-------------------+-------------------+
                                     |
               Public Auth Traffic   | Internal S2S Calls
         /api/auth/**, /api/v1/identity/** | /internal/v1/identity/**
                                     v
                 +---------------------------------------+
                 |       hyrrapp-identity-service        |
                 |               (Port 8084)             |
                 +-------------------+-------------------+
                                     |
         +---------------------------+---------------------------+
         |                           |                           |
         v                           v                           v
+-----------------+         +-----------------+         +-----------------+
| IdentityAuth    |         | IdentityRefresh |         | IdentitySession |
| Controller &    |         | TokenService    |         | & Audit Logger  |
| AuthService     |         | (SHA-256 Hash)  |         | (Security Audit)|
+--------+--------+         +--------+--------+         +--------+--------+
         |                           |                           |
         +---------------------------+---------------------------+
                                     |
                                     v
                 +---------------------------------------+
                 |       Identity Spring Data JPA        |
                 |      Repositories & Entity Model      |
                 | (IdentityUser, IdentityRefreshToken)  |
                 +-------------------+-------------------+
                                     |
                                     v
                 +---------------------------------------+
                 |          Identity Database            |
                 | (H2 in-mem test / Isolated Postgres)  |
                 +---------------------------------------+
```

---

## 3. Technology Stack & Runtime Configuration

- **Language:** Java 21 LTS
- **Framework:** Spring Boot 4.1.1
- **Security:** Spring Security 6 / Boot 4 Stateless Filter Chain
- **JWT Provider:** JJWT 0.12.6 (HMAC-SHA256, 256+ bit key)
- **Data Access:** Spring Data JPA / Hibernate 7
- **Connection Pool:** HikariCP
- **Observability:** Spring Boot Actuator (`/actuator/health`, `/actuator/metrics`, `/actuator/info`)
- **Port:** `8084` (`server.port: ${IDENTITY_SERVICE_PORT:8084}`)\n