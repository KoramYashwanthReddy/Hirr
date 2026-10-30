# Module 18 — Security & Tenant Isolation Report

## 1. Scope & Objective

This report documents the security posture, authentication flows, role authorization boundaries, and multi-tenant isolation controls governing Module 18.

---

## 2. Multi-Tenant Isolation Enforcement

Multi-tenancy in HirrApp is enforced through a strict defense-in-depth model:

1. **User Membership Verification**:
   - `resolveUserCompanyId`: Validates that the authenticated `UserPrincipal` belongs to an active membership in the target company (`companyMemberRepository.findByUserId(user.getId())`).
   - If an explicit `companyId` is passed, the system verifies that the caller actually possesses an active membership for that specific tenant.
   - Non-members are rejected immediately with `UnauthorizedException` (HTTP 403).

2. **Entity Tenant Scoping**:
   - Every `JobApplication` has a mandatory `company_id`.
   - Every `RecruitmentTaskAssignment` has a mandatory `company_id`.
   - Before executing assignment, status modification, reassignment, cancellation, or automated workflow action, the engine asserts:
     ```java
     if (!companyId.equals(task.getCompanyId())) {
         throw new UnauthorizedException("Access denied: task does not belong to specified company");
     }
     ```
   - Attempts to access or mutate tasks across companies fail deterministically.

---

## 3. Role-Based Access Control (RBAC)

The endpoints and service methods require specific authorities:
- **`RECRUITER`**: Create and reassign screening tasks; trigger workflow actions; view SLA metrics.
- **`HIRING_MANAGER`**: Receive second-opinion tasks; conduct and log interview evaluations; reassign tasks.
- **`INTERVIEWER`**: Complete assigned interview evaluation tasks.
- **`COMPANY_ADMIN` / `COMPANY_OWNER`**: Global control across company tasks, assignments, and workflow rules.
- **`ADMIN` / `SUPER_ADMIN`**: Platform-level oversight and audit inspection.

---

## 4. Audit Trail & Non-Repudiation

All state modifications are recorded in `SuperAdminAuditLog`:
- Task assigned: `ASSIGN_RECRUITMENT_TASK`
- Task status updated: `UPDATE_TASK_STATUS`
- Task reassigned: `REASSIGN_RECRUITMENT_TASK`
- Task cancelled: `CANCEL_RECRUITMENT_TASK`
- Overdue tasks scanned: `SCAN_OVERDUE_TASKS`
- Workflow action executed: `EXECUTE_WORKFLOW_ACTION`

Logs capture the actor email, actor user ID, tenant ID, target entity ID, and timestamp.

