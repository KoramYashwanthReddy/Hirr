# Module 34: Enterprise Contracts, Custom Plans & Contract Pricing Engine — Architecture

## 1. Domain Overview
HirrApp Module 34 implements enterprise-grade, server-authoritative commercial contract management and custom plan pricing. It provides negotiated contract capabilities for large enterprise customers without creating disconnected billing systems or corrupting the published standard plan catalog.

### Core Principles
1. **Never Corrupt the Standard Catalog:** Standard subscription plans published in the catalog remain unmutated. Enterprise customer negotiated terms are modeled as versioned commercial contracts linked to an organization/billing account.
2. **Centralized Precedence:** All billing, checkout, and renewal workflows resolve commercial terms through one authoritative pricing engine (`EnterpriseContractPricingService`).
   - Precedence: Active, Approved & Effective Enterprise Contract $\rightarrow$ Organization-Specific Override $\rightarrow$ Standard Published Catalog Plan.
3. **Formal Governance & Separation of Duties:** A 12-state lifecycle enforces formal review, approval, scheduled effective dating, and immutability. A contract creator is strictly prevented from self-approving their own contract.
4. **Immutable Versioning:** Approved commercial terms are sealed into immutable version records (`enterprise_contract_versions`). Changes require explicit version amendments ($v1 \rightarrow v2$), ensuring historical invoice snapshots and existing subscriptions remain reproducible.
5. **Multi-Tenant Isolation & Confidentiality:** Contract access is strictly scoped by company ownership via `BillingOwnershipGuard` and Module 33 permissions (`CONTRACT_VIEW`, `CONTRACT_MANAGE`, `CONTRACT_APPROVE`). Internal negotiation notes and margin floors are masked from ordinary tenant users and visible only to platform Super Admins.

---

## 2. Component Architecture

```
   ┌────────────────────────────────────────────────────────┐
   │                     REST API Layer                     │
   │  EnterpriseContractCustomerController (Customer Scope) │
   │  SuperAdminEnterpriseContractController (Admin Scope)  │
   └───────────────┬────────────────────────┬───────────────┘
                   │                        │
       BillingOwnershipGuard         BillingPermissionService
       & Tenant Isolation            (Module 33 RBAC)
                   │                        │
   ┌───────────────▼────────────────────────▼───────────────┐
   │                   Application Services                 │
   │  EnterpriseContractLifecycleService                    │
   │    ├── State Machine & Approval Workflow               │
   │    ├── Separation of Duties Enforcement                │
   │    └── Version Immutability & Document Management      │
   │  EnterpriseContractPricingService                      │
   │    ├── Precedence Resolver (Contract vs Standard)      │
   │    ├── Committed Seats & Excess Seat Calculation       │
   │    ├── Commercial Discount & 18% Tax Calculation       │
   │    └── Renewal & Proration Term Preview                │
   │  EnterpriseContractSchedulerService                    │
   │    └── Automated Scheduled Activations & Expirations   │
   └───────────────┬────────────────────────┬───────────────┘
                   │                        │
   ┌───────────────▼────────────────────────▼───────────────┐
   │                  Repositories & Storage                │
   │  EnterpriseContractRepository                          │
   │  ContractVersionRepository                             │
   │  ContractApprovalRecordRepository                      │
   │  ContractHistoryRepository                             │
   │  ContractDocumentRepository                            │
   └────────────────────────────────────────────────────────┘
```

---

## 3. High-Precision Monetary Calculations
All monetary calculations strictly use `java.math.BigDecimal` with scale 2 and `RoundingMode.HALF_UP`. Floating-point arithmetic is prohibited.

- **Committed vs Additional Seats:**
  $$\text{Additional Seats} = \max(0, \text{Requested Seats} - \text{Committed Seats})$$
  $$\text{Subtotal} = \text{Negotiated Base Price} + (\text{Additional Seats} \times \text{Additional Seat Price})$$
- **Discounts:**
  - Percentage: $\text{Discount} = \text{Subtotal} \times (\text{Discount Value} / 100)$
  - Fixed: $\text{Discount} = \min(\text{Subtotal}, \text{Discount Value})$
- **Taxation:**
  $$\text{Pre-Tax Total} = \text{Subtotal} - \text{Discount}$$
  $$\text{Tax (18\% GST)} = \text{Pre-Tax Total} \times 0.18$$
  $$\text{Final Payable Amount} = \text{Pre-Tax Total} + \text{Tax}$$
