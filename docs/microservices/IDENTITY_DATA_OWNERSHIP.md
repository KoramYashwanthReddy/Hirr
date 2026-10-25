# IDENTITY DATA OWNERSHIP AND BOUNDARY SPECIFICATION

**Service:** `hyrrapp-identity-service`
**Module:** 27 of 50
**Governance:** Single-Writer Ownership Architecture

---

## 1. Single-Writer Authority Principle

Identity Service is the **sole authoritative writer** for identity, authentication, credential, and session records. Under no circumstances may downstream services or monolithic modules modify credential hashes or identity authentication statuses directly.

```
+-------------------------------------------------------------------------+
|                  AUTHORITATIVE WRITER: IDENTITY SERVICE                 |
|                                                                         |
|  - Table: users (credentials & auth lifecycle)                          |
|  - Table: auth_refresh_tokens (SHA-256 hashed secrets & lineage)        |
|  - Table: external_identities (OAuth providers & subjects)              |
|  - Table: auth_audit_events (authentication & security audit records)   |
+-------------------------------------------------------------------------+
                                    |
                    Scalar Reference: userId (BIGINT)
                                    v
+-------------------------------------------------------------------------+
|                    READ-ONLY CONSUMERS / EXTERNAL DOMAINS               |
|                                                                         |
|  - Profile Service (Module 28): Headline, Bio, Skills, Experience       |
|  - Company Service: Company memberships & permissions                   |
|  - Jobs Service: Recruiter ownership & candidate applications           |
|  - Billing Service: Subscriptions & invoices                            |
+-------------------------------------------------------------------------+
```

---

## 2. Table Ownership Breakdown

| Table Name | Owner Service | Data Stored | Other Services Access |
|:---|:---|:---|:---|
| `users` | `hyrrapp-identity-service` | `id`, `name`, `first_name`, `last_name`, `email`, `password`, `role`, `active`, `status`, `two_factor_enabled` | Read-only via scalar `userId` or internal API |
| `auth_refresh_tokens` | `hyrrapp-identity-service` | `token_hash`, `user_id`, `expires_at`, `revoked`, `replaced_by_hash`, `created_by_ip`, `user_agent` | Strictly private to Identity Service |
| `external_identities` | `hyrrapp-identity-service` | `provider`, `provider_subject`, `issuer`, `provider_email`, `user_id` | Strictly private to Identity Service |
| `auth_audit_events` | `hyrrapp-identity-service` | `event_type`, `user_email`, `outcome`, `details`, `ip_address`, `created_at` | Read-only by Security & Audit services |

---

## 3. Cross-Domain Entity Decoupling

In the monolithic entity `User.java`, relationships existed to:
- `JobApplication`
- `Notification`
- `UserProfile`
- `UserSkill`
- `CompanyMember`
- `CalendarConnection`

In `hyrrapp-identity-service`, the `IdentityUser` entity is **100% decoupled**:
- Zero `@OneToMany` or `@OneToOne` cross-domain annotations.
- Zero cascading deletes across business domains.
- Downstream domains reference identity solely via scalar `userId` (BIGINT).\n