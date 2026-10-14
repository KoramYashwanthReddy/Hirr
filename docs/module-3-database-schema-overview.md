# Module 3 — Database Schema Overview: Company Verification & Onboarding

## Executive Summary
This document provides the authoritative architectural overview of the persistent data model governing HirrApp's Company Verification and Onboarding System implemented under **Module 3: Company Verification Database Models & PostgreSQL Migrations**.

The data model builds upon the domain architecture audited in Module 1 and the configurable workflow state machine designed in Module 2. It persists the verification case lifecycle, workflow version bindings, stage execution states, cryptographically verified evidence documents, compliance review adjudications, and append-only audit histories while strictly maintaining tenant data isolation.

---

## High-Level Schema Architecture

The persistent verification subsystem spans 8 authoritative tables partitioned into four logical layers:

```
+-----------------------------------------------------------------------------------+
|                           1. TENANT & ACTOR IDENTITY                              |
|   companies (Table 15)  <----+----+----  users (Table 2)                          |
|                              |    |                                               |
|                              |    +----  company_members (Table 16)               |
+------------------------------|----------------------------------------------------+
                               |
+------------------------------|----------------------------------------------------+
|                              |  2. WORKFLOW DEFINITION & VERSIONING               |
|                              |  verification_workflow_definitions (Table 42)      |
|                              |         | 1:N                                      |
|                              |  verification_workflow_versions (Table 43) <----+  |
|                              |         | 1:N                                   |  |
|                              |  verification_workflow_stage_definitions (T44)  |  |
+------------------------------|-------------------------------------------------|--+
                               |                                                 |
+------------------------------v-------------------------------------------------|--+
|                           3. VERIFICATION CASE & EXECUTION                     |  |
|   company_verification_cases (Table 36) ---------------------------------------+  |
|         | 1:N                                                                     |
|   verification_stages (Table 37)                                                  |
+---------|-------------------------------------------------------------------------+
          |
+---------v-------------------------------------------------------------------------+
|                           4. EVIDENCE, REVIEWS & COMPLIANCE AUDIT                 |
|   verification_documents (Table 38)     --> Statutory safe evidence references    |
|   verification_reviews (Table 39)       --> Reviewer adjudications & feedback     |
|   verification_audit_events (Table 40)  --> Append-only transition audit log      |
+-----------------------------------------------------------------------------------+
```

---

## Architectural Principles & Guarantees

1. **Single Authoritative Company Identity**: Every case directly references the tenant primary key in `companies(id)`. Multiple legal profiles or sub-organizations map to one root corporate tenant.
2. **Deterministic Version Binding**: Each `company_verification_case` holds a foreign key reference to `verification_workflow_versions(id)`. When workflow administrators publish new workflow iterations, existing inflight cases remain governed by their locked, immutable workflow version unless explicitly migrated through authorized policy.
3. **Optimistic Locking Integrity**: Root case entities utilize `@Version` column locking (`version BIGINT DEFAULT 0`) to prevent concurrent modification collisions and race conditions during simultaneous compliance reviews and applicant resubmissions.
4. **Append-Only Compliance History**: Audit events in `verification_audit_events` and reviewer determinations in `verification_reviews` are immutable append-only structures. No historical record is casually overwritten upon state transition.
5. **Separation of Evidence Storage & Metadata**: Uploaded statutory certificates are stored in private secure object storage. Entities store only safe metadata (checksum SHA-256, storage reference, detected MIME type, file size, validation status). Direct binary storage in database columns is forbidden.
6. **Strict Tenant Isolation**: All queries accessing verification cases, stages, documents, reviews, and audit events require company-scoped filtering (`company_id`). Cross-tenant visibility is blocked at both repository and service layers.
