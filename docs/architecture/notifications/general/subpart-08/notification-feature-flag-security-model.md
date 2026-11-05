# Feature Flag Security & Role-Based Access Control (RBAC)

## 1. Security Architecture

Feature flag controls operate on sensitive platform switches that can impact cross-tenant delivery, privacy policies, and operational channels. Consequently, Module 43 enforces defense-in-depth security principles across administrative APIs, database mutations, and runtime evaluation paths.

---

## 2. Role-Based Access Control (RBAC)

Administrative endpoints under `/api/admin/feature-flags/**` are strictly secured with Spring Security method-level authorization:

```java
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
```

### Access Matrix

| Role | Read Flags & Audits | Adjust Rollouts | Set Tenant Overrides | Emergency Kill Switch |
| :--- | :--- | :--- | :--- | :--- |
| `ROLE_USER` / Standard Tenant User | Denied (403) | Denied (403) | Denied (403) | Denied (403) |
| `ROLE_TENANT_ADMIN` | Denied (403) | Denied (403) | Denied (403) | Denied (403) |
| `ROLE_ADMIN` | Allowed (200) | Allowed (200) | Allowed (200) | Allowed (200) |
| `ROLE_SUPERADMIN` | Allowed (200) | Allowed (200) | Allowed (200) | Allowed (200) |

Unauthenticated requests to administrative endpoints receive `401 Unauthorized`.

---

## 3. Cryptographic Token Verification

Administrative controllers validate JWT tokens against the authoritative corporate issuer (`hyrrapp-identity-service`) and HMAC-SHA256 signature keys. Claims are verified to ensure that tenant impersonation or privilege escalation is prevented.

---

## 4. Immutable Audit Logging

Every state transition generates an immutable record in `notification_feature_flag_audits`:
- **Identity Accountability**: Operator username / email extracted from `SecurityContext`.
- **Change Justification**: Mandatory reason parameter required for all mutations (overrides, emergency shutoff, percentage shifts).
- **State Differencing**: JSON-serialized snapshots of `oldState` and `newState` persisted for audit trails and regulatory compliance (SOC2 / ISO 27001).

