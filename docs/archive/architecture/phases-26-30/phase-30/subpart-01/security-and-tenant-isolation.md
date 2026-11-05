# Module 30 — Security and Tenant Isolation

## 1. Security Architecture Principles

Module 30 operates at the boundary between financial entitlements, tenant-level administrative controls, and end-user communication. The security architecture enforces five fundamental defensive principles:

1. **Strict Multi-Tenant Isolation**: Tenant boundaries are cryptographically and logically isolated. Under no circumstance may a company administrator inspect, configure, or evaluate policy overrides belonging to another company.
2. **Principle of Least Privilege**: Access to override administrative APIs is restricted strictly to `COMPANY_ADMIN`, `COMPANY_OWNER`, and platform `SUPER_ADMIN`.
3. **Fail-Closed Default**: Any failure in dependency resolution, authentication context parsing, or entitlement verification causes the policy evaluation to deny access immediately.
4. **Non-Repudiable Auditing**: All configuration modifications are written to an immutable audit ledger containing operator identity, timestamp, full payload diffs, and justification.
5. **Precedence Protection Against Privilege Escalation**: System security ensures that company admins cannot enable features their subscription does not permit.

---

## 2. Multi-Tenant Authorization Model

All administrative endpoints in `SubscriptionPolicyController` enforce authorization checks before executing business logic:

```java
private void checkCompanyAdminAccess(UUID companyId) {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated()) {
        throw new AccessDeniedException("User is unauthenticated");
    }

    // Platform Super Admin bypasses company boundary check
    if (auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"))) {
        return;
    }

    String currentUserEmail = auth.getName();
    User user = userRepository.findByEmail(currentUserEmail)
            .orElseThrow(() -> new AccessDeniedException("User not found: " + currentUserEmail));

    CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId())
            .orElseThrow(() -> new AccessDeniedException("User is not a member of company: " + companyId));

    if (member.getRole() != CompanyRole.COMPANY_ADMIN && member.getRole() != CompanyRole.COMPANY_OWNER) {
        throw new AccessDeniedException("User does not have admin or owner privileges in company: " + companyId);
    }
}
```

### RBAC Matrix for Module 30

| API Endpoint | Method | Required Roles | Tenant Scoping Rule |
| :--- | :--- | :--- | :--- |
| `/api/v1/billing/policies/evaluate` | `POST` | `COMPANY_MEMBER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `SUPER_ADMIN` | Must be member of requested `companyId` |
| `/api/v1/billing/policies/companies/{id}/eligibility` | `GET` | `COMPANY_MEMBER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `SUPER_ADMIN` | Must be member of requested `companyId` |
| `/api/v1/billing/policies/companies/{id}/overrides` | `GET` | `COMPANY_ADMIN`, `COMPANY_OWNER`, `SUPER_ADMIN` | Must be admin/owner of requested `companyId` |
| `/api/v1/billing/policies/companies/{id}/overrides` | `PUT` | `COMPANY_ADMIN`, `COMPANY_OWNER`, `SUPER_ADMIN` | Must be admin/owner of requested `companyId` |
| `/api/v1/billing/policies/companies/{id}/overrides/{feature}` | `DELETE` | `COMPANY_ADMIN`, `COMPANY_OWNER`, `SUPER_ADMIN` | Must be admin/owner of requested `companyId` |
| `/api/v1/billing/policies/companies/{id}/audits` | `GET` | `COMPANY_OWNER`, `SUPER_ADMIN` | Must be owner of requested `companyId` |

---

## 3. Defense Against Privilege Escalation Attacks

### Threat Model: Override Manipulation Attack
- **Attack Scenario**: A malicious `COMPANY_ADMIN` notices that their Starter plan does not include `OFFER_MANAGEMENT`. They construct a crafted `PUT /api/v1/billing/policies/companies/{id}/overrides` payload with `{"featureKey": "OFFER_MANAGEMENT", "policyCategory": "FEATURE_AVAILABILITY", "enabled": true}`.
- **Defense Mechanism**:
  1. The controller calls `SubscriptionAwarePolicyService.setCompanyOverride()`.
  2. The service calls `RecruitmentEntitlementEvaluationService.evaluateEntitlement(companyId, "OFFER_MANAGEMENT")`.
  3. The evaluation engine returns `isEntitled = false`.
  4. The service detects `enabled == true` and immediately throws `AccessDeniedException`:
     ```
     Cannot enable feature override 'OFFER_MANAGEMENT': company does not possess this entitlement in its active subscription plan.
     ```
  5. The controller returns `403 Forbidden`. The database transaction rolls back, and an audit alert is triggered.

---

## 4. Input Sanitization and Validation

All incoming requests are validated against strict bean validation rules:
- `UUID` formatting for `companyId` and `userId` prevents SQL injection and buffer overrun attacks.
- Enums (`PolicyCategory`, `PolicyDecisionOutcome`) restrict input strings to sanctioned domain states.
- Reason text strings are validated and bounded to a maximum length of 1,000 characters to prevent denial-of-service storage exhaustion.

