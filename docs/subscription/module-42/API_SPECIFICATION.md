# REST API Specification: Payment Fraud Signals & Risk Operations

Base Paths:
- `/api/v1/billing/admin/risk`
- `/api/super-admin/billing/risk`

Authorization: `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`

---

## 1. Overview & Operational Telemetry
- `GET /overview`
  - Response: `ApiResponse<RiskOverviewMetricsDto>`
  - Attributes: `totalAssessments`, `assessmentsLow`, `assessmentsMedium`, `assessmentsHigh`, `assessmentsCritical`, `casesOpen`, `casesInReview`, `casesEscalated`, `casesResolved`, `blocksApplied`, `manualReviewsRequired`, `avgProcessingDurationMs`.

---

## 2. Risk Assessments
- `POST /assessments/evaluate`
  - Body: `RiskAssessmentRequest` (`assessmentType`, `subjectType`, `subjectId`, `amount`, `currency`, `billingAccountId`, etc.)
  - Response: `ApiResponse<RiskAssessmentResultDto>`
- `GET /assessments?page=0&size=20&billingAccountId=&category=&decision=`
  - Response: `ApiResponse<Page<RiskAssessmentResultDto>>`
- `GET /assessments/{assessmentId}`
  - Response: `ApiResponse<RiskAssessmentResultDto>`

---

## 3. Human Review Cases
- `GET /cases?page=0&size=20&status=&severity=`
  - Response: `ApiResponse<Page<RiskCaseDto>>`
- `GET /cases/{caseId}`
  - Response: `ApiResponse<RiskCaseDetailDto>` (case details, assessment with signals, timeline events)
- `POST /cases/{caseId}/assign`
  - Body: `AssignReviewerRequest` (`assignedReviewer`, `notes`)
  - Response: `ApiResponse<RiskCaseDto>`
- `POST /cases/{caseId}/notes`
  - Body: `AddCaseNotesRequest` (`notes`)
  - Response: `ApiResponse<RiskCaseDto>`
- `POST /cases/{caseId}/escalate`
  - Body: `EscalateCaseRequest` (`reason`, `notes`)
  - Response: `ApiResponse<RiskCaseDto>`
- `POST /cases/{caseId}/resolve`
  - Body: `ResolveCaseRequest` (`resolution`, `resolutionReason`, `notes`)
  - Response: `ApiResponse<RiskCaseDto>`

---

## 4. Policy Management
- `GET /policies` -> List all policies
- `GET /policies/active` -> Active published policy
- `GET /policies/{policyId}` -> Policy by ID
- `POST /policies` -> Create policy in `DRAFT`
- `PUT /policies/{policyId}` -> Update thresholds / rule configs
- `POST /policies/{policyId}/publish` -> Transition to `PUBLISHED`
- `POST /policies/{policyId}/retire` -> Transition to `RETIRED`
- `POST /policies/{policyId}/validate` -> Validate threshold ordering
