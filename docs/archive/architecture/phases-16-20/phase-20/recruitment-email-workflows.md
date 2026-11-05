# Module 20 — Recruitment Email Workflows

## 1. Application Workflows

Implemented in [`NotificationEmailWorkflowOrchestrator`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/workflow/NotificationEmailWorkflowOrchestrator.java) and [`NotificationDomainEventConsumer`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-notification-service/src/main/java/com/hyrrapp/notification/service/NotificationDomainEventConsumer.java):

1. **Application Submitted (`WF_REC_APPLICATION_SUBMITTED` / `APPLICATION_CREATED`)**:
   - Confirms candidate application submission for `jobTitle` at `companyName`.
   - Uses canonical template `tpl-application-update-v1` (resolving the active `PUBLISHED` version from Module 19).
2. **Application Status Changed (`WF_REC_APPLICATION_STATUS_CHANGED` / `APPLICATION_STATUS_CHANGED`)**:
   - Notifies the candidate of candidate-visible pipeline transitions (e.g., `APPLIED` -> `SHORTLISTED`, `INTERVIEW`, `OFFERED`, `REJECTED`).
   - **No-Op Transition Suppression**: When `previousState` equals `newState` (case-insensitive), the orchestrator suppresses the workflow with `workflowDeliveryStatus = SUPPRESSED_NO_OP_TRANSITION` so duplicate saves never spam candidates.
   - **Confidential Field Stripping**: Automatically strips `internalNotes`, `internalEvaluation`, `recruiterNotes`, `recruiterPrivateComment`, and `privateAssessment` before template rendering or notification persistence, recording all stripped keys in `strippedConfidentialFields`.

---

## 2. Interview Scheduling, Rescheduling, Cancellation & Reminder Workflows

1. **Interview Scheduled (`WF_REC_INTERVIEW_SCHEDULED` / `INTERVIEW_CREATED`)**:
   - Includes explicit `scheduledTime` and `timezone` (e.g., `2026-11-15T14:00:00Z (Asia/Kolkata)`), `interviewFormat`, `jobTitle`, and `companyName`.
   - Strips private interviewer notes (`interviewerNotes`, `interviewerSecretNotes`).
2. **Interview Rescheduled (`WF_REC_INTERVIEW_RESCHEDULED` / `INTERVIEW_RESCHEDULED`)**:
   - **Stale Schedule Suppression**: Tracks the high-water `aggregateVersion` per interview aggregate (`RECRUITMENT_INTERVIEWS:<aggregateId>`). If an out-of-order reschedule event with an older `aggregateVersion` arrives after a newer version has already been processed, the stale event is suppressed with `workflowDeliveryStatus = SUPPRESSED_STALE_EVENT`.
3. **Interview Cancelled (`WF_REC_INTERVIEW_CANCELLED` / `INTERVIEW_CANCELLED`)**:
   - Strips internal-only cancellation notes (`internalCancellationReason`, `confidentialReason`) while communicating the cancellation clearly to the candidate.
4. **Interview Reminder (`WF_REC_INTERVIEW_REMINDER` / `INTERVIEW_REMINDER`)**:
   - Uses `tpl-calendar-reminder-v1` under `CommunicationPurpose.SCHEDULE_AND_REMINDER`, honoring candidate reminder preferences.

