# MODULE 08: PRIVACY AND FIELD MINIMIZATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 08 — Jobs and Job Requisition Search Index  
**Date**: November 2026  

---

## 1. Internal Job Data Minimization

While job requisitions contain public market information, internal recruitment processes generate confidential hiring management data that must never be indexed or exposed to public search clients.

---

## 2. Prohibited Fields Registry

The following confidential fields are strictly prohibited from the job index:

1. **Hiring Approval Notes**: `approval_notes`, `approved_by`, `approved_at`, `approval_status`.
2. **Internal Cancellation Reasons**: `close_reason`, `cancellation_reason`, `withdrawn_by`.
3. **Internal Financials & Headcount**: `internal_budget_code`, `hiring_manager_cost_center`, `max_billing_rate`.
4. **Recruiter Evaluations**: `screening_questions`, `evaluation_rubrics`, `interviewer_notes`.
5. **System Secrets**: Passwords, hashes, authentication tokens, API credentials.

---

## 3. Multi-Layer Defense Invariants

* **Mapper Layer**: `JobSearchDocumentMapper` constructs `attributes` explicitly from validated projection properties; no reflective or auto-serialization mechanism is used.
* **Validator Layer**: `JobIndexMappingValidator` inspects both the mapping definition and document envelope case-insensitively for prohibited substrings (`approvalnotes`, `approvedby`, `closereason`, `secret`, `token`, etc.), raising a `SecurityException` upon any violation.
* **Transport Layer**: The OpenSearch mapping enforces `"dynamic": "strict"` at root and attributes levels, rejecting unmapped properties at ingestion time.

