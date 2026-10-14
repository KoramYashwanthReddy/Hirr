# Module 3 — Entity Reuse Matrix

## Objective
To eliminate redundancy and prevent the creation of duplicate entities, enums, tables, repositories, or services, this matrix documents the exact disposition of all models across HirrApp's verification architecture.

---

## Complete Entity Reuse Analysis

| Component / Responsibility | Existing Class / Table | Status | Action in Module 3 | Rationale & Protection |
| :--- | :--- | :--- | :--- | :--- |
| **Tenant Organization** | `Company.java` / `companies` | Reused | Reused as-is | Authoritative identity of corporate tenant. Do not create duplicate organization entity. |
| **User & Authentication** | `User.java` / `users` | Reused | Reused as-is | Central security user entity. Do not duplicate user accounts. |
| **Tenant Membership** | `CompanyMember.java` / `company_members` | Reused | Reused as-is | Multi-tenant tenant-binding authorization. Do not create separate company-user link table. |
| **Workflow Definition** | `VerificationWorkflowDefinition.java` / `verification_workflow_definitions` | Reused (Module 2) | Reused as-is | Stable workflow identity, key, active version pointer. |
| **Workflow Version** | `VerificationWorkflowVersion.java` / `verification_workflow_versions` | Reused (Module 2) | Extended relationship | Version number, publication status, immutable snapshot. Linked to `CompanyVerificationCase`. |
| **Workflow Stage Definition** | `VerificationWorkflowStageDefinition.java` / `verification_workflow_stage_definitions` | Reused (Module 2) | Reused as-is | Stage configuration, prerequisites, required fields, validation rules. |
| **Verification Case** | `CompanyVerificationCase.java` / `company_verification_cases` | Reused & Extended | Extended with Module 3 columns | Added `@ManyToOne workflowVersion`, `decisionReason`, `finalDecisionAt`, `reopenedAt`, `reopenedBy`, `reopenedReason`. |
| **Stage Execution** | `VerificationStage.java` / `verification_stages` | Reused & Extended | Reused & Indexed | Stage runtime execution state, sequence, stageKey, stageType, status, stageData. Added index on `stage_key`. |
| **Evidence Metadata** | `VerificationDocument.java` / `verification_documents` | Reused & Extended | Extended with Module 3 columns | Added `evidenceCategory`, `validationStatus`, `isArchived`, `deletedAt`. Mapped safe references. |
| **Review Determinations** | `VerificationReview.java` / `verification_reviews` | Reused & Extended | Extended with Module 3 columns | Added `verificationStage`, `stageKey`, `decisionType`, `internalNotes`, `applicantFeedback`, `associatedEvidenceIds`. |
| **Audit Transition Log** | `VerificationAuditEvent.java` / `verification_audit_events` | Reused & Extended | Extended with Module 3 columns | Added `verificationStage`, `actorId`, `actorType`, `previousStatus`, `newStatus`, `reason`, `correlationId`. |
| **Change Requests** | `VerificationChangeRequest.java` / `verification_change_requests` | Reused | Reused as-is | Field-level correction directives requested by compliance officers. |

---

## Compatibility and Risk Prevention
1. **Zero Duplicate Tables**: No secondary `company_verification` or `audit_log` tables were introduced.
2. **Backward-Compatible Schema Migration**: All schema modifications in `schema.sql` and `SuperAdminInitializer.java` use `ALTER TABLE ... ADD COLUMN IF NOT EXISTS ...`, preserving 100% of existing historical data.
3. **Repository Methods Addition**: Added tenant-safe lookup methods to existing repositories without changing or breaking pre-existing method signatures.
