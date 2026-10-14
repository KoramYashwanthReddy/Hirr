# Module 4 Implementation Handoff

## Next Target Module
**Module 4 — Verification API Contracts, DTOs & Validation Architecture**

---

## Status of Existing Architecture & Prerequisites Completed in Modules 1–3

### Completed Foundation:
1. **Persistent Data Model (Module 3)**:
   - Root `CompanyVerificationCase` with optimistic locking (`@Version`) and `VerificationWorkflowVersion` foreign key binding.
   - Stage execution instances in `VerificationStage` with JSON stage data and prerequisite evaluation.
   - Evidence metadata in `VerificationDocument` with safe storage references and MIME verification.
   - Compliance review adjudications in `VerificationReview` with separation of internal notes and customer-facing directives.
   - Append-only state transition audit trails in `VerificationAuditEvent` with correlation tokens.

2. **Workflow State Machine (Module 2)**:
   - Dynamic topological DAG sorting, cycle detection, reachability validation, and stage prerequisites.
   - Rule-based auto-review engines and Anti-Self-Approval security checks.

3. **Domain Security & Pre-Approval Policy (Module 1)**:
   - `CompanyAccessPolicyService` preventing unverified organizations from active recruitment while allowing verification onboarding.

---

## Remaining Work for Module 4

1. **Formal API Request/Response DTO Contracts**:
   - Standardize Jakarta Validation constraints (`@NotBlank`, `@Pattern`, `@Size`, `@Valid`) on all stage payload submission DTOs (e.g. GSTIN regex, CIN regex, PAN regex, domain format).
   - Implement custom composite validators for jurisdiction-specific legal registration identifiers.

2. **Structured Error & Exception Handling**:
   - Establish consistent RFC-7807 Problem Detail response structures for verification validation failures.
   - Standardize localized error messages for missing mandatory statutory fields and evidence uploads.

3. **Contract Documentation (OpenAPI / Swagger)**:
   - Annotate all verification controllers with `@Operation`, `@ApiResponse`, and `@Schema` descriptions.
   - Publish OpenAPI 3.0 specification for company onboarding and reviewer adjudication endpoints.

4. **Client SDK & API Client Harmonization**:
   - Synchronize frontend API clients (`verification.api.js` in Company Owner portal and `api.js` in Super Admin center) with strict typed DTO contracts.
