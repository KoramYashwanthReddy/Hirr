# Module 18 — Frontend Integration Report

## 1. Scope & Objective

This report documents the vanilla JavaScript client integration, API client adapters, and recruiter UI wiring for recruitment task assignments, workflow summaries, and SLA metrics.

---

## 2. Frontend File Structure & Assets

The client integration lives under:
- `src/main/resources/static/app/recruiter/tasks/`:
  * `tasks.api.js`: Complete client adapter for Module 18 endpoints and legacy fallback methods.
  * `tasks.js`: UI controller for rendering task lists, priority badges, deadlines, and action dialogs.
  * `tasks.html`: ATS task management template.
  * `tasks.css`: Styling for SLA indicators, overdue alerts, and reassignment modals.

---

## 3. Client API Methods in `tasks.api.js`

```javascript
import { apiClient } from '/js/core/api-client.js';

export const tasksApi = {
    // 1. Fetch personal tasks
    async getMyRecruitmentTasks(status = null, page = 0, size = 20) { ... },

    // 2. Fetch company-wide recruitment tasks
    async getCompanyRecruitmentTasks(companyId, status = null, page = 0, size = 20) { ... },

    // 3. Assign task to reviewer
    async assignRecruitmentTask(companyId, taskRequest) { ... },

    // 4. Update task status (e.g. IN_PROGRESS, COMPLETED)
    async updateRecruitmentTaskStatus(taskId, companyId, status, notes) { ... },

    // 5. Reassign task
    async reassignRecruitmentTask(taskId, companyId, reassignRequest) { ... },

    // 6. Cancel task with reason
    async cancelRecruitmentTask(taskId, companyId, reason) { ... },

    // 7. Scan overdue tasks
    async scanOverdueTasks(companyId) { ... },

    // 8. Pipeline workflow summary metrics
    async getWorkflowSummary(companyId) { ... },

    // 9. SLA compliance and speed metrics
    async getSlaMetrics(companyId) { ... },

    // 10. Rules catalog and workflow automation trigger
    async getWorkflowRules(companyId) { ... },
    async executeWorkflowAction(applicationId, companyId, actionRequest) { ... }
};
```

---

## 4. UI Rendering Guidelines

1. **Overdue Task Indicators**:
   When `task.isOverdue == true`, render a distinct warning badge (`class="badge-danger"` or `"badge-overdue"`) to prioritize immediate recruiter action.
2. **Reassignment Dialog**:
   Provides role dropdown and teammate selection with optional deadline adjustment.
3. **Workflow Summary Bar**:
   Displays active tasks count, pending screening count, and SLA adherence percentage in the recruiter header toolbar.

