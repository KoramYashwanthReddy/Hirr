# Module 1: Domain Architecture Document
## HirrApp — Company Verification & Onboarding System

This document outlines the architectural boundaries, domain aggregates, entities, and lifecycle events governing the Company Verification system.

---

### 1. Domain Aggregate Boundaries

The Company Verification subsystem is structured into 9 core domain boundaries:

```
+---------------------------------------------------------------------------------------+
|                                    HIRRAPP DOMAIN                                      |
+---------------------------------------------------------------------------------------+
                                           |
                                           v
+------------------------+       1:N       +------------------------+
|    COMPANY IDENTITY    |---------------->|   COMPANY MEMBERSHIP   |
| (Company Entity, Org)  |                 | (User & Role Binding)  |
+------------------------+                 +------------------------+
            | 1:N
            v
+------------------------+       1:N       +------------------------+
|   VERIFICATION CASE    |---------------->|   VERIFICATION STAGE   |
| (Lifecycle Aggregate)  |                 | (Progressive Steps)    |
+------------------------+                 +------------------------+
      | 1:N              | 1:N                          | 1:N
      v                  v                              v
+----------------+ +----------------+            +--------------------+
|  VERIFICATION  | | REVIEW DECISION|            |   ACCESS POLICY    |
|    EVIDENCE    | | (Hirr Reviewer)|            | (Feature Gates:    |
| (Doc Metadata) | +----------------+            | Pre-Approval Block)|
+----------------+                               +--------------------+
      |                  |                              |
      +--------+---------+------------------------------+
               |
               v
+-------------------------------------------------------------------+
|                        COMMUNICATION & AUDIT                      |
| (Verification Messages, Clarification Requests, Audit Log Trail)  |
+-------------------------------------------------------------------+
```

#### Aggregate Responsibilities

1. **Company Identity (`Company`)**:
   - Authoritative record of the organization on HirrApp.
   - Holds company registration number, tax identifier, legal name, website, and verification status (`NOT_STARTED`, `DRAFT`, `SUBMITTED`, `UNDER_REVIEW`, `ACTION_REQUIRED`, `APPROVED`, `REJECTED`, `SUSPENDED`).
2. **Company Membership (`CompanyMember`)**:
   - Represents the relationship between an authenticated `User` and a `Company`.
   - Associates tenant-scoped roles (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`).
   - Serves as the first-line boundary for multi-tenant data isolation.
3. **Verification Case (`CompanyVerificationCase`)**:
   - Root aggregate for a specific verification cycle.
   - Maintains submission timestamps, review deadlines, current workflow state, reviewer assignments, and overall completion percentage.
4. **Verification Stage (`VerificationStage`)**:
   - Discrete, sequential milestone within a verification case.
   - Standard 6-stage catalog:
     1. `REGISTRATION`: Corporate email verification & account ownership.
     2. `COMPANY_INFORMATION`: Legal entity registration, trade name, tax ID.
     3. `BUSINESS_PROFILE`: Industry, operating address, company size, physical presence.
     4. `DOCUMENT_VERIFICATION`: Certificate of incorporation, tax clearance, proof of address.
     5. `DOMAIN_VERIFICATION`: DNS TXT record or HTML meta tag corporate domain proof.
     6. `FINAL_REVIEW`: Hirr compliance officer review and formal adjudication.
5. **Verification Evidence (`VerificationDocument`)**:
   - Metadata for submitted proof documents.
   - Holds storage key, SHA-256 content checksum, MIME type whitelist validation status, and ClamAV virus scan certification.
   - Raw binary files are stored in private S3/blob storage, never as raw database BLOBs.
6. **Review Decisions (`VerificationReview`)**:
   - Records decisions made by authorized Hirr reviewers (`APPROVE`, `REJECT`, `REQUEST_CHANGES`).
   - Captures reviewer user ID, stage key, audit notes, internal comments, and customer-facing feedback.
7. **Communication (`VerificationChangeRequest` / Messages)**:
   - Direct two-way clarification channel between applicant company and Hirr reviewers.
   - Tracks requested corrections, reviewer notes, and company responses.
8. **Access Policy (`CompanyAccessPolicyService`)**:
   - Real-time policy evaluation determining which platform features are accessible.
   - Enforces pre-approval restriction rules (e.g. `POST_JOBS`, `SEND_OFFERS` blocked until `APPROVED`).
9. **Audit Trail (`VerificationAuditEvent`)**:
   - Tamper-evident log of all verification events, state transitions, reviewer decisions, and document downloads.
   - Captures `actor_id`, `actor_role`, `ip_address`, `event_type`, `old_state`, `new_state`, and `payload_hash`.

---

### 2. Transaction & Aggregate Boundaries
- **Case State Transitions**: Managed by `CompanyWorkflowEngineService` inside `@Transactional` boundaries. Updates to `CompanyVerificationCase` atomically update `Company.verification_status` when reaching terminal states (`APPROVED`, `REJECTED`, `SUSPENDED`).
- **Audit Consistency**: Audit records are written within the same transaction or asynchronously via transactional outbox to ensure that no state change occurs without an audit record.
- **Optimistic Locking**: Verification cases use `@Version private Long version;` to prevent concurrent overwrite collisions between multiple reviewers or applicants.
