# Module 33 — Security, Tenant Isolation & Emergency Audit Trail

## 1. Multi-Tenant Authorization & Isolation
In HirrApp's multi-tenant architecture, workflow rules can be scoped to a specific company or personal owner:
1. **Rule Ownership Partitioning:**
   - When a rule specifies `companyId`, the authenticated principal's company memberships are resolved via `CompanyMemberRepository`.
   - If the user does not possess an active membership in the target company, the request is rejected with `AccessDeniedException` (HTTP 403 Forbidden).
2. **Event Delivery Isolation:**
   - In `EventProcessorImpl.isRuleEligibleForEvent(...)`:
     ```java
     if (rule.getCompanyId() != null) {
         Object eventCompId = payload.get("companyId");
         if (eventCompId == null || !rule.getCompanyId().toString().equals(eventCompId.toString())) {
             return false;
         }
     }
     ```
   - Company A's automation rules can never trigger on Company B's events.
3. **Owner Scoping:**
   - Personal workflows (`companyId == null`) require `ownerUserId == event.getUserId()`.

## 2. Injection Attack Prevention
1. **Zero-AI & Zero Arbitrary Code:**
   - No dynamic expression evaluators (SpEL, Groovy, JS).
   - Condition field names and comparison operators are matched strictly against compiled whitelist sets.
2. **Secret Scrubbing:**
   - Action configuration JSON is inspected recursively up to depth 5.
   - Any property matching `secret`, `password`, `token`, `authorization`, `apikey`, or `accesskey` results in immediate `400 Bad Request`.

## 3. Emergency Audit Trail
Every emergency intervention (global kill switch toggle, action type disablement, or workflow pause) writes an immutable record to `workflow_emergency_audits`:
- `action`: e.g. `GLOBAL_CONTROL_ACTIVATED`, `ACTION_TYPE_CONTROL_DEACTIVATED`.
- `target_identifier`: Target entity (e.g., `GLOBAL`, `SEND_EMAIL`, `104`).
- `performed_by`: Email or ID of the authenticated user.
- `reason`: Mandatory justification supplied by the operator.
- `timestamp`: UTC timestamp of the action.
- `ip_address`: Remote IP address of the request origin.

