# Module 125 — Enterprise Data Privacy, Retention, Deletion & Anonymization Management
## Implementation Map & Privacy Governance Specification

**Project:** HirrApp Ultimate Enterprise Support System  
**Phase:** 25 — Enterprise Tenant Security, Advanced Isolation & Cross-Company Governance  
**Module:** 125 — Enterprise Data Privacy, Retention, Deletion & Anonymization Management  
**Catalog:** `src/main/resources/architecture/enterprise-data-privacy-retention-anonymization-catalog.json`  

---

## 1. Executive Summary & Purpose

Module 125 delivers a comprehensive enterprise data privacy, automated retention policy, safe deletion, and pseudonymization engine for HirrApp. Building upon Module 124 (Supply-Chain Security) and Module 123 (Secrets Management & Production Configuration Security), Module 125 implements end-to-end data lifecycle governance across all PII categories: user accounts, job applications, resume documents, interview evaluations, support tickets, communication messages, and security audit logs.

The architecture enforces GDPR Art 17 ("Right to Erasure") and Art 18 ("Right to Restriction"), CCPA/CPRA consumer privacy rights, SOC2 Type II privacy criteria, and ISO 27701 privacy information management standards through automated dry-run deletion plans, referential-integrity-preserving anonymization, active legal/operational retention holds, secondary storage cache/search eviction, and an immutable SHA-256 cryptographic audit ledger.

---

## 2. Invariant Traceability & Enforcement Matrix

| Invariant Code | Invariant Name | Architectural Specification | Enforcement Point |
|---|---|---|---|
| `INV-PRV-01` | Authoritative Multi-Category Personal Data Discovery & Inventory | Every personal data item (PII) is classified under explicit data categories with sensitivity tiers, storage locations, legal bases, and retention schedules across candidate profiles, job applications, resumes, evaluations, tickets, messages, and security logs. | `app_privacy_data_categories`, `DataPrivacyManagementService.getDataCategories()` |
| `INV-PRV-02` | Validated Data Lifecycle States & Transition Security | All personal records adhere to strictly controlled lifecycle states [ACTIVE, RETENTION_REVIEW, DELETION_REQUESTED, DELETION_IN_PROGRESS, RESTRICTED, ANONYMIZATION_IN_PROGRESS, DELETED, ANONYMIZED, BLOCKED_PENDING_REVIEW, RETENTION_HOLD] with state transition authorization checks. | `DataPrivacyManagementServiceImpl` state machine validator |
| `INV-PRV-03` | Configurable, Versioned Retention Policy Governance | Retention rules define precise retention windows, anchor events (CREATION_DATE, LAST_ACTIVITY, APPLICATION_CLOSED, USER_INACTIVE, TICKET_RESOLVED), and automated enforcement actions (HARD_DELETE, ANONYMIZE, ARCHIVE, FLAG_FOR_REVIEW) with immutable policy versioning. | `app_data_retention_policies` table with version tracking and tenant boundary scoping |
| `INV-PRV-04` | Verified Data Subject Request (DSR) Authentication & Tenant Boundary Scoping | All Data Subject Requests (ACCESS, EXPORT, CORRECTION, DELETION, ANONYMIZATION, RESTRICTION, REQUEST_STATUS) require verified requester identity, cryptographic verification tokens, and strict company tenant boundary isolation. | `app_privacy_requests`, `SupportSecurityEvaluator` company boundary enforcement |
| `INV-PRV-05` | Dependency-Aware Deletion Planning, Preview & Confirmation | Before any destructive deletion or anonymization, the system generates a dry-run execution plan detailing affected tables, foreign key cascades, document attachments, and dependent records, requiring authenticated operator confirmation. | `app_privacy_deletion_plans` preview engine & operator confirmation workflow |
| `INV-PRV-06` | Safe Irreversible Anonymization & Referential Integrity Preservation | When records cannot be hard deleted due to operational or reporting needs, personal identifiers are irreversibly pseudonymized while maintaining historical metrics, billing aggregates, and foreign key integrity. | Pseudonymization engine masking direct PII with deterministic tokens (`anonymized.user.<id>@hyrrapp.internal`) |
| `INV-PRV-07` | Overriding Retention Hold Governance | Active legal, regulatory, or operational holds strictly override and block all scheduled or requested deletion and anonymization actions across targeted subjects or entities. | `app_privacy_retention_holds` active hold check halting execution and marking plans `BLOCKED_BY_HOLD` |
| `INV-PRV-08` | Secondary Storage Cleanup & Cryptographic SHA-256 Audit Trail | Execution of deletion or anonymization coordinates cache invalidation, search index purges, and secondary artifact cleanup, recording every action in an immutable SHA-256 integrity-chained audit ledger. | `CacheInvalidationService`, secondary storage purge, `app_privacy_audit_ledger` with SHA-256 digests |

