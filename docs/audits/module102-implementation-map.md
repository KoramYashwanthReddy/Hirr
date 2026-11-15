# Module 102 — Implementation Map & Governance Specification
## Privacy Requests, Data Retention, Redaction & Secure Deletion
### Phase 21 — Security, Privacy & Compliance | HirrApp Ultimate Enterprise Support System

---

## 1. Scope & Frozen Roadmap Alignment
- **Module ID**: 102
- **Phase**: Phase 21 (Security, Privacy & Compliance) — Module 2 of Phase 21
- **Roadmap Position**: Module 102 of 120. Preceding modules: Module 100 (Executive Dashboards & Exports) and Module 101 (End-to-End Security Audit & Authorization Hardening) verified.
- **Strict Scope Boundaries**: Implement Module 102 only. Do NOT implement Module 103 or later. Do not rename, renumber, merge, or reorder roadmap modules.

---

## 2. Data Source Coverage Matrix

| Data Source | Audited | Supported Action | Verification Method | Operational Limitations |
|:---|:---|:---|:---|:---|
| **Support Tickets** | YES | Redact, Anonymize, Delete | Database query & TicketService | Cascades to conversations; requires dependency preservation |
| **Ticket Conversations & Notes** | YES | Redact, Anonymize | Conversation message scrub | Multi-party messages scrub personal text; keeps operational timestamp |
| **File Attachments** | YES | Secure Delete, Revoke | Storage path unlinking & DB update | Physical erasure from private file directory; hash recorded |
| **Executive Data Exports** | YES | Secure Delete, Expire | File unlinking (`<java.io.tmpdir>`) | Automatic 7-day retention expiry enforced in Module 100 |
| **Customer Feedback** | YES | Anonymize, Redact | Database score anonymization | Numeric ratings preserved for aggregate analytics; text scrubbed |
| **Audit Logs** | YES | Retain Immutable | Append-only audit table | Subject to regulatory compliance; personal identifiers masked |
| **Notifications** | YES | Delete, Redact | Notification history cleanup | In-app alerts cleared; transactional email logs retained |

---

## 3. Database Migration Specification (`V295_16`)
- Migration: `src/main/resources/db/manual/V295_16__privacy_requests_data_retention_redaction_deletion.sql`
- Tables:
  1. `support_privacy_requests`:
     - Tracks privacy request intake, identity verification, review, approval, and execution.
     - Columns: `id`, `request_id`, `requester_id`, `requester_email`, `subject_identifier`, `category`, `status`, `company_scope`, `verification_token_hash`, `is_identity_verified`, `verified_at`, `review_notes`, `reviewer_id`, `approved_by`, `approved_at`, `rejection_reason`, `discovered_records_count`, `processed_records_count`, `failed_records_count`, `failure_details`, `created_at`, `completed_at`.
     - Indexes: `idx_spr_request_id`, `idx_spr_requester_id`, `idx_spr_status`, `idx_spr_company_scope`, `idx_spr_created_at`.
  2. `support_privacy_retention_policies`:
     - Configurable retention durations, anchors, and post-retention actions.
     - Columns: `id`, `policy_id`, `policy_name`, `resource_category`, `company_scope`, `retention_duration_days`, `retention_anchor`, `post_retention_action`, `is_active`, `version`, `created_at`, `updated_at`.
     - Indexes: `idx_sprp_policy_id`, `idx_sprp_resource_category`, `idx_sprp_company_scope`.
  3. `support_privacy_legal_holds`:
     - Preservation controls preventing retention-based purges.
     - Columns: `id`, `hold_id`, `hold_name`, `target_resource_type`, `target_identifier`, `company_scope`, `reason`, `initiator_email`, `status`, `created_at`, `released_at`, `released_by`, `release_notes`.
     - Indexes: `idx_splh_hold_id`, `idx_splh_target_id`, `idx_splh_status`, `idx_splh_company_scope`.
  4. `support_privacy_audit_events`:
     - Immutable audit trail recording verification, approval, retention dry runs, executions, and hold releases.
     - Indexes: `idx_spae_event_id`, `idx_spae_request_id`, `idx_spae_company_scope`, `idx_spae_created_at`.

---

