# Module 15 — Pipeline State and Lifecycle Integration

## 1. Lifecycle Engine as the Single Source of Truth

A critical mandate of Module 15 is that the ATS and pipeline board must not maintain competing application status rules or execute direct entity mutations.

All state movements—whether initiated from the ATS table, the pipeline Kanban board, or bulk actions—route directly through `ApplicationLifecycleEngine.executeTransition(...)` established in Module 14.

```
       [ATS Workspace / Kanban Board / Bulk Actions]
                             |
                             v
              [RecruiterJobApplicationController]
                             |
                             v
                      [AtsServiceImpl]
                             |
                             v
              [ApplicationLifecycleEngine]
                 /           |          \
                v            v           v
          [Validate RBAC] [Preconditions] [Optimistic Version]
                             |
                             v
                [job_applications UPDATE]
                             |
                             v
             [application_status_history INSERT]
                             |
                             v
                   [outbox_events INSERT]
```

---

## 2. Refactoring of Legacy Stage Movements

Prior to Module 15, `RecruitmentPipelineServiceImpl.moveApplicationStage` directly modified the application status and saved the entity.

In Module 15, `RecruitmentPipelineServiceImpl` delegates stage transitions to `ApplicationLifecycleEngine`:
```java
if (applicationLifecycleEngine != null) {
    ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
            .applicationId(appId)
            .targetStatus(targetStatus)
            .reason(request.getReason())
            .notes(request.getNotes())
            .expectedVersion(request.getExpectedVersion())
            .actorEmail(userEmail)
            .build();
    return applicationLifecycleEngine.executeTransition(cmd);
}
```

This guarantees:
1. **Canonical State Enforcement**: Only the 8 canonical statuses (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`) are processed.
2. **Terminal State Immutability**: Any attempt to move out of `HIRED`, `REJECTED`, or `WITHDRAWN` throws `InvalidApplicationStatusTransitionException` (HTTP 409 Conflict).
3. **Mandatory Rationale on Rejection**: Rejections require a valid rationale.
4. **Optimistic Locking**: Prevents lost updates when two team members move cards simultaneously.

