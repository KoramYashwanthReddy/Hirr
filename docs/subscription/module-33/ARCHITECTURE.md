# Module 33: Role-Based Billing Permissions & Delegated Administration

## Architecture Overview

Module 33 provides a centralized, fine-grained billing authorization and delegated administration engine for the HirrApp multi-tenant platform. It bridges the gap between high-level organization memberships (`CompanyMember`) and sensitive billing, subscription, and financial capabilities.

Instead of all-or-nothing billing access, organizations can safely delegate targeted responsibilities (e.g. invoice auditing, payment receipt verification, contact updates) to finance personnel or recruiters without granting access to sensitive subscription plan changes, cancellations, or ownership transfers.

---

## 1. Domain Model & Fine-Grained Catalog

### 1.1 Permission Catalog Categories
- **Visibility**:
  - `BILLING_OVERVIEW_VIEW`: Dashboard metrics, billing status, overview.
  - `BILLING_PROFILE_VIEW`: Legal entity address, registered tax identifiers.
  - `BILLING_MEMBERS_VIEW`: List members with billing or seat access.
  - `BILLING_SUBSCRIPTION_VIEW`: Current plan details and renewal timeline.
  - `BILLING_PAYMENT_HISTORY_VIEW`: Payment history, transaction status.
  - `BILLING_INVOICE_VIEW`: View organization invoices and statements.
  - `BILLING_INVOICE_DOWNLOAD`: Download PDF invoices and tax receipts.
  - `BILLING_REFUND_VIEW`: View refund requests and settlement statuses.
  - `BILLING_CREDIT_LEDGER_VIEW`: View credit balance and adjustments.
  - `BILLING_USAGE_VIEW`: View metered usage and consumption metrics.
- **Profile Administration**:
  - `BILLING_PROFILE_UPDATE`: Modify legal name and registered address.
  - `BILLING_CONTACT_UPDATE`: Modify invoice recipient emails.
  - `BILLING_TAX_PROFILE_UPDATE`: Update GSTIN, VAT, or Tax IDs.
  - `BILLING_NOTIFICATION_SETTINGS_UPDATE`: Configure dunning/renewal alerts.
- **Subscription Operations**:
  - `BILLING_SUBSCRIPTION_CHANGE`: Switch tiers or billing frequency.
  - `BILLING_PLAN_UPGRADE`: Upgrade subscription plan tier.
  - `BILLING_PLAN_DOWNGRADE`: Downgrade subscription plan tier.
  - `BILLING_SUBSCRIPTION_CANCEL`: Terminate subscription or cancel auto-renewal.
  - `BILLING_SUBSCRIPTION_RENEWAL_MANAGE`: Expedite or adjust renewal.
- **Financial Operations**:
  - `BILLING_REFUND_REQUEST`: Submit a refund request.
  - `BILLING_REFUND_APPROVE`: Settle and approve a refund.
  - `BILLING_CREDIT_ADJUST`: Grant promotional or adjustment credits.
  - `BILLING_FINANCIAL_EXPORT`: Export financial statements and ledger records.
- **Delegated Administration**:
  - `BILLING_PERMISSIONS_VIEW`: View delegated permission assignments.
  - `BILLING_PERMISSIONS_MANAGE`: Grant or revoke delegated billing permissions.
  - `BILLING_AUDIT_VIEW`: View immutable authorization audit logs.
  - `BILLING_ACCOUNT_OWNERSHIP_TRANSFER`: Transfer billing ownership (owner-only).

---

## 2. Default Role Mappings & Least-Privilege Rules

| Role | Default Permissions | High-Risk Permissions | Can Delegate |
| :--- | :--- | :--- | :--- |
| **COMPANY_OWNER** | All (`EnumSet.allOf`) | Included | Yes (All except Ownership Transfer) |
| **COMPANY_ADMIN** | Overview, Invoices, Payment History, Contacts, Refunds Request | Excluded | If explicitly delegated `BILLING_PERMISSIONS_MANAGE` |
| **RECRUITER / MEMBER** | None (Default-Deny) | Excluded | No |
| **PLATFORM ADMIN** | All (Super Admin override) | Included | Yes |

---

## 3. Delegation Lifecycle & Security Defenses

1. **Self-Escalation Prevention**: Administrators cannot grant permissions to themselves.
2. **Least Privilege**: Non-owner administrators can only delegate permissions they themselves possess.
3. **Owner-Only Restrictions**: `BILLING_ACCOUNT_OWNERSHIP_TRANSFER` is strictly non-delegable.
4. **Time-Bounded Access**: Delegations support `expiresAt` timestamps; expired records are immediately excluded during permission resolution.
5. **Immediate Invalidation**: Revocations transition status to `REVOKED` and take effect immediately without waiting for JWT expiration.
6. **Member Offboarding**: When a member departs or status becomes inactive, `invalidateMemberBillingPermissions` automatically revokes all organization-scoped delegations.
