# Module 28 — Security, Tenant Isolation & Non-PII Audit

## 1. Overview

Enterprise software platforms serving Fortune 500 recruitment teams require rigorous multi-tenant data isolation and privacy protection. Unauthorized access to candidate pipelines, recruiter communications, or company quotas constitutes a severe security breach.

Module 28 embeds multi-tenant isolation directly into every layer of enforcement and maintains an immutable security audit trail designed from inception with zero sensitive Personally Identifiable Information (PII).

---

## 2. Multi-Tenant Isolation Architecture

```mermaid
flowchart TD
    Req[Incoming API Call with companyId] --> PC[Resolve Authenticated Principal]
    PC --> AC{Is Super Admin?}
    AC -->|Yes| OK[Allow Platform Administrative Inspection]
    AC -->|No| MC[Check Active Membership in CompanyMemberRepository]
    
    MC -->|Status = ACTIVE & Role Match| AUTH[Proceed to Entitlement Evaluation]
    MC -->|Status != ACTIVE / Not Member| DENY[Block: 403 Forbidden UNAUTHORIZED_TENANT]
    
    DENY --> AUDIT[Record Audit Entry with Masked Identity]
```

### Protection Against Tenant Header Spoofing:
- Standard REST requests cannot bypass isolation by simply setting `X-Company-Id: 2002` or `companyId: 2002` in request payloads.
- The `RequireRecruitmentEntitlementAspect` and `RecruitmentEntitlementEnforcementController` independently query `companyMemberRepository.findByCompanyIdAndUserId(targetCompanyId, caller.getId())`.
- Only members with `status == CompanyMemberStatus.ACTIVE` can execute operations on behalf of that company.
- Verified in automated test cases:
  - `case05_crossTenantAccessAttempt_deniedUnauthorizedTenant`
  - `case06_forgedTenantHeaderIgnored_principalTenantEnforced`

---

## 3. Zero-PII Audit Trail Design

Compliance standards (GDPR, SOC 2, ISO 27001) mandate comprehensive audit logging without exposing sensitive candidate or recruiter personal details.

In `recruitment_enforcement_audits`:
- `id`: Unique record identifier.
- `company_id`: Numerical tenant ID.
- `user_id`: Numerical caller ID.
- `masked_user_email`: PII-safe masked email (e.g., `r***@company.com`).
- `feature_key`: Feature evaluated.
- `decision`: `ALLOWED` or `DENIED`.
- `reason_code`: Machine-readable justification (`PERMITTED`, `QUOTA_EXCEEDED`, `UNAUTHORIZED_TENANT`, etc.).
- `requested_units`: Units requested.
- `remaining_units`: Units remaining.
- `correlation_id`: Correlation token for distributed log tracing.
- `client_ip`: Remote IP address for forensic threat detection.
- `evaluated_at`: Immutable timestamp.

### Strictly Omitted Data:
- Candidate names, phone numbers, addresses, resumes.
- Recruiter passwords, JWT tokens, credit card details.
- Internal secret keys or API tokens.

