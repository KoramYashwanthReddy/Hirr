# Module 33 — Cross-Module Integration Report

## 1. Integration Landscape
Module 33 operates as the compliance, auditing, and governance spine of the HirrApp recruitment architecture, linking with modules across the entire platform.

---

## 2. Direct Module Interconnections

```mermaid
graph TD
    M21["Module 21: Application Lifecycle"] -->|Candidate Data & Status| M33["Module 33: Governance & Audit"]
    M24["Module 24: Hiring Decisions"] -->|Hiring Approvals| M33
    M25["Module 25: Job Offers"] -->|Compensation & Terms| M33
    M27["Module 27: Pre-Hire Verification"] -->|Verification Evidences| M33
    M28["Module 28: Communications"] -->|Correspondence Records| M33
    M29["Module 29: Transactional Outbox"] -->|Event Sourcing| M30["Module 30: Messaging & Consumers"]
    M30 -->|RecruitmentAuditProjectionConsumer| M33
    M31["Module 31: Consistency & Recovery"] -->|Saga Audit Traces| M33
    M32["Module 32: API Gateway & Access Control"] -->|Header Sanitization & RBAC| M33
```

---

## 3. Verified Cross-Module Invariants

1. **Transactional Outbox & Inbox Integration (Modules 29 & 30):**
   `RecruitmentAuditProjectionConsumer` subscribes to canonical events emitted across all preceding recruitment modules and persists structured audit log entries into `recruitment_audit_logs`.
2. **Gateway Protection (Module 32):**
   Module 32 filters (`GatewayHeaderSanitizationFilter`, `InternalServiceSecurityFilter`) scrub forged tenant or identity headers before requests reach `RecruitmentAuditAndGovernanceController`.
3. **DSAR Export Completeness:**
   Candidate export synthesizes personal data across `job_applications`, `recruitment_communications`, `pre_hire_evidence_submissions`, and `job_offers` in a single unified dossier.

