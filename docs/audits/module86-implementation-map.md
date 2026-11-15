# Module 86 — Architectural Compliance & Implementation Map

## Customer Success Service & Company Relationship Management

**Roadmap Location:** Phase 18 (Customer Success & Quality Assurance), Module 86 of 120  
**Status:** IMPLEMENTED & AUDITED  
**Database Migration Target:** `V294_1__customer_success_service_and_company_relationship_management.sql`  

---

### Invariants & Architectural Rules

1. **Canonical Company Grounding (AC-01, AC-02, AC-19):**
   - Customer-success relationship records ground directly on existing canonical HirrApp `companies` (referencing `companies.id`).
   - Duplicate relationship records per company are strictly prohibited via unique constraints and pre-creation validation.
   - Company profiles, users, subscription plans, and billing statuses are reused rather than duplicated.

2. **Relationship Lifecycle & Controlled State Transitions (AC-04, AC-05, AC-06):**
   - Governs states: `ACTIVE`, `AT_RISK`, `DORMANT`, `OFFBOARDED`.
   - Offboarding a relationship preserves historical interactions, support cases, billing records, and audit events without destructive cascading deletion.
   - Segmentation (`ENTERPRISE`, `MID_MARKET`, `SMB`, `STARTUP`) and Priority (`LOW`, `NORMAL`, `HIGH`, `CRITICAL`) drive operational attention without overriding security entitlements.

3. **Ownership Assignment & Historical Accountability (AC-07, AC-08):**
   - Customer-success owners must be active, eligible internal users with authorized roles (`ROLE_CUSTOMER_SUCCESS_MANAGER`, `ROLE_SUPPORT_MANAGER`, `ROLE_SUPPORT_LEAD`, `ROLE_ADMIN`).
   - Every owner reassignment logs immutable previous/new owner details, actor, timestamp, and audit rationale into `cs_relationship_ownership_history`.

4. **Internal Visibility & Note Protection (AC-10, AC-11, AC-23, AC-25):**
   - Internal notes, meeting summaries, and risks are strictly protected by server-side authorization.
   - Company users (owners, recruiters, candidates) are forbidden from accessing internal CS timelines or risk registers.
   - Sensitive investigation evidence from Trust & Safety (Modules 71–75) is never duplicated or leaked into customer-success records.

5. **Customer Objectives & Follow-Up Activities (AC-09, AC-15, AC-16):**
   - Governs structured objectives (`NOT_STARTED`, `IN_PROGRESS`, `BLOCKED`, `COMPLETED`, `CANCELLED`).
   - Follow-up activities track commitments with exact due dates and accurate overdue calculation.

6. **Health Assessment & Risk Register Foundation (AC-12, AC-13, AC-14):**
   - Classifies health (`HEALTHY`, `NEEDS_ATTENTION`, `AT_RISK`, `CRITICAL`, `UNKNOWN`) with explainable contributing factors.
   - Preserves historical assessment records across time.
   - Maintains a dedicated risk register with severities, mitigation plans, and resolution summaries.

7. **Security, Tenant Isolation & Auditor Zero-Mutation Guard (AC-21, AC-22, AC-24, AC-28):**
   - Cross-company reference tampering is strictly validated and rejected.
   - `ROLE_SUPPORT_AUDITOR` has read-only access to customer success relationships, health, and timelines, but is blocked from mutating records under the Auditor Zero-Mutation Guard.

8. **Roadmap Boundary Enforcement (AC-40, AC-41):**
   - Migration is strictly `V294_1`.
   - Zero premature code from downstream Phase 18 modules (Module 87: Onboarding & Adoption Monitoring; Module 88: Scorecards; Module 89: CSAT; Module 90: Coaching).

