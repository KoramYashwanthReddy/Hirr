# Module 28: Candidate, Recruiter & Interview Communication Management
## Communication Domain Model

### 1. Domain Entities & Relationships

```
┌───────────────────────────────────────┐
│   RecruitmentCommunicationTemplate    │
├───────────────────────────────────────┤
│ id: Long (PK)                         │
│ companyId: Long (Nullable for system) │
│ templateKey: String (100)             │
│ templateName: String (200)            │
│ category: CommunicationCategory       │
│ channel: CommunicationChannel         │
│ subjectTemplate: String (255)         │
│ bodyTemplate: String (TEXT)           │
│ supportedVariables: String (500)      │
│ version: Integer                      │
│ isActive: Boolean                     │
│ isSystemDefault: Boolean              │
└──────────────────┬────────────────────┘
                   │ 1
                   │ references templateKey
                   │ *
┌──────────────────▼────────────────────┐          1 ┌───────────────────────────────────────┐
│       RecruitmentCommunication        │───────────<│RecruitmentCommunicationDeliveryAttempt│
├───────────────────────────────────────┤            ├───────────────────────────────────────┤
│ id: Long (PK)                         │            │ id: Long (PK)                         │
│ companyId: Long (FK)                  │            │ communication: RecruitmentCommunication│
│ applicationId: Long (FK)              │            │ companyId: Long                       │
│ candidateId: Long (FK -> User)        │            │ attemptNumber: Integer                │
│ senderUserId: Long (FK -> User)       │            │ channel: CommunicationChannel         │
│ senderType: CommunicationSenderType   │            │ attemptedAt: LocalDateTime            │
│ senderName: String (150)              │            │ deliveryStatus: CommunicationDelivery │
│ recipientUserId: Long (FK -> User)    │            │ providerMessageId: String (255)       │
│ recipientEmail: String (150)          │            │ providerResponse: String (1000)       │
│ recipientName: String (150)           │            │ errorMessage: String (TEXT)           │
│ channel: CommunicationChannel         │            │ isResend: Boolean                     │
│ category: CommunicationCategory       │            │ actorUserId: Long (FK -> User)        │
│ subject: String (255)                 │            │ createdAt: LocalDateTime              │
│ content: String (TEXT)                │            └───────────────────────────────────────┘
│ templateKey: String (100)             │
│ deliveryStatus: CommunicationDelivery │
│ relatedInterviewId: Long (FK)         │
│ relatedOfferId: Long (FK)             │
│ relatedPreHireCaseId: Long            │
│ isCandidateFacing: Boolean            │
│ isConfidential: Boolean               │
│ readAt: LocalDateTime                 │
│ failureReason: String (1000)          │
│ retryCount: Integer                   │
│ maxRetries: Integer                   │
│ nextRetryAt: LocalDateTime            │
│ idempotencyKey: String (255, Unique)  │
│ createdAt: LocalDateTime              │
│ updatedAt: LocalDateTime              │
└───────────────────────────────────────┘
```

---

### 2. Domain Enums

#### 2.1. `CommunicationCategory`
- `APPLICATION_STATUS`: Status progression notifications (applied, shortlisted, reviewed, rejected).
- `INTERVIEW_INVITATION`: Initial interview round invitation with times and meeting mode.
- `INTERVIEW_SCHEDULE_CHANGE`: Reschedule notification when start/end times or interviewers change.
- `INTERVIEW_CANCELLATION`: Notice when an interview round is cancelled.
- `INTERVIEW_REMINDER`: Pre-interview reminder (e.g. 24h or 1h before start).
- `OFFER_NOTIFICATION`: Formal job offer delivery notice with compensation summary.
- `OFFER_REMINDER`: Notification prior to offer expiration.
- `OFFER_NEGOTIATION`: Notification when candidate requests revised terms.
- `PRE_HIRE_VERIFICATION`: Initial pre-hire onboarding and background check initiation notice.
- `PRE_HIRE_ADDITIONAL_INFO`: Request for missing evidence or additional documentation.
- `FINAL_HIRING_CONFIRMATION`: Final employment authorization and onboarding confirmation notice.
- `GENERAL_CORRESPONDENCE`: Ad-hoc recruiter-to-candidate messaging and candidate replies.

#### 2.2. `CommunicationChannel`
- `IN_APP`: Dispatch exclusively to candidate/recruiter web in-app notification center.
- `EMAIL`: Dispatch exclusively to user's registered corporate/personal email.
- `BOTH`: Dispatch simultaneously to both in-app and email channels.

#### 2.3. `CommunicationDeliveryStatus`
- `PENDING`: Created and queued for dispatch.
- `SENT`: Successfully passed to outbound channel handlers.
- `DELIVERED`: Confirmed delivered by internal notification center or email gateway.
- `FAILED`: Delivery attempt encountered an error.
- `CANCELLED`: Cancelled due to candidate opt-out or recruiter revocation.
- `BOUNCED`: Delivery rejected by downstream mail server.

#### 2.4. `CommunicationSenderType`
- `RECRUITER`: Explicitly initiated by an authorized recruiter or hiring team member.
- `CANDIDATE`: Reply submitted by the candidate from candidate portal.
- `SYSTEM`: Event-driven automated notifications triggered by lifecycle state changes.

