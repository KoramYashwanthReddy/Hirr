# Module 28: Candidate, Recruiter & Interview Communication Management
## Event Integration & Idempotency

### 1. Event-Driven Architecture
Recruitment communication operates on decoupled asynchronous event delivery. System operations publish standard Spring application domain events. The `RecruitmentCommunicationEventListener` captures these events after the originating database transaction successfully commits.

```java
@Component
@RequiredArgsConstructor
public class RecruitmentCommunicationEventListener {

    private final RecruitmentCommunicationService communicationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInterviewScheduled(InterviewScheduledEvent event) {
        communicationService.handleInterviewEvent(event.getInterviewId(), CommunicationCategory.INTERVIEW_INVITATION, null);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInterviewRescheduled(InterviewRescheduledEvent event) {
        communicationService.handleInterviewEvent(event.getInterviewId(), CommunicationCategory.INTERVIEW_SCHEDULE_CHANGE, null);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInterviewCancelled(InterviewCancelledEvent event) {
        communicationService.handleInterviewEvent(event.getInterviewId(), CommunicationCategory.INTERVIEW_CANCELLATION, null);
    }
}
```

---

### 2. Multi-Tier Idempotency Architecture
Communication systems in enterprise recruiting face dual delivery hazards: network retransmissions, message broker at-least-once delivery duplicates, and recruiter double-clicks.

Module 28 employs a strict two-tier idempotency guard:

#### Tier 1: Application-Level Deduplication
Every request or event can specify an `idempotencyKey`. The `RecruitmentCommunicationService` performs an indexed lookup before processing:
```java
if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
    Optional<RecruitmentCommunication> existing = communicationRepository.findByIdempotencyKey(request.getIdempotencyKey());
    if (existing.isPresent()) {
        log.info("Idempotent replay detected for communication key: {}", request.getIdempotencyKey());
        return mapToDto(existing.get());
    }
}
```

#### Tier 2: Database Unique Constraint
The database table `recruitment_communications` contains a unique index on `idempotency_key`:
```sql
CREATE UNIQUE INDEX idx_rc_idempotency_key ON recruitment_communications(idempotency_key);
```
Even if concurrent worker threads race to insert duplicate notifications, the PostgreSQL engine rejects the second transaction, ensuring zero duplicate messages reach candidate inboxes.

---

### 3. Canonical Key Formats
- Application Status: `notif-app-status-{appId}-{toStatus}`
- Interview Invitation: `notif-interview-invitation-{interviewId}`
- Interview Rescheduled: `notif-interview-reschedule-{interviewId}-{timestamp}`
- Interview Cancelled: `notif-interview-cancel-{interviewId}`
- Recruiter Direct Message: User-provided UUID via `X-Idempotency-Key` or `idempotencyKey` JSON attribute.

