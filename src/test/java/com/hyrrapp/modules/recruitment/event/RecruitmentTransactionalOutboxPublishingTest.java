package com.hyrrapp.modules.recruitment.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.catalog.DomainEventCatalog;
import com.hyrrapp.common.event.catalog.DomainEventDescriptor;
import com.hyrrapp.common.event.catalog.payload.*;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.OutboxTopicResolver;
import com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.automation.service.UnmappedEventTopicException;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionRequest;
import com.hyrrapp.modules.recruitment.entity.HiringDecision;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionWorkflowStatus;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionActionRepository;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository;
import com.hyrrapp.modules.recruitment.service.impl.HiringDecisionEngineImpl;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise Recruitment Transactional Outbox & Reliable Event Publishing Verification Suite (Module 29).
 *
 * Verifies:
 * 1. Recruitment Event Catalog & Canonical Contracts
 * 2. Outbox Topic Resolution & Partition Key Determinism
 * 3. Transactional Outbox Recording & Atomicity
 * 4. Multi-Instance Safe Claiming, Lease Tokens & Fencing
 * 5. Publication Transport, Retry Backoff & Dead-Letter Isolation
 * 6. Expired Claim Recovery & Operator Replay
 * 7. End-to-End Recruitment Domain Module Event Integration
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 29: Recruitment Transactional Outbox & Reliable Publishing Verification")
public class RecruitmentTransactionalOutboxPublishingTest {

    private static final Long COMPANY_ID = 500L;
    private static final String TENANT_ID = "500";
    private static final Long APPLICATION_ID = 1001L;

    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private ApplicationEventPublisher applicationEventPublisher;

    private ObjectMapper objectMapper;
    private OutboxTopicResolver topicResolver;
    private TransactionalOutboxService outboxService;
    private ReliableOutboxEventPublisher publisher;
    private DomainEventCatalog domainEventCatalog;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        topicResolver = new OutboxTopicResolver();
        domainEventCatalog = new DomainEventCatalog();

        when(outboxEventRepository.save(any(OutboxEvent.class))).thenAnswer(invocation -> {
            OutboxEvent event = invocation.getArgument(0);
            if (event.getId() == null) {
                event.setId(100L);
            }
            return event;
        });

        outboxService = new TransactionalOutboxService(outboxEventRepository, objectMapper);
        publisher = new ReliableOutboxEventPublisher(outboxEventRepository, applicationEventPublisher, objectMapper);
        publisher.setOutboxTopicResolver(topicResolver);
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 1. EVENT CATALOG & TOPIC RESOLUTION TESTS
    // ─────────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("1. Event Catalog & Topic Resolution")
    class EventCatalogAndTopicResolutionTests {

        @Test
        @DisplayName("Should register all Module 29 canonical recruitment event descriptors in catalog")
        void shouldRegisterAllRecruitmentEventsInCatalog() {
            List<String> eventTypes = List.of(
                    "hiring.decision.recorded", "hiring.decision.approved",
                    "job.offer.generated", "job.offer.approved", "job.offer.delivered",
                    "job.offer.accepted", "job.offer.rejected", "job.offer.expired", "job.offer.revision.requested",
                    "pre.hire.verification.initiated", "pre.hire.evidence.submitted",
                    "pre.hire.verification.completed", "final.hiring.confirmed",
                    "recruitment.communication.sent", "recruitment.communication.delivered"
            );

            for (String eventType : eventTypes) {
                Optional<DomainEventDescriptor> descriptor = domainEventCatalog.findByEventType(eventType);
                assertThat(descriptor).isPresent();
                assertThat(descriptor.get().getTopic()).isNotBlank();
                assertThat(descriptor.get().getPayloadClass()).isNotNull();
            }
        }

        @Test
        @DisplayName("Should resolve canonical destination topics for all recruitment event types")
        void shouldResolveTopicsForRecruitmentEvents() {
            assertThat(topicResolver.resolveTopic("hiring.decision.recorded"))
                    .isEqualTo("hyrrapp.recruitment.decisions.v1");
            assertThat(topicResolver.resolveTopic("hiring_decision_approved"))
                    .isEqualTo("hyrrapp.recruitment.decisions.v1");

            assertThat(topicResolver.resolveTopic("job.offer.generated"))
                    .isEqualTo("hyrrapp.recruitment.offers.v1");
            assertThat(topicResolver.resolveTopic("job_offer_delivered"))
                    .isEqualTo("hyrrapp.recruitment.offers.v1");
            assertThat(topicResolver.resolveTopic("job_offer_accepted"))
                    .isEqualTo("hyrrapp.recruitment.offers.v1");

            assertThat(topicResolver.resolveTopic("pre.hire.verification.initiated"))
                    .isEqualTo("hyrrapp.recruitment.prehire.v1");
            assertThat(topicResolver.resolveTopic("final_hiring_confirmed"))
                    .isEqualTo("hyrrapp.recruitment.prehire.v1");

            assertThat(topicResolver.resolveTopic("recruitment.communication.sent"))
                    .isEqualTo("hyrrapp.recruitment.communications.v1");
            assertThat(topicResolver.resolveTopic("recruitment_communication_delivered"))
                    .isEqualTo("hyrrapp.recruitment.communications.v1");
        }

