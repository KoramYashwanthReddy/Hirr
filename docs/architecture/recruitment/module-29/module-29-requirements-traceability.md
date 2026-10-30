# Module 29: Requirements Traceability Matrix

## 1. Traceability Matrix

| Requirement ID | Requirement Description | Implementation Location | Verification Test |
| :--- | :--- | :--- | :--- |
| **REQ-29-01** | Reuse existing outbox infrastructure without creating a duplicate system | `com.hyrrapp.modules.automation.entity.OutboxEvent`, `TransactionalOutboxService` | `TransactionalOutboxRecordingTests` |
| **REQ-29-02** | Add canonical recruitment event types to `EventType` | `EventType.java` (lines 107-130) | `shouldRegisterAllRecruitmentEventsInCatalog` |
| **REQ-29-03** | Map recruitment events to authoritative destination topics | `OutboxTopicResolver.java` (lines 71-105) | `shouldResolveTopicsForRecruitmentEvents` |
| **REQ-29-04** | Deterministic aggregate partition keying | `OutboxTopicResolver.java` (`resolvePartitionKey`) | `shouldResolvePartitionKeyByAggregateId` |
| **REQ-29-05** | Atomically record events in hiring decision workflow (Module 24) | `HiringDecisionEngineImpl.java` | `shouldEmitOutboxEventsOnHiringDecision` |
| **REQ-29-06** | Atomically record events in job offer generation & approval (Module 25) | `JobOfferServiceImpl.java` | `shouldSerializeAndValidateRecruitmentPayloadContracts` |
| **REQ-29-07** | Atomically record events in offer delivery, negotiation, acceptance, expiration (Module 26) | `OfferDeliveryAndNegotiationServiceImpl.java` | `shouldSerializeAndValidateRecruitmentPayloadContracts` |
| **REQ-29-08** | Atomically record events in pre-hire verification & confirmation (Module 27) | `PreHireVerificationAndConfirmationServiceImpl.java` | `shouldSerializeAndValidateRecruitmentPayloadContracts` |
| **REQ-29-09** | Atomically record events in recruitment communication (Module 28) | `RecruitmentCommunicationServiceImpl.java` | `shouldSerializeAndValidateRecruitmentPayloadContracts` |
| **REQ-29-10** | Safe multi-instance claiming with lease tokens and fencing | `ReliableOutboxEventPublisher.java` | `shouldClaimPendingBatchWithLease` |
| **REQ-29-11** | Non-blocking transport dispatch outside database transaction | `ReliableOutboxEventPublisher.java` | `shouldTransitionToProcessedOnSuccess` |
| **REQ-29-12** | Exponential backoff on transient errors and poison pill dead-lettering | `ReliableOutboxEventPublisher.java` | `shouldHandleTransientFailureWithBackoff`, `shouldRouteToDeadLetterWhenMaxAttemptsExceeded` |
| **REQ-29-13** | Operator replay of dead-lettered events | `ReliableOutboxEventPublisher.java` (`replayPoisonedEvent`) | `shouldReplayDeadLetterEvents` |
| **REQ-29-14** | Expired lease reclamation for node crash recovery | `ReliableOutboxEventPublisher.java` (`recoverExpiredClaims`) | `shouldRecoverExpiredWorkerClaims` |
| **REQ-29-15** | Non-destructive database migrations | `V103_1__recruitment_transactional_outbox.sql`, `schema.sql` (Section 93) | Migration review & Schema verification |
| **REQ-29-16** | Multi-module regression testing | Test suites Modules 16-29 | 171/171 tests passed |