---

## 3. Data Categories & Sensitivity Classification

| Category Code | Category Name | Sensitivity Tier | Retention (Days) | Anonymizable | Default Storage / Entity |
|---|---|---|---|---|---|
| `USER_PROFILE` | User Account & Profile PII | `RESTRICTED_PII` | 730 | Yes | `users`, `user_profiles` |
| `JOB_APPLICATION` | Job Applications & Submissions | `CONFIDENTIAL` | 365 | Yes | `job_applications`, `candidate_stages` |
| `RESUME_DOCUMENT` | Resumes, CVs & Portfolios | `RESTRICTED_PII` | 365 | No (Must Delete File) | `attachments`, object storage (S3/GCS) |
| `INTERVIEW_EVALUATION` | Interview Evaluations & Scorecards | `CONFIDENTIAL` | 730 | Yes | `interview_feedbacks`, `scorecards` |
| `SUPPORT_TICKET` | Support Tickets & Service Inquiries | `CONFIDENTIAL` | 1095 | Yes | `support_tickets`, `ticket_messages` |
| `COMMUNICATION_MESSAGE` | Communication & Notification Logs | `CONFIDENTIAL` | 180 | Yes | `email_logs`, `notification_dispatches` |
| `AUDIT_SECURITY_LOG` | Audit & Security Access Logs | `RESTRICTED_PII` | 2555 | No (Immutable Retention) | `audit_events`, `security_logs` |

---

## 4. DSR Request Types & Lifecycle State Transitions

### 4.1 Data Subject Request (DSR) Types
1. `ACCESS`: Disclose categories and specific pieces of personal data processed.
2. `EXPORT`: Generate structured machine-readable export bundle (JSON).
3. `CORRECTION`: Update erroneous or outdated personal data fields.
4. `DELETION`: Irreversible purge of subject records according to retention rules.
5. `ANONYMIZATION`: Pseudonymize personal identifiers while retaining reporting history.
6. `RESTRICTION`: Restrict processing while maintaining records in dormant state.
7. `REQUEST_STATUS`: Query real-time status and audit evidence of privacy operations.

### 4.2 Lifecycle States
```
[ACTIVE] ──(Retention Expired)──> [RETENTION_REVIEW] ──(Policy Match)──> [DELETION_REQUESTED]
    │                                                                           │
    ├──(DSR Received)───────────────────────────────────────────────────────────┤
    │                                                                           ▼
    │                                                                [DELETION_IN_PROGRESS]
    ├──(Active Hold Detected)────────────────────────────────────────> [RETENTION_HOLD] (BLOCKED)
    │                                                                           │
    ├──(Restriction Requested)──> [RESTRICTED]                                  ├──(Hard Delete Success)──> [DELETED]
    │                                                                           │
    └──(Anonymize Requested)───> [ANONYMIZATION_IN_PROGRESS] ───────────────────└──(Anonymize Success)───> [ANONYMIZED]
```

---

## 5. Auditor Zero-Mutation Guard

In accordance with enterprise role segregation standards:
- `ROLE_SUPPORT_AUDITOR`: Read-only observer. Can view privacy metrics, view retention policies, view privacy requests, inspect deletion plans, review legal holds, and verify cryptographic audit hashes. CANNOT create/update policies, execute deletions, submit DSR requests, or create/release retention holds.
- `ROLE_SUPPORT_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`: Authorized to configure retention policies, process DSR requests, generate/execute deletion plans, and manage retention holds.

---

## 6. Verification & Automated Test Plan

1. **Frontend Acceptance Suite (`frontend/tests/module125-data-privacy.test.mjs`)**:
   - Suite 1: Catalog, Metadata & Invariants (`AC-01` to `AC-05`)
   - Suite 2: Data Category Inventory & Sensitivity Tiers (`AC-06` to `AC-10`)
   - Suite 3: Retention Policy Governance & Versioning (`AC-11` to `AC-15`)
   - Suite 4: Data Subject Requests (DSR) Processing (`AC-16` to `AC-20`)
   - Suite 5: Dependency-Aware Deletion Planning & Preview (`AC-21` to `AC-25`)
   - Suite 6: Retention Holds & Legal Override Protection (`AC-26` to `AC-30`)
   - Suite 7: Auditor Zero-Mutation Guard & Cryptographic Audit Ledger (`AC-31` to `AC-35`)
2. **Backend Unit & Integration Suite (`Module125DataPrivacyTest.java`)**:
   - 16 exhaustive scenarios validating service methods, holds blocking deletions, anonymization sanitization, policy versioning, and auditor zero-mutation enforcement.