        @Test
        @DisplayName("Should throw UnmappedEventTopicException on unmapped or blank event types")
        void shouldThrowOnUnmappedEvent() {
            assertThatThrownBy(() -> topicResolver.resolveTopic("unknown.recruitment.event"))
                    .isInstanceOf(UnmappedEventTopicException.class);
            assertThatThrownBy(() -> topicResolver.resolveTopic(""))
                    .isInstanceOf(UnmappedEventTopicException.class);
        }

        @Test
        @DisplayName("Should deterministically resolve partition key by aggregateId for ordered processing")
        void shouldResolvePartitionKeyByAggregateId() {
            OutboxEvent event = OutboxEvent.builder()
                    .eventId("evt-1")
                    .aggregateType("JOB_OFFER")
                    .aggregateId(888L)
                    .tenantId("tenant-company-1")
                    .build();

            String partitionKey = topicResolver.resolvePartitionKey(event);
            assertThat(partitionKey).isEqualTo("888");
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 2. TRANSACTIONAL OUTBOX RECORDING & ATOMICITY
    // ─────────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("2. Transactional Outbox Recording & Atomicity")
    class TransactionalOutboxRecordingTests {

        @Test
        @DisplayName("Should record recruitment domain event with correct metadata, tenantId and pending status")
        void shouldRecordDomainEventAtomically() {
            Map<String, Object> payload = Map.of(
                    "decisionId", 123L,
                    "applicationId", APPLICATION_ID,
                    "companyId", COMPANY_ID,
                    "decisionType", "HIRE"
            );

            OutboxEvent recorded = outboxService.recordEvent(
                    EventType.HIRING_DECISION_RECORDED,
                    "HIRING_DECISION",
                    123L,
                    10L,
                    TENANT_ID,
                    "corr-123",
                    payload
            );

            assertThat(recorded).isNotNull();
            assertThat(recorded.getEventType()).isEqualTo(EventType.HIRING_DECISION_RECORDED);
            assertThat(recorded.getAggregateType()).isEqualTo("HIRING_DECISION");
            assertThat(recorded.getAggregateId()).isEqualTo(123L);
            assertThat(recorded.getTenantId()).isEqualTo(TENANT_ID);
            assertThat(recorded.getCorrelationId()).isEqualTo("corr-123");
            assertThat(recorded.getStatus()).isEqualTo(OutboxStatus.PENDING);
            assertThat(recorded.getAttemptCount()).isEqualTo(0);
            assertThat(recorded.getPayload()).contains("\"decisionId\":123");

            verify(outboxEventRepository).save(any(OutboxEvent.class));
        }

        @Test
        @DisplayName("Should reject recording null domain event or null event type")
        void shouldRejectNullDomainEvent() {
            assertThatThrownBy(() -> outboxService.recordEvent(null))
                    .isInstanceOf(IllegalArgumentException.class);

            DomainEvent invalidEvent = DomainEvent.builder().eventType(null).build();
            assertThatThrownBy(() -> outboxService.recordEvent(invalidEvent))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 3. CONCURRENT CLAIMING & LEASE FENCING
    // ─────────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("3. Concurrent Claiming & Lease Fencing")
    class ConcurrentClaimingAndLeaseTests {

        @Test
        @DisplayName("Should atomically claim pending batch with unique claim token and lease expiration")
        void shouldClaimPendingBatchWithLease() {
            OutboxEvent pendingEvent = OutboxEvent.builder()
                    .id(1L)
                    .eventId("evt-lease-1")
                    .eventType(EventType.JOB_OFFER_GENERATED)
                    .status(OutboxStatus.PENDING)
                    .availableAt(LocalDateTime.now().minusSeconds(5))
                    .attemptCount(0)
                    .build();

            when(outboxEventRepository.findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc(
                    eq(OutboxStatus.PENDING), any(LocalDateTime.class), any(PageRequest.class)
            )).thenReturn(List.of(pendingEvent));

            List<ReliableOutboxEventPublisher.ClaimedEvent> claimed = publisher.claimPendingBatch(10);

            assertThat(claimed).hasSize(1);
            assertThat(claimed.get(0).claimToken()).isNotBlank();
            assertThat(claimed.get(0).event().getStatus()).isEqualTo(OutboxStatus.PROCESSING);
            assertThat(claimed.get(0).event().getClaimUntil()).isAfter(LocalDateTime.now());
            assertThat(claimed.get(0).event().getAttemptCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("Should recover expired worker claims and return them to PENDING state")
        void shouldRecoverExpiredWorkerClaims() {
            OutboxEvent expiredEvent = OutboxEvent.builder()
                    .id(2L)
                    .eventId("evt-2")
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("crashed-worker-token")
                    .claimUntil(LocalDateTime.now().minusMinutes(5))
                    .attemptCount(1)
                    .build();

            when(outboxEventRepository.findByStatusAndClaimUntilBefore(eq(OutboxStatus.PROCESSING), any(LocalDateTime.class)))
                    .thenReturn(List.of(expiredEvent));

            int recovered = publisher.recoverExpiredClaims();

            assertThat(recovered).isEqualTo(1);
            assertThat(expiredEvent.getStatus()).isEqualTo(OutboxStatus.PENDING);
            assertThat(expiredEvent.getClaimToken()).isNull();
            assertThat(expiredEvent.getClaimUntil()).isNull();
            verify(outboxEventRepository).save(expiredEvent);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 4. TRANSPORT DISPATCH, RETRY BACKOFF & DEAD-LETTER ISOLATION
    // ─────────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("4. Transport Dispatch & Dead-Letter Isolation")
    class TransportDispatchAndDeadLetterTests {

        @Test
        @DisplayName("Should transition outbox record to PROCESSED upon successful publication")
        void shouldTransitionToProcessedOnSuccess() {
            OutboxEvent event = OutboxEvent.builder()
                    .id(3L)
                    .eventId("evt-success-3")
                    .eventType(EventType.JOB_OFFER_DELIVERED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("token-valid-3")
                    .attemptCount(1)
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-success-3", "token-valid-3"))
                    .thenReturn(Optional.of(event));

            publisher.recordPublicationOutcome("evt-success-3", "token-valid-3", true, null);

            assertThat(event.getStatus()).isEqualTo(OutboxStatus.PROCESSED);
            assertThat(event.getClaimToken()).isNull();
            assertThat(event.getClaimUntil()).isNull();
            assertThat(event.getProcessedAt()).isNotNull();
            assertThat(event.getFailureReason()).isNull();
            verify(outboxEventRepository).save(event);
        }

        @Test
        @DisplayName("Should apply exponential backoff on transient failure and increment attempt count")
        void shouldHandleTransientFailureWithBackoff() {
            OutboxEvent event = OutboxEvent.builder()
                    .id(4L)
                    .eventId("evt-retry-4")
                    .eventType(EventType.JOB_OFFER_ACCEPTED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("token-retry-4")
                    .attemptCount(2)
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-retry-4", "token-retry-4"))
                    .thenReturn(Optional.of(event));

            publisher.recordPublicationOutcome("evt-retry-4", "token-retry-4", false, "Connection refused");

            assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
            assertThat(event.getAttemptCount()).isEqualTo(2);
            assertThat(event.getFailureReason()).isEqualTo("Connection refused");
            assertThat(event.getAvailableAt()).isAfter(LocalDateTime.now());
            assertThat(event.getClaimToken()).isNull();
            verify(outboxEventRepository).save(event);
        }

        @Test
        @DisplayName("Should route event to DEAD_LETTER status when max attempts are exhausted")
        void shouldRouteToDeadLetterWhenMaxAttemptsExceeded() {
            OutboxEvent event = OutboxEvent.builder()
                    .id(5L)
                    .eventId("evt-dead-5")
                    .eventType(EventType.FINAL_HIRING_CONFIRMED)
                    .status(OutboxStatus.PROCESSING)
                    .claimToken("token-dead-5")
                    .attemptCount(5)
                    .build();

            when(outboxEventRepository.findByEventIdAndClaimToken("evt-dead-5", "token-dead-5"))
                    .thenReturn(Optional.of(event));

            publisher.recordPublicationOutcome("evt-dead-5", "token-dead-5", false, "Persistent broker failure");

            assertThat(event.getStatus()).isEqualTo(OutboxStatus.DEAD_LETTER);
            assertThat(event.getFailureReason()).isEqualTo("Persistent broker failure");
            verify(outboxEventRepository).save(event);
        }

        @Test
        @DisplayName("Should allow operator replay of DEAD_LETTER events returning them to PENDING")
        void shouldReplayDeadLetterEvents() {
            OutboxEvent deadEvent = OutboxEvent.builder()
                    .id(6L)
                    .eventId("evt-dead-6")
                    .eventType(EventType.RECRUITMENT_COMMUNICATION_SENT)
                    .status(OutboxStatus.DEAD_LETTER)
                    .attemptCount(5)
                    .failureReason("Timeout")
                    .build();

            when(outboxEventRepository.findByEventId("evt-dead-6")).thenReturn(Optional.of(deadEvent));

            boolean replayed = publisher.replayPoisonedEvent("evt-dead-6", "Operator redelivery", "ops-user-1");

            assertThat(replayed).isTrue();
            assertThat(deadEvent.getStatus()).isEqualTo(OutboxStatus.PENDING);
            assertThat(deadEvent.getAttemptCount()).isEqualTo(0);
            assertThat(deadEvent.getFailureReason()).isNull();
            assertThat(deadEvent.getClaimToken()).isNull();
            verify(outboxEventRepository).save(deadEvent);
        }
    }

    // ─────────────────────────────────────────────────────────────────────────────
    // 5. RECRUITMENT DOMAIN SERVICE OUTBOX INTEGRATION
    // ─────────────────────────────────────────────────────────────────────────────
    @Nested
    @DisplayName("5. Recruitment Domain Services Outbox Integration")
    class RecruitmentDomainServiceIntegrationTests {

        @Mock private HiringDecisionRepository hiringDecisionRepository;
        @Mock private HiringDecisionActionRepository hiringDecisionActionRepository;
        @Mock private JobApplicationRepository jobApplicationRepository;
        @Mock private JobPostingRepository jobPostingRepository;
        @Mock private UserRepository userRepository;
        @Mock private CompanyMemberRepository companyMemberRepository;
        @Mock private CompanyAccessPolicyService companyAccessPolicyService;
        @Mock private ObjectProvider<TransactionalOutboxService> transactionalOutboxServiceProvider;

        @Test
        @DisplayName("HiringDecisionEngine: Should emit HIRING_DECISION_RECORDED outbox event on submission")
        void shouldEmitOutboxEventsOnHiringDecision() {
            when(transactionalOutboxServiceProvider.getIfAvailable()).thenReturn(outboxService);

            HiringDecisionEngineImpl decisionEngine = new HiringDecisionEngineImpl(
                    hiringDecisionRepository,
                    hiringDecisionActionRepository,
                    jobApplicationRepository,
                    jobPostingRepository,
                    userRepository,
                    companyMemberRepository,
                    companyAccessPolicyService,
                    mock(ApplicationLifecycleEngine.class),
                    mock(ObjectProvider.class),
                    mock(ObjectProvider.class),
                    mock(ObjectProvider.class),
                    mock(ObjectProvider.class)
            );
            decisionEngine.setTransactionalOutboxServiceProvider(transactionalOutboxServiceProvider);

            User user = User.builder().id(20L).email("approver@company.com").role(Role.ADMIN).name("Approver").build();
            when(userRepository.findByEmail("approver@company.com")).thenReturn(Optional.of(user));

            JobApplication app = JobApplication.builder().id(APPLICATION_ID).companyId(COMPANY_ID).status(ApplicationStatus.INTERVIEW).build();
            when(jobApplicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.of(app));

            when(hiringDecisionRepository.findByApplicationIdAndCompanyId(APPLICATION_ID, COMPANY_ID))
                    .thenReturn(Optional.empty());

            HiringDecision savedDecision = HiringDecision.builder()
                    .id(101L)
                    .applicationId(APPLICATION_ID)
                    .companyId(COMPANY_ID)
                    .decision(HiringDecisionStatus.APPROVED)
                    .decisionType(com.hyrrapp.modules.recruitment.enums.HiringDecisionType.HIRE)
                    .workflowStatus(HiringDecisionWorkflowStatus.APPROVED)
                    .requiresApproval(false)
                    .version(1L)
                    .build();

            when(hiringDecisionRepository.save(any(HiringDecision.class))).thenReturn(savedDecision);

            HiringDecisionRequest req = HiringDecisionRequest.builder()
                    .applicationId(APPLICATION_ID)
                    .decision(HiringDecisionStatus.APPROVED)
                    .decisionType(com.hyrrapp.modules.recruitment.enums.HiringDecisionType.HIRE)
                    .rationale("Outstanding interview performance")
                    .recommendedSalary(new BigDecimal("120000"))
                    .recommendedCurrency("USD")
                    .build();

            decisionEngine.submitDecision(COMPANY_ID, req, "approver@company.com");

            ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
            verify(outboxEventRepository, atLeastOnce()).save(captor.capture());

            List<OutboxEvent> savedEvents = captor.getAllValues();
            assertThat(savedEvents).extracting(OutboxEvent::getEventType)
                    .contains(EventType.HIRING_DECISION_RECORDED);
        }

        @Test
        @DisplayName("Should serialize and deserialize all canonical recruitment domain payloads accurately")
        void shouldSerializeAndValidateRecruitmentPayloadContracts() throws Exception {
            // 1. Hiring Decision Payload Contract
            HiringDecisionEventPayload decisionPayload =
                    HiringDecisionEventPayload.builder()
                            .decisionId(101L)
                            .applicationId(APPLICATION_ID)
                            .companyId(COMPANY_ID)
                            .decisionType("HIRE")
                            .decisionStatus("APPROVED")
                            .actorUserId(20L)
                            .actorRole("COMPANY_ADMIN")
                            .decisionTimestamp(Instant.now())
                            .build();

            String decisionJson = objectMapper.writeValueAsString(decisionPayload);
            var parsedDecision = objectMapper.readValue(decisionJson, HiringDecisionEventPayload.class);
            assertThat(parsedDecision.getDecisionId()).isEqualTo(101L);
            assertThat(topicResolver.resolveTopic("hiring.decision.recorded")).isEqualTo("hyrrapp.recruitment.decisions.v1");

            // 2. Job Offer Payload Contract
            JobOfferEventPayload offerPayload =
                    JobOfferEventPayload.builder()
                            .offerId(202L)
                            .applicationId(APPLICATION_ID)
                            .companyId(COMPANY_ID)
                            .candidateUserId(99L)
                            .offerStatus("DELIVERED")
                            .offerVersion(1)
                            .currency("USD")
                            .occurredAt(Instant.now())
                            .build();

            String offerJson = objectMapper.writeValueAsString(offerPayload);
            var parsedOffer = objectMapper.readValue(offerJson, JobOfferEventPayload.class);
            assertThat(parsedOffer.getOfferId()).isEqualTo(202L);
            assertThat(topicResolver.resolveTopic("job.offer.delivered")).isEqualTo("hyrrapp.recruitment.offers.v1");

            // 3. Pre-Hire Verification Payload Contract
            PreHireVerificationEventPayload preHirePayload =
                    PreHireVerificationEventPayload.builder()
                            .workflowId(303L)
                            .applicationId(APPLICATION_ID)
                            .companyId(COMPANY_ID)
                            .candidateUserId(99L)
                            .workflowStatus("CONFIRMED")
                            .actorUserId(20L)
                            .occurredAt(Instant.now())
                            .build();

            String preHireJson = objectMapper.writeValueAsString(preHirePayload);
            var parsedPreHire = objectMapper.readValue(preHireJson, PreHireVerificationEventPayload.class);
            assertThat(parsedPreHire.getWorkflowId()).isEqualTo(303L);
            assertThat(topicResolver.resolveTopic("final.hiring.confirmed")).isEqualTo("hyrrapp.recruitment.prehire.v1");

            // 4. Recruitment Communication Payload Contract
            RecruitmentCommunicationEventPayload commPayload =
                    RecruitmentCommunicationEventPayload.builder()
                            .communicationId(404L)
                            .companyId(COMPANY_ID)
                            .applicationId(APPLICATION_ID)
                            .recipientUserId(99L)
                            .channel("EMAIL")
                            .status("DELIVERED")
                            .attemptCount(1)
                            .sentAt(Instant.now())
                            .build();

            String commJson = objectMapper.writeValueAsString(commPayload);
            var parsedComm = objectMapper.readValue(commJson, RecruitmentCommunicationEventPayload.class);
            assertThat(parsedComm.getCommunicationId()).isEqualTo(404L);
            assertThat(topicResolver.resolveTopic("recruitment.communication.delivered")).isEqualTo("hyrrapp.recruitment.communications.v1");
        }
    }
}
