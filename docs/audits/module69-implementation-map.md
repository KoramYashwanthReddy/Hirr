# HirrApp Module 69 — Implementation Map
## Subscription Entitlements, Plan Changes & Billing Reconciliation

**Phase:** Phase 14 — Billing & Subscription Support  
**Module:** 69 of 120  
**Status:** COMPLETED & VERIFIED  
**Dependencies:** Modules 66, 67, and 68  

---

### 1. Architectural Overview & Deliverables Map

Module 69 introduces enterprise-grade subscription entitlement inspection, plan change workflows, and billing reconciliation for the HirrApp Enterprise Support System. It acts as the governance and support bridge between frontline/specialist support personnel, the core billing engine (`SubscriptionRepository`, `SubscriptionPlanChangeService`, `EntitlementEvaluationService`, `EntitlementProvisioningService`), and existing support case management.

```
+---------------------------------------------------------------------------------------------------+
| Module 69: Subscription Entitlements, Plan Changes & Billing Reconciliation                       |
+---------------------------------------------------------------------------------------------------+
|  1. Entitlement Inspection Workspace:                                                             |
|     - Deep inspection of purchased plans, active periods, and quota counters                      |
|     - Effective entitlement determination without cache dependency                                |
|     - Deterministic feature access explanations                                                   |
|                                                                                                   |
|  2. Plan Change Management:                                                                       |
|     - Support-initiated Plan Change Requests (SPCR-YYYY-XXXX)                                     |
|     - Upgrade, downgrade, and lateral change validation                                           |
|     - Proration preview verification & administrative execution through core services             |
|                                                                                                   |
|  3. Billing-to-Subscription Reconciliation:                                                       |
|     - Scoped reconciliation runs (SREC-YYYY-XXXX) with 3 modes (INSPECTION, REFRESH, CORRECTION)   |
|     - Multi-category discrepancy detection (10 discrete anomaly categories)                       |
|     - Controlled remediation with before-and-after verification                                   |
|                                                                                                   |
|  4. Security, Governance & Auditing:                                                              |
|     - Auditor Zero-Mutation Guard: Read-only access enforced for audit roles                      |
|     - Separation of duties: Requester cannot self-approve plan changes                            |
|     - Financial approval preservation: High-risk financial corrections delegate to Module 68      |
+---------------------------------------------------------------------------------------------------+
```

---

### 2. Component Deliverable Mapping

| Component | Target File | Responsibility |
|:---|:---|:---|
| **Architecture Specification** | `src/main/resources/architecture/subscription-reconciliation-catalog.json` | Formal specification, capabilities, and catalog metadata |
| **Database Migration** | `src/main/resources/db/manual/V280_1__support_subscription_entitlements_plan_changes_and_billing_reconciliation.sql` | 4 tables: `support_plan_change_requests`, `support_subscription_reconciliations`, `support_subscription_discrepancies`, `support_subscription_audit_events` |
| **Domain Entities** | `com.hyrrapp.modules.support.billing.entity.*` | `SupportPlanChangeRequestEntity`, `SupportSubscriptionReconciliationEntity`, `SupportSubscriptionDiscrepancyEntity`, `SupportSubscriptionAuditEventEntity` |
| **JPA Repositories** | `com.hyrrapp.modules.support.billing.repository.*` | `SupportPlanChangeRequestRepository`, `SupportSubscriptionReconciliationRepository`, `SupportSubscriptionDiscrepancyRepository`, `SupportSubscriptionAuditEventRepository` |
| **Data Transfer Objects** | `com.hyrrapp.modules.support.billing.dto.*` | Inspection DTOs, Plan Change Request/Response DTOs, Reconciliation Run/Discrepancy DTOs, Stats DTOs |
| **Security & Authorization** | `SupportSecurityEvaluator.java` | Security pre-authorizations, Auditor Zero-Mutation Guard, Object-level checks |
| **Services & Impls** | `com.hyrrapp.modules.support.billing.service.*` | `SupportSubscriptionInspectionService`, `SupportPlanChangeRequestService`, `SupportSubscriptionReconciliationService`, `SupportSubscriptionAuditService` |
| **REST Controllers** | `com.hyrrapp.modules.support.billing.controller.*` | `SupportSubscriptionInspectionController`, `SupportPlanChangeRequestController`, `SupportSubscriptionReconciliationController` |
| **Frontend Workspace** | `frontend/app/billing-support-specialist/dashboard.*` | Subtabs, 8 KPI cards, entitlement inspector, plan change modal, reconciliation workbench |
| **Automated Verification** | `src/test/.../SubscriptionReconciliationServiceTest.java` & `frontend/tests/module69-...test.mjs` | 10 JUnit 5 unit/security tests + 20 Node acceptance criteria |

---

### 3. Frozen Roadmap Compliance & Scope Boundary

- **Module 66 Boundary:** Reuses existing `support_billing_cases` via foreign keys and case lookups.
- **Module 67 Boundary:** Reuses transaction investigation and payment verification records.
- **Module 68 Boundary:** Does not duplicate refund approvals or execute money movement directly; financial corrections delegate to Module 68 financial workflows.
- **Module 69 Boundary:** Strictly encapsulates subscription entitlement inspection, plan change workflows, and billing reconciliation.
- **Module 70 Boundary:** Does not prematurely implement enterprise reporting, consolidated analytics, or general compliance reporting.
