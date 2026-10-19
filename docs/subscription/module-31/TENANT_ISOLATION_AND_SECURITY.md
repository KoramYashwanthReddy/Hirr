# Module 31: Tenant Isolation & Security Verification

## 1. Multi-Tenant Threat Model & Defenses

| Threat Scenario | Vector | Module 31 Defense Mechanism | Verification Test |
| :--- | :--- | :--- | :--- |
| **Cross-Tenant Billing Read** | User of Org A requests Org B's `/overview` or `/subscriptions` | Server checks `CompanyMember` repository for caller and target `companyId`. Throws `TenantAccessViolationException` (403) | `testCrossTenantOverviewAccessRejected`, `testCrossTenantSubscriptionsAccessRejected` |
| **Insecure Direct Object Reference (IDOR) on Invoices** | Org A caller passes Org B's `invoiceId` | `BillingOwnershipGuard.assertCanAccessInvoice` verifies invoice ownership matches caller's active company membership | `testCrossTenantInvoicesAccessRejected` |
| **Profile Hijacking** | Org A user calls `PUT /profile` with Org B's `companyId` | Server-side company ownership assertion rejects request before reaching profile entity | `testCrossTenantProfileUpdateRejected` |
| **Unauthorized Role Privilege Escalation** | Recruiter / Interviewer tries to access billing settings | `assertCanAccessCompanyBilling` rejects any role other than `COMPANY_OWNER` or `COMPANY_ADMIN` | `testRecruiterRoleAccessDenied` |
| **Unauthorized Ownership Transfer** | Company Admin attempts to transfer billing ownership | Only `COMPANY_OWNER` (or `SUPER_ADMIN`) can execute `assertCompanyOwner`. Admins are rejected with 403 | `testCompanyAdminDeniedOwnershipTransfer` |
| **Token Hijacking on Transfer** | Non-designated user attempts to accept transfer token | `acceptOwnershipTransfer` verifies authenticated caller ID strictly matches `transfer.targetOwnerUser.id` | `testNonRecipientCannotAcceptTransfer` |
| **Cache Pollution** | Redis cache shared across tenants | All cache keys namespace by tenant/account: `billing:account:{id}:...` | Cache key isolation convention verified |

---

## 2. Test Execution Evidence

All 17 tests in `OrganizationBillingAndTenantIsolationSecurityTest` execute cleanly:

```
[INFO] Running Module 31: Organization Billing & Tenant Isolation Engine Tests
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 -- in 1. Multi-Tenant Isolation Tests
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 -- in 2. Role-Based Permissions & Guard Enforcement
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in 3. Organization Billing Profile Management
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 -- in 4. Billing Ownership Transfer Workflow
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in 5. Super Admin Directory & Tenant Diagnostics
[INFO] Results: Tests run: 17, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
