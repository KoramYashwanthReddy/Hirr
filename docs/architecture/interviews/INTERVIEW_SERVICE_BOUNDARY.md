# INTERVIEW SERVICE BOUNDARIES & DATA OWNERSHIP

**Module:** 32 of 50 — Interview Service Foundation, Lifecycle & Evaluation  
**Architecture Standard:** HirrApp Enterprise Microservices  
**Date:** 2026-10-25  

---

## 1. Domain Ownership Principle

The Interview Service (`hyrrapp-interview-service`) holds **single-writer authority** over interview records, interview participants, interviewer assignments, status history audit trails, and interview evaluations/scorecards.

```
+---------------------------------------------------------------------------------+
|                           INTERVIEW SERVICE (Port 8089)                         |
|                                                                                 |
|  [ Interview ]             [ InterviewParticipant ]   [ InterviewEvaluation ]   |
|  - Lifecycle State         - Assigned Role            - Scores (1-5)            |
|  - Scheduled Time/Duration - Invitation Status        - Overall Score           |
|  - Timezone / Meeting Link - Assigned Timestamp       - Recommendation          |
|  - Optimistic Lock Version                            - Strengths / Feedback    |
|                                                                                 |
|  [ InterviewStatusHistory ]                           [ InterviewOutboxEvent ]  |
|  - Audit Log of State Changes                         - Kafka Domain Events     |
+---------------------------------------------------------------------------------+
           |                                                      |
    Scalar IDs (Long)                                      Kafka Events
           |                                                      |
           v                                                      v
  [ External Services ]                                 [ Notification Service ]
  - Company (companyId)                                 - interview.scheduled.v1
  - Applications (applicationId)                        - interview.rescheduled.v1
  - IAM (userId, candidateId)                           - interview.completed.v1
  - Jobs (jobId)                                        - interview.feedback_submitted.v1
```

---

## 2. Decoupling Rules

1. **Zero Cross-Service JPA Relationships:** Entities in `hyrrapp-interview-service` contain zero `@ManyToOne`, `@OneToMany`, or `@ManyToMany` associations to external classes (`User`, `JobApplication`, `Company`, `CalendarEvent`).
2. **Scalar Linkage:** External entities are referenced strictly through scalar IDs (`Long companyId`, `Long workspaceId`, `Long applicationId`, `Long candidateId`, `Long userId`).
3. **Database-Per-Service:** Interview data resides in its own isolated schema/database, accessed solely through the Interview Service.\n