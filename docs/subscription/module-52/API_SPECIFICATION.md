# Module 52: Super Admin Controlled Plan Publishing REST API Specification

**Base Path:** `/api/super-admin/billing/publishing`  
**Security:** Requires `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")` with Bearer JWT Authentication.

| Method | Endpoint | Description | Request Body | Response Body |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/overview` | Aggregated publishing metrics, counts by status, and health notices. | None | `ApiResponse<PlanPublishingOverviewDto>` |
| `POST` | `/plans/{versionId}/validate` | Triggers authoritative server-side draft validation. | None | `ApiResponse<PlanValidationResultDto>` |
| `GET` | `/plans/{draftVersionId}/diff` | Computes side-by-side diff against active published version with commercial impact summary. | None | `ApiResponse<PlanVersionDiffDto>` |
| `POST` | `/plans/{versionId}/submit-approval` | Submits draft for review (`PENDING_APPROVAL`). | `{"notes": "..."}` | `ApiResponse<PlanVersionDto>` |
| `POST` | `/plans/{versionId}/approve` | Approves draft with separation of duties enforcement. | `PlanApprovalRequest` | `ApiResponse<PlanVersionDto>` |
| `POST` | `/plans/{versionId}/reject` | Rejects draft and reverts status to `DRAFT`. | `{"reason": "..."}` | `ApiResponse<PlanVersionDto>` |
| `POST` | `/plans/{versionId}/schedule` | Schedules automated publication at future timestamp. | `SchedulePublicationRequest` | `ApiResponse<PlanVersionDto>` |
| `POST` | `/plans/{versionId}/cancel-schedule` | Cancels scheduled publication and restores `VALIDATED` status. | `{"reason": "..."}` | `ApiResponse<PlanVersionDto>` |
| `POST` | `/plans/{versionId}/publish-now` | Publishes validated version immediately and invalidates cache. | None | `ApiResponse<PlanVersionDto>` |
| `POST` | `/plans/{versionId}/deprecate` | Deprecates published version (hides from new checkouts). | `{"reason": "..."}` | `ApiResponse<PlanVersionDto>` |
| `POST` | `/plans/{versionId}/retire` | Retires plan version after verifying active subscriptions. | `{"reason": "..."}` | `ApiResponse<PlanVersionDto>` |
| `GET` | `/plans/retirement-impact/{planId}` | Evaluates active subscriber counts and migration recommendations. | None | `ApiResponse<PlanRetirementImpactDto>` |
| `GET` | `/configuration` | Retrieves centralized billing configuration. | None | `ApiResponse<BillingConfigurationDto>` |
| `PUT` | `/configuration` | Updates global billing settings and logs audit trail. | `BillingConfigurationUpdateRequest` | `ApiResponse<BillingConfigurationDto>` |
| `POST` | `/scheduled-jobs/execute-due` | Manually triggers execution of due scheduled publications. | None | `ApiResponse<String>` |
