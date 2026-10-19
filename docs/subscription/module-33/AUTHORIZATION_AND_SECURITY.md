# Module 33: Authorization Architecture, Tenant Isolation & Security Guarantees

## 1. Centralized Authorization Path

All billing operations flow through a deterministic 10-step authorization pipeline:

```
[Incoming Request]
        │
        ▼
1. Authenticate Principal (JWT verification)
        │
        ▼
2. Resolve Organization & Billing Account Scope
        │
        ▼
3. Validate Active Membership (CompanyMember.status == ACTIVE)
        │
        ▼
4. Check Platform Admin Bypass (Role.ADMIN / SUPER_ADMIN) ──[Yes]──► [Allowed (Audited)]
        │
       [No]
        ▼
5. Check Company Owner Role ──[Yes]──► [Allowed]
        │
       [No]
        ▼
6. Check Role Default Permissions (Company Admin standard perms)
        │
        ▼
7. Check Active Delegated Permissions (status == ACTIVE && !isExpired())
        │
        ▼
8. Evaluate Operation Constraints (Separation of duties / High-risk rules)
        │
        ▼
9. Check Permission Match (Does effective perms contain requested permission?)
       ├── [No]  ──► Record DENIED Audit Log ──► Throw TenantAccessViolationException (403)
       └── [Yes] ──► [Authorized to Proceed]
```

---

## 2. Security Invariants & Attack Defenses

1. **Self-Escalation Attack**:
   - Attack: An administrator attempts to grant themselves higher financial permissions.
   - Defense: Explicit check `targetMember.getUser().getId().equals(actor.getId())` throws `TenantAccessViolationException`.

2. **Least-Privilege Delegation Breach**:
   - Attack: A non-owner delegated administrator attempts to grant `BILLING_SUBSCRIPTION_CANCEL` to a colleague.
   - Defense: The delegator's effective permissions must contain every permission being granted (`callerPerms.containsAll(...)`).

3. **Cross-Tenant Injection**:
   - Attack: An attacker in Company A crafts a delegation request referencing a user/member belonging to Company B.
   - Defense: Strict verification `companyId.equals(targetMember.getCompany().getId())` rejects foreign members with HTTP 403.

4. **Revocation & Expiration Real-Time Enforcement**:
   - Attack: A revoked or expired user attempts to access billing APIs using an unexpired JWT token.
   - Defense: Backend permissions are evaluated dynamically against database state (`isExpired() == false` and `status == ACTIVE`). JWT token validity does NOT override revoked database permissions.

5. **Separation of Duties (Refunds & Finances)**:
   - Requester of a refund is prevented from self-approving.
   - Ownership transfer is strictly non-delegable and reserved for the verified `COMPANY_OWNER`.
