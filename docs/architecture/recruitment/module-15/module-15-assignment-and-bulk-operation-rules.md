# Module 15 — Recruiter Assignment and Bulk Operation Rules

## 1. Recruiter Assignment Model

Application ownership and recruiter assignment link an application to an active, authorized member of the company employing the candidate.

### 1.1 Invariants & Security Guards
1. **Tenant Validation**: The assignee must be an active user affiliated with the employer company (`company_members` table).
2. **Actor Authorization**: The requesting actor must have `ASSIGN_RECRUITER` capability in the employer company.
3. **Auditability**:
   - `assigned_recruiter_id`, `assigned_at`, and `assigned_by_user_id` are persisted on `job_applications`.
   - Every assignment or unassignment appends an audit record to `application_assignment_history`.
   - An outbox event (`recruitment_pipeline.recruiter_assigned` / `unassigned`) is published.

---

## 2. Bulk Operations & Transaction Semantics

Module 15 introduces two high-throughput bulk operations:
1. `POST /api/recruiter/applications/bulk/status`: Bulk status transition.
2. `POST /api/recruiter/applications/bulk/assign`: Bulk recruiter assignment.

### 2.1 Partial-Success Semantics
In high-volume recruitment workflows, failing an entire batch because a single application is in an incompatible or terminal state degrades operational efficiency. Module 15 employs **per-application partial-success semantics**:

- Each application in the batch is evaluated and transitioned independently.
- Applications with valid transitions or assignments succeed, commit their changes, write audit history, and increment the batch `successCount`.
- Applications with validation errors, tenant mismatches, or terminal state conflicts fail independently without rolling back the valid items, recording an informative error in `AtsBulkItemResult` and incrementing `failureCount`.
- The API returns HTTP 200 with complete per-application transparency:
```json
{
  "totalRequested": 10,
  "successCount": 8,
  "failureCount": 2,
  "results": [...]
}
```

### 2.2 Rejection Safety
When performing bulk rejections, a non-blank rationale must be provided. Rejections applied to terminal applications (e.g. already `REJECTED`, `WITHDRAWN`, or `HIRED`) are cleanly caught and flagged as failures in the response item without corrupting audit history.

