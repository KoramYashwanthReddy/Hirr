# Input Validation & Mass-Assignment Prevention

## 1. Threat Definition
Mass assignment occurs when an attacker includes unauthorized entity fields (e.g., `role`, `status`, `approved`, `companyId`, `salary`) in an HTTP request payload, which are then blindly mapped to persistent entities by backend frameworks.

---

## 2. Prevention Strategy: Strict DTO Segregation

HirrApp strictly enforces DTO segregation between API request contracts and domain persistence models:

1. **Explicit Ingestion Contracts**: Controllers accept dedicated request DTOs (`JobCreateRequest`, `OfferCreateRequest`, `ApplicationDecisionRequest`) rather than JPA entities.
2. **Read-Only Jackson Bindings**: Sensitive fields in response DTOs are annotated with `@JsonProperty(access = Access.READ_ONLY)`.
3. **Explicit Parameter Mapping**: Services map permitted fields from DTOs to entities using explicit builders or mapstruct mappers.

---

## 3. Empirical Verification Results

In `RecruitmentSecurityAndTenantIsolationVerificationTest`:
- `testMassAssignmentOfferStatusTamperingPrevented`:
  - Recruiter submits `OfferCreateRequest` containing `"status": "ACCEPTED"` and `"approved": true`.
  - The created offer entity is persisted with `status = DRAFT` and `approved = false`.
  - The client's forged status fields were completely ignored by the backend mapper.\n