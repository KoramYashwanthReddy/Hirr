package com.hyrrapp.modules.referral.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentEventConsumer;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentEventDispatcher;
import com.hyrrapp.modules.referral.event.consumer.ApplicationStatusChangedEventConsumer;
import com.hyrrapp.modules.referral.event.consumer.ApplicationSubmittedEventConsumer;
import com.hyrrapp.modules.referral.event.consumer.ResumeEligibilityEventConsumer;
import com.hyrrapp.modules.referral.event.dto.*;
import com.hyrrapp.modules.referral.event.entity.RecruitmentEventFailureEntity;
import com.hyrrapp.modules.referral.event.model.EventFailureClassification;
import com.hyrrapp.modules.referral.event.repository.RecruitmentEventFailureRepository;
import com.hyrrapp.modules.referral.event.service.impl.RecruitmentEventProcessingServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralConflictException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.lifecycle.dto.ExecuteTransitionRequest;
import com.hyrrapp.modules.referral.lifecycle.dto.ReferralTransitionResultDto;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecycleService;
import com.hyrrapp.modules.referral.linking.dto.ReferralApplicationLinkageDto;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import com.hyrrapp.modules.referral.linking.service.ReferralApplicationLinkingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 32: Recruitment Event Processing Service & Consumers Test Suite")
class RecruitmentEventProcessingServiceTest {

    @Mock
    private RecruitmentEventFailureRepository failureRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private RecruitmentEventDispatcher eventDispatcher;

    @Mock
    private ReferralApplicationLinkingService linkingService;

    @Mock
    private ReferralLifecycleService lifecycleService;

    @Mock
    private OutboxConsumerDeduplicationService deduplicationService;

    @Mock
    private ReferralApplicationLinkageRepository linkageRepository;

    private ObjectMapper objectMapper;
    private RecruitmentEventProcessingServiceImpl processingService;
    private ApplicationSubmittedEventConsumer applicationSubmittedConsumer;
    private ApplicationStatusChangedEventConsumer applicationStatusConsumer;
    private ResumeEligibilityEventConsumer resumeEligibilityConsumer;

    private UserPrincipal adminPrincipal;
    private UserPrincipal candidatePrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        applicationSubmittedConsumer = new ApplicationSubmittedEventConsumer(
                linkingService, lifecycleService, deduplicationService);

        applicationStatusConsumer = new ApplicationStatusChangedEventConsumer(
                linkageRepository, lifecycleService, deduplicationService);

        resumeEligibilityConsumer = new ResumeEligibilityEventConsumer(
                lifecycleService, deduplicationService);

        List<RecruitmentEventConsumer> consumers = List.of(
                applicationSubmittedConsumer, applicationStatusConsumer, resumeEligibilityConsumer);

        processingService = new RecruitmentEventProcessingServiceImpl(
                failureRepository, outboxEventRepository, eventDispatcher, consumers, objectMapper);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();
        candidatePrincipal = UserPrincipal.builder()
                .id(2L)
                .email("candidate@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")))
                .build();
    }

    // =========================================================================
    // Scenario A: Metrics Aggregation
    // =========================================================================
    @Test
    @DisplayName("Scenario A: Operational metrics calculates outbox statuses and queue health")
    void testMetricsCalculation() {
        when(outboxEventRepository.countByStatus(OutboxStatus.PENDING)).thenReturn(10L);
        when(outboxEventRepository.countByStatus(OutboxStatus.PROCESSED)).thenReturn(150L);
        when(outboxEventRepository.countByStatus(OutboxStatus.FAILED)).thenReturn(4L);
        when(outboxEventRepository.countByStatus(OutboxStatus.DEAD_LETTER)).thenReturn(2L);
        when(failureRepository.countByResolvedFalse()).thenReturn(2L);

        RecruitmentEventMetricsDto metrics = processingService.getMetrics(adminPrincipal);

        assertNotNull(metrics);
        assertEquals(10L, metrics.getPendingOutboxCount());
        assertEquals(150L, metrics.getDispatchedOutboxCount());
        assertEquals(4L, metrics.getFailedOutboxCount());
        assertEquals(2L, metrics.getDeadLetterCount());
        assertEquals(2L, metrics.getUnresolvedFailuresCount());
        assertTrue(metrics.getAverageProcessingLatencyMs() > 0);
    }

    // =========================================================================
    // Scenario B: ApplicationSubmittedEventConsumer Auto-Linking & Lifecycle Advance
    // =========================================================================
    @Test
    @DisplayName("Scenario B: ApplicationSubmittedEventConsumer auto-links referral and advances to APPLICATION_LINKED")
    void testApplicationSubmittedConsumer_Success() {
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId("evt-submit-101")
                .eventType(EventType.APPLICATION_SUBMITTED.name())
                .aggregateType("JOB_APPLICATION")
                .aggregateId("501")
                .tenantId(10L)
                .correlationId("corr-submit-101")
                .occurredAt(Instant.now())
                .payload(Map.of(
                        "jobApplicationId", 501L,
                        "candidateUserId", 201L,
                        "companyId", 10L,
                        "jobId", 301L,
                        "referralToken", "token-xyz"
                ))
                .build();

        // Configure deduplication mock to execute action
        doAnswer(invocation -> {
            Runnable action = invocation.getArgument(3);
            action.run();
            return true;
        }).when(deduplicationService).executeIfNew(eq("evt-submit-101"), eq(ApplicationSubmittedEventConsumer.CONSUMER_NAME), any(), any(Runnable.class));

        ReferralApplicationLinkageDto linkageDto = ReferralApplicationLinkageDto.builder()
                .id(1L)
                .referralSubmissionId(777L)
                .jobApplicationId(501L)
                .companyId(10L)
                .isAuthoritative(true)
                .build();

        when(linkingService.linkOnApplicationSubmission(501L, 201L, 10L, 301L, "token-xyz"))
                .thenReturn(linkageDto);

        when(lifecycleService.executeTransition(eq(777L), any(ExecuteTransitionRequest.class), isNull()))
                .thenReturn(ReferralTransitionResultDto.builder()
                        .submissionId(777L)
                        .newState(ReferralLifecycleState.APPLICATION_LINKED)
                        .success(true)
                        .build());

        applicationSubmittedConsumer.processEvent(envelope);

        verify(linkingService, times(1)).linkOnApplicationSubmission(501L, 201L, 10L, 301L, "token-xyz");
        ArgumentCaptor<ExecuteTransitionRequest> captor = ArgumentCaptor.forClass(ExecuteTransitionRequest.class);
        verify(lifecycleService, times(1)).executeTransition(eq(777L), captor.capture(), isNull());
        assertEquals(ReferralTransitionId.TR_LINK_APPLICATION, captor.getValue().getTransitionId());
    }

    // =========================================================================
    // Scenario C: Consumer Deduplication via Inbox Pattern
    // =========================================================================
    @Test
    @DisplayName("Scenario C: Duplicate event delivery is suppressed by consumer inbox deduplication")
    void testConsumerDuplicateSuppression() {
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId("evt-dup-999")
                .eventType(EventType.APPLICATION_SUBMITTED.name())
                .payload(Map.of("jobApplicationId", 501L))
                .build();

        // Simulate duplicate delivery: executeIfNew returns false
        when(deduplicationService.executeIfNew(eq("evt-dup-999"), eq(ApplicationSubmittedEventConsumer.CONSUMER_NAME), any(), any(Runnable.class)))
                .thenReturn(false);

        applicationSubmittedConsumer.processEvent(envelope);

        verifyNoInteractions(linkingService);
        verifyNoInteractions(lifecycleService);
    }

    // =========================================================================
    // Scenario D: ApplicationStatusChangedConsumer on INTERVIEW -> IN_RECRUITMENT
    // =========================================================================
    @Test
    @DisplayName("Scenario D: ApplicationStatusChangedConsumer moves referral to IN_RECRUITMENT on interview stage")
    void testApplicationStatusChanged_Interview() {
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId("evt-status-interview")
                .eventType(EventType.APPLICATION_STATUS_CHANGED.name())
                .aggregateType("JOB_APPLICATION")
                .aggregateId("501")
                .tenantId(10L)
                .correlationId("corr-interview")
                .payload(Map.of(
                        "jobApplicationId", 501L,
                        "newStatus", "INTERVIEW",
                        "previousStatus", "SCREENING"
                ))
                .build();

        doAnswer(invocation -> {
            Runnable action = invocation.getArgument(3);
            action.run();
            return true;
        }).when(deduplicationService).executeIfNew(eq("evt-status-interview"), eq(ApplicationStatusChangedEventConsumer.CONSUMER_NAME), any(), any(Runnable.class));

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .id(1L)
                .referralSubmissionId(888L)
                .jobApplicationId(501L)
                .companyId(10L)
                .build();

        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(501L))
                .thenReturn(Optional.of(linkage));

        applicationStatusConsumer.processEvent(envelope);

        ArgumentCaptor<ExecuteTransitionRequest> captor = ArgumentCaptor.forClass(ExecuteTransitionRequest.class);
        verify(lifecycleService, times(1)).executeTransition(eq(888L), captor.capture(), isNull());
        assertEquals(ReferralTransitionId.TR_START_RECRUITMENT, captor.getValue().getTransitionId());
    }

    // =========================================================================
    // Scenario E: ApplicationStatusChangedConsumer on HIRED -> COMPLETED
    // =========================================================================
    @Test
    @DisplayName("Scenario E: ApplicationStatusChangedConsumer moves referral to COMPLETED on HIRED stage")
    void testApplicationStatusChanged_Hired() {
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId("evt-status-hired")
                .eventType(EventType.APPLICATION_STATUS_CHANGED.name())
                .aggregateType("JOB_APPLICATION")
                .aggregateId("501")
                .tenantId(10L)
                .payload(Map.of(
                        "jobApplicationId", 501L,
                        "newStatus", "HIRED",
                        "previousStatus", "OFFER_ACCEPTED"
                ))
                .build();

        doAnswer(invocation -> {
            Runnable action = invocation.getArgument(3);
            action.run();
            return true;
        }).when(deduplicationService).executeIfNew(eq("evt-status-hired"), eq(ApplicationStatusChangedEventConsumer.CONSUMER_NAME), any(), any(Runnable.class));

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .id(1L)
                .referralSubmissionId(888L)
                .jobApplicationId(501L)
                .companyId(10L)
                .build();

        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(501L))
                .thenReturn(Optional.of(linkage));

        applicationStatusConsumer.processEvent(envelope);

        ArgumentCaptor<ExecuteTransitionRequest> captor = ArgumentCaptor.forClass(ExecuteTransitionRequest.class);
        verify(lifecycleService, times(1)).executeTransition(eq(888L), captor.capture(), isNull());
        assertEquals(ReferralTransitionId.TR_COMPLETE, captor.getValue().getTransitionId());
    }

    // =========================================================================
    // Scenario F: ResumeEligibilityEventConsumer on ELIGIBLE -> ELIGIBLE
    // =========================================================================
    @Test
    @DisplayName("Scenario F: ResumeEligibilityEventConsumer advances referral to ELIGIBLE on valid completeness")
    void testResumeEligibilityConsumer_Eligible() {
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId("evt-resume-eligible")
                .eventType(EventType.RESUME_COMPLETENESS_EVALUATED.name())
                .payload(Map.of(
                        "referralSubmissionId", 999L,
                        "evaluationResult", "ELIGIBLE"
                ))
                .build();

        doAnswer(invocation -> {
            Runnable action = invocation.getArgument(3);
            action.run();
            return true;
        }).when(deduplicationService).executeIfNew(eq("evt-resume-eligible"), eq(ResumeEligibilityEventConsumer.CONSUMER_NAME), any(), any(Runnable.class));

        resumeEligibilityConsumer.processEvent(envelope);

        ArgumentCaptor<ExecuteTransitionRequest> captor = ArgumentCaptor.forClass(ExecuteTransitionRequest.class);
        verify(lifecycleService, times(1)).executeTransition(eq(999L), captor.capture(), isNull());
        assertEquals(ReferralTransitionId.TR_MARK_ELIGIBLE, captor.getValue().getTransitionId());
    }

    // =========================================================================
    // Scenario G: Safe Business Conflict Handling on Stale/Past Events
    // =========================================================================
    @Test
    @DisplayName("Scenario G: Stale out-of-order events safely acknowledged without throwing or corrupting state")
    void testStaleEventSafeBusinessConflict() {
        EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                .eventId("evt-stale-status")
                .eventType(EventType.APPLICATION_STATUS_CHANGED.name())
                .payload(Map.of(
                        "jobApplicationId", 501L,
                        "newStatus", "INTERVIEW"
                ))
                .build();

        doAnswer(invocation -> {
            Runnable action = invocation.getArgument(3);
            action.run();
            return true;
        }).when(deduplicationService).executeIfNew(eq("evt-stale-status"), eq(ApplicationStatusChangedEventConsumer.CONSUMER_NAME), any(), any(Runnable.class));

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .id(1L)
                .referralSubmissionId(888L)
                .jobApplicationId(501L)
                .build();

        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(501L))
                .thenReturn(Optional.of(linkage));

        // When lifecycle service throws ReferralValidationException (e.g. TERMINAL_STATE_LOCKED or invalid transition)
        when(lifecycleService.executeTransition(eq(888L), any(), isNull()))
                .thenThrow(new ReferralValidationException("TERMINAL_STATE_LOCKED", "Referral already completed"));

        // Should NOT propagate exception to caller
        assertDoesNotThrow(() -> applicationStatusConsumer.processEvent(envelope));
    }

    // =========================================================================
    // Scenario H & I: Manual Batch Dispatch & Backoff / Dead-Letter Classification
    // =========================================================================
    @Test
    @DisplayName("Scenario H & I: Manual dispatch drains pending outbox, tracks retry backoff and dead-letters on max attempts")
    void testDispatchPendingEvents_BackoffAndDeadLetter() throws Exception {
        OutboxEvent event1 = OutboxEvent.builder()
                .id(1L)
                .eventId("evt-batch-1")
                .eventType(EventType.APPLICATION_SUBMITTED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(501L)
                .status(OutboxStatus.PENDING)
                .attemptCount(0)
                .payload(objectMapper.writeValueAsString(Map.of("jobApplicationId", 501L)))
                .build();

        OutboxEvent event2 = OutboxEvent.builder()
                .id(2L)
                .eventId("evt-batch-2")
                .eventType(EventType.APPLICATION_STATUS_CHANGED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(502L)
                .status(OutboxStatus.PENDING)
                .attemptCount(4) // 4 prior attempts -> next attempt reaches MAX_RETRY_ATTEMPTS (5) -> DEAD_LETTER
                .payload(objectMapper.writeValueAsString(Map.of("jobApplicationId", 502L, "newStatus", "INTERVIEW")))
                .build();

        when(outboxEventRepository.findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(
                eq(OutboxStatus.PENDING), any(LocalDateTime.class), any(PageRequest.class)))
                .thenReturn(List.of(event1, event2));

        // Event 1 succeeds
        when(eventDispatcher.dispatch(argThat(env -> env != null && "evt-batch-1".equals(env.getEventId()))))
                .thenReturn(1);

        // Event 2 throws transient exception
        when(eventDispatcher.dispatch(argThat(env -> env != null && "evt-batch-2".equals(env.getEventId()))))
                .thenThrow(new RuntimeException("Transient connection timeout"));

        ManualDispatchResponseDto response = processingService.dispatchPendingEvents(50, adminPrincipal);

        assertNotNull(response);
        assertEquals(2, response.getScannedCount());
        assertEquals(1, response.getDispatchedCount());
        assertEquals(1, response.getFailedCount());
        assertEquals("COMPLETED", response.getStatus());

        // Event 1 marked PROCESSED
        assertEquals(OutboxStatus.PROCESSED, event1.getStatus());

        // Event 2 reached attempt 5 -> marked DEAD_LETTER and quarantined to failureRepository
        assertEquals(OutboxStatus.DEAD_LETTER, event2.getStatus());
        assertEquals(5, event2.getAttemptCount());
        verify(failureRepository, times(1)).save(any(RecruitmentEventFailureEntity.class));
    }

    // =========================================================================
    // Scenario J: Authorized Manual Retry of Quarantined Failure
    // =========================================================================
    @Test
    @DisplayName("Scenario J: Authorized manual retry successfully reprocesses quarantined event and marks resolved")
    void testRetryFailure_Success() {
        RecruitmentEventFailureEntity failure = RecruitmentEventFailureEntity.builder()
                .id(42L)
                .eventId("evt-quarantine-42")
                .eventType("APPLICATION_SUBMITTED")
                .aggregateType("JOB_APPLICATION")
                .aggregateId(501L)
                .failureClassification(EventFailureClassification.TRANSIENT)
                .attemptCount(5)
                .payloadSnapshot("{\"jobApplicationId\": 501}")
                .resolved(false)
                .build();

        when(failureRepository.findById(42L)).thenReturn(Optional.of(failure));
        when(outboxEventRepository.findByEventId("evt-quarantine-42")).thenReturn(Optional.empty());
        when(eventDispatcher.dispatch(any())).thenReturn(1);

        RetryEventRequest req = RetryEventRequest.builder()
                .resolutionNotes("Manually resolved by administrator")
                .build();

        RetryEventResponseDto result = processingService.retryFailure(42L, req, adminPrincipal);

        assertNotNull(result);
        assertEquals("RESOLVED", result.getStatus());
        assertEquals("evt-quarantine-42", result.getEventId());
        assertTrue(failure.getResolved());
        assertEquals("Manually resolved by administrator", failure.getResolutionNotes());
        verify(failureRepository, times(1)).save(failure);
    }

    // =========================================================================
    // Scenario K: Failure Listing with Resolved Filter
    // =========================================================================
    @Test
    @DisplayName("Scenario K: Failure listing returns paginated results matching resolved criteria")
    void testGetFailures_Listing() {
        RecruitmentEventFailureEntity failure = RecruitmentEventFailureEntity.builder()
                .id(1L)
                .eventId("evt-1")
                .eventType("APPLICATION_SUBMITTED")
                .failureClassification(EventFailureClassification.PERMANENT)
                .errorMessage("Invalid format")
                .resolved(false)
                .build();

        Page<RecruitmentEventFailureEntity> page = new PageImpl<>(List.of(failure));
        when(failureRepository.findByResolved(eq(false), any(PageRequest.class))).thenReturn(page);

        Page<RecruitmentEventFailureDto> result = processingService.getFailures(false, PageRequest.of(0, 10), adminPrincipal);

        assertNotNull(result);
        assertEquals(1, result.getContent().size());
        assertEquals("evt-1", result.getContent().get(0).getEventId());
    }

    // =========================================================================
    // Scenario L: Security Boundary — Non-Admin Access Rejection
    // =========================================================================
    @Test
    @DisplayName("Scenario L: Non-admin users are strictly denied access to event operations")
    void testSecurityBoundary_NonAdminDenied() {
        assertThrows(ReferralAccessDeniedException.class, () ->
                processingService.getMetrics(candidatePrincipal));

        assertThrows(ReferralAccessDeniedException.class, () ->
                processingService.getFailures(false, PageRequest.of(0, 10), candidatePrincipal));

        assertThrows(ReferralAccessDeniedException.class, () ->
                processingService.retryFailure(1L, new RetryEventRequest(), candidatePrincipal));

        assertThrows(ReferralAccessDeniedException.class, () ->
                processingService.dispatchPendingEvents(50, candidatePrincipal));
    }
}
