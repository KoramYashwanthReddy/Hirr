# Dynamic Job Form Reference Safety & Version Preservation

## Immutability Safeguards, Submission Snapshots & Backward Compatibility

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 16 of 50 — Scalar IDs & Domain Reference Refactor  
**Status:** Baseline Final  

---

## 1. Architectural Integrity of Dynamic Forms

The Dynamic Job Form Engine spans the boundary between job requisitions and candidate application submissions.
Module 16 strictly verified that the scalar identifier refactor does not compromise form immutability or historical submission integrity:

### 1.1 Invariants Preserved:
- **Zero Entity Joins:** `JobApplication` does NOT hold a JPA relationship to `JobFormVersion`. It records the scalar `form_version_id`.
- **Immutable Snapshot Storage:** When a candidate applies, `JobApplicationServiceImpl` captures the sanitized answer payload in `form_answers_json` (TEXT column).
- **Historical Auditability:** If recruiters subsequently modify or republish a form (e.g. creating Version 2 or 3), previously submitted applications continue to render using their immutable `form_answers_json` snapshot and Version 1 schema.
- **Runtime Decoupling:** `JobApplicationServiceImpl` accesses `DynamicJobFormService` via `ObjectProvider`, ensuring no hard compile-time or runtime lock on the form engine bean.

### 1.2 Verification Evidence:
Verified by `Module16ScalarIdAndDomainReferenceArchitectureTest.DynamicJobFormSafetyTests`:
- `testJobFormScalarReferences`: `JobForm` uses scalar `companyId` and `jobId`.
- `testJobFormVersionScalarReferences`: `JobFormVersion` uses scalar `formId` and stores `schemaJson`.
- `testJobApplicationFormSnapshots`: `JobApplication` stores scalar `formVersionId` and `formAnswersJson` snapshot.
