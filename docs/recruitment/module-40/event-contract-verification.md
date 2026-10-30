# Event Contract & Schema Verification

## 1. Overview

HirrApp standardizes on a CloudEvents-inspired `EventEnvelope<T>` envelope for all recruitment domain events across modules, bounded contexts, and message transports.

---

## 2. Canonical CloudEvents Envelope Structure

```json
{
  "eventId": "a7c8e9b0-1234-5678-90ab-cdef12345678",
  "eventType": "job.offer.delivered",
  "eventVersion": 1,
  "occurredAt": "2026-10-29T11:45:00.000Z",
  "producer": "recruitment-offer-service",
  "correlationId": "corr-550e8400-e29b-41d4-a716-446655440000",
  "causationId": "cause-6ba7b810-9dad-11d1-80b4-00c04fd430c8",
  "traceId": "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",
  "tenantId": 500,
  "aggregateType": "JOB_OFFER",
  "aggregateId": "808",
  "payload": {
    "offerId": 808,
    "applicationId": 101,
    "candidateUserId": 202,
    "companyId": 500,
    "offerStatus": "DELIVERED",
    "offerVersion": 1,
    "currency": "USD",
    "expiryDate": "2026-11-05T11:45:00.000Z",
    "occurredAt": "2026-10-29T11:45:00.000Z"
  },
  "metadata": {
    "ip": "127.0.0.1",
    "userAgent": "HirrApp-Web/2.0"
  }
}
```

---

## 3. Verified Event Contracts

| Event Type | Schema Version | Payload Class | Mandatory Fields | Optional Fields | Serialization Test |
| :--- | :---: | :--- | :--- | :--- | :---: |
| `application.submitted` | 1 | `ApplicationSubmittedPayload` | `applicationId`, `candidateId`, `jobPostingId`, `companyId` | `referralSource`, `notes` | **VERIFIED** |
| `application.stage.changed` | 1 | `ApplicationStageChangedPayload` | `applicationId`, `companyId`, `previousStage`, `newStage` | `rejectionReason`, `actorUserId` | **VERIFIED** |
| `job.published` | 1 | `JobPublishedPayload` | `jobId`, `companyId`, `title`, `publishedAt` | `department`, `location` | **VERIFIED** |
| `interview.scheduled` | 1 | `InterviewScheduledPayload` | `interviewId`, `applicationId`, `companyId`, `scheduledAt` | `interviewerUserId`, `interviewRound` | **VERIFIED** |
| `hiring.decision.recorded` | 1 | `HiringDecisionEventPayload` | `decisionId`, `applicationId`, `companyId`, `status` | `executiveNotes`, `approvalTier` | **VERIFIED** |
| `job.offer.delivered` | 1 | `JobOfferEventPayload` | `offerId`, `applicationId`, `companyId`, `candidateUserId`, `offerStatus` | `expiryDate`, `currency` | **VERIFIED** |
| `notification.dispatched`| 1 | `NotificationDispatchedPayload` | `notificationId`, `recipientEmail`, `templateKey` | `variables`, `deliveryRef` | **VERIFIED** |

---

## 4. Backward Compatibility & Unknown Event Ingestion

- **Contract Evolution**: Schema changes maintain backward compatibility through Jackson `@JsonIgnoreProperties(ignoreUnknown = true)` on all payload DTOs.
- **Unsupported Event Ingestion**: As verified in `test12_UnsupportedEventTypesHandledSafely()`, incoming events with unknown or futuristic event types are recorded and safely isolated without throwing uncaught exceptions or crashing consumer dispatchers.