## 4. API Endpoint Contract
Base path: `/api/v1/support/privacy`

| Method | Endpoint | Security Annotation | Description |
|:---|:---|:---|:---|
| `POST` | `/api/v1/support/privacy/requests` | `@PreAuthorize("@supportSecurity.canSubmitPrivacyRequest()")` | Submit a new privacy request (self-service / admin) |
| `GET` | `/api/v1/support/privacy/requests` | `@PreAuthorize("@supportSecurity.canViewPrivacyRequests()")` | List privacy requests (caller-scoped or administrative queue) |
| `GET` | `/api/v1/support/privacy/requests/{requestId}` | `@PreAuthorize("@supportSecurity.canViewPrivacyRequests()")` | Get privacy request details & discovered data metrics |
| `POST` | `/api/v1/support/privacy/requests/{requestId}/verify-identity` | `@PreAuthorize("isAuthenticated()")` | Submit identity verification token/confirmation |
| `POST` | `/api/v1/support/privacy/requests/{requestId}/review` | `@PreAuthorize("@supportSecurity.canManagePrivacyRequests()")` | Review & approve/reject request (Auditor Guard) |
| `POST` | `/api/v1/support/privacy/requests/{requestId}/process` | `@PreAuthorize("@supportSecurity.canManagePrivacyRequests()")` | Execute approved privacy action (delete/export/redact) |
| `GET` | `/api/v1/support/privacy/discovery` | `@PreAuthorize("@supportSecurity.canManagePrivacyRequests()")` | Discover candidate personal records for a subject |
| `GET` | `/api/v1/support/privacy/policies` | `@PreAuthorize("@supportSecurity.canViewPrivacyRequests()")` | List active retention policies |
| `POST` | `/api/v1/support/privacy/policies` | `@PreAuthorize("@supportSecurity.canManageRetentionPolicies()")` | Create or update retention policy (Auditor Guard) |
| `POST` | `/api/v1/support/privacy/policies/{policyId}/evaluate` | `@PreAuthorize("@supportSecurity.canManageRetentionPolicies()")` | Run non-destructive dry-run retention eligibility evaluation |
| `POST` | `/api/v1/support/privacy/policies/{policyId}/execute` | `@PreAuthorize("@supportSecurity.canExecuteRetentionActions()")` | Execute destructive retention purge (Auditor Guard) |
| `GET` | `/api/v1/support/privacy/holds` | `@PreAuthorize("@supportSecurity.canViewPrivacyRequests()")` | List active and historical legal holds |
| `POST` | `/api/v1/support/privacy/holds` | `@PreAuthorize("@supportSecurity.canManageLegalHolds()")` | Create a new legal hold (Auditor Guard) |
| `POST` | `/api/v1/support/privacy/holds/{holdId}/release` | `@PreAuthorize("@supportSecurity.canManageLegalHolds()")` | Release a legal hold (Auditor Guard) |
| `GET` | `/api/v1/support/privacy/events` | `@PreAuthorize("@supportSecurity.canViewPrivacyAuditEvents()")` | Stream privacy audit trail records |
| `GET` | `/api/v1/support/privacy/catalog` | `@PreAuthorize("isAuthenticated()")` | Retrieve privacy invariants, request categories, and anchors |

---

## 5. Security Evaluator Hardening (`SupportSecurityEvaluator.java`)
- `canSubmitPrivacyRequest()`: Any authenticated user.
- `canViewPrivacyRequests()`: Super Admin, Admin, Support Admin, Support Manager, Support Auditor, Support Quality Auditor.
- `canManagePrivacyRequests()`: Super Admin, Admin, Support Admin (`!isAuditorPrincipal(principal)`).
- `canManageRetentionPolicies()`: Super Admin, Admin, Support Admin (`!isAuditorPrincipal(principal)`).
- `canExecuteRetentionActions()`: Super Admin, Admin, Support Admin (`!isAuditorPrincipal(principal)`).
- `canManageLegalHolds()`: Super Admin, Admin, Support Admin (`!isAuditorPrincipal(principal)`).
- `canViewPrivacyAuditEvents()`: Super Admin, Admin, Support Admin, Support Auditor, Support Quality Auditor.

