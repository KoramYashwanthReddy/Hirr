# Module 90 — Quality Improvement Plans, Agent Coaching & Support Process Optimization
## Architectural Invariants and Implementation Map

**Roadmap Reference**: Phase 18 (Customer Success & Quality Assurance), Module 90 of 120 (Final Module of Phase 18)  
**Status**: ACTIVE  
**Package**: `com.hyrrapp.modules.support.improvement`  
**Migration Version**: `V295_4`  

---

### 1. Invariants and Boundaries

1. **Frozen Roadmap Integrity**:
   - Module 90 owns quality improvement plans, agent coaching sessions, measurable improvement targets, action items, evidence references, follow-up assessments, and support-process improvement initiatives.
   - Modules 88 (Quality Reviews & Scorecards) and 89 (Customer Satisfaction & Repeat-Contact Analytics) are consumed as authorized evidence sources. Their engines are NOT duplicated.
   - Downstream Phase 19 (Modules 91-95) is strictly untouched.

2. **Non-Disciplinary Principle**:
   - Improvement plans and coaching sessions represent collaborative, structured improvement workflows.
   - A plan is **never automatically treated as disciplinary action or proof of employee misconduct**.
   - A single negative customer survey or a single low quality review does not automatically trigger an improvement plan.

3. **Private vs Agent-Visible Coaching Notes Isolation**:
   - Private manager coaching notes (`privateNotes`) and manager-only preparation observations are strictly restricted to coaches, managers, and admins with `canViewPrivateCoachingNotes()`.
   - Participating agents can only see `agentVisibleNotes`, discussion topics, agreed action items, and follow-up commitments.
   - Private notes are stripped from agent-facing API responses and excluded from audit logs and notifications.

4. **Separation of Duties**:
   - The creator or owner of an improvement plan cannot approve their own plan (`authorCannotApproveOwnProposal`).
   - The assigned agent cannot independently approve their own follow-up verification (`agentCannotApproveOwnVerification`).
   - Process change proposals require independent review and approval by an authorized manager or admin.

5. **Outcome Integrity & Insufficient Data Handling**:
   - Objectives cannot be marked as achieved merely because a due date passed.
   - When evidence is missing or samples are inadequate, the outcome is explicitly classified as `INSUFFICIENT_DATA` or `UNVERIFIED`.
   - Inconclusive results are **never misrepresented as verified success**.

6. **Auditor Zero-Mutation Guard**:
   - `ROLE_SUPPORT_AUDITOR` is strictly READ-ONLY across all improvement, coaching, assessment, and process optimization surfaces.
   - Auditors can inspect plans, objectives, sessions, evidence links, assessments, process proposals, and audit logs.
   - Mutating actions (`createPlan`, `approvePlan`, `scheduleCoaching`, `recordAssessment`, `createProcessProposal`, `approveProcessProposal`) are strictly blocked for auditors.

7. **Production Process Safety**:
   - Approval of a process improvement initiative does **not** automatically execute arbitrary scripts or mutate live production routing/SLA configurations. Approval records an operational mandate for controlled rollout.

---

### 2. Entity Relational Map

```
[qip_plans]
    |-- 1:N --> [qip_objectives]
    |                |-- 1:N --> [qip_actions]
    |-- 1:N --> [qip_coaching_sessions]
    |-- 1:N --> [qip_evidence_references] (Links to Module 88 QR / Module 89 CX)
    |-- 1:N --> [qip_assessments] (Before/After comparison & verification)

[qip_process_initiatives]
    |-- 1:N --> [qip_process_approvals]
    |-- 1:N --> [qip_process_rollbacks]

[qip_audit_events] (Tamper-evident audit ledger)
```

---

