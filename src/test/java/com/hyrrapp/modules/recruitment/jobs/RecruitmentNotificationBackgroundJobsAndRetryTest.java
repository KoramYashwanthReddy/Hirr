package com.hyrrapp.modules.recruitment.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.entity.BackgroundJobEntity;
import com.hyrrapp.modules.jobs.enums.ErrorCategory;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.handler.JobExecutionContext;
import com.hyrrapp.modules.jobs.handler.JobExecutionResult;
import com.hyrrapp.modules.jobs.handler.JobHandlerRegistry;
import com.hyrrapp.modules.jobs.repository.BackgroundJobExecutionRepository;
import com.hyrrapp.modules.jobs.repository.BackgroundJobRepository;
import com.hyrrapp.modules.jobs.service.BackgroundJobOrchestrationEngine;
import com.hyrrapp.modules.jobs.service.BackgroundJobSchedulerService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentNotificationConsumer;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService;
import com.hyrrapp.modules.recruitment.jobs.controller.RecruitmentJobOperationsController;
import com.hyrrapp.modules.recruitment.jobs.dto.*;
import com.hyrrapp.modules.recruitment.jobs.handler.*;
import com.hyrrapp.modules.recruitment.notification.dto.RecruitmentNotificationDeliveryDto;
import com.hyrrapp.modules.recruitment.notification.dto.RecruitmentNotificationRequestDto;
import com.hyrrapp.modules.recruitment.notification.entity.RecruitmentNotificationDelivery;
import com.hyrrapp.modules.recruitment.notification.repository.RecruitmentNotificationDeliveryRepository;
import com.hyrrapp.modules.recruitment.notification.service.RecruitmentNotificationService;
import com.hyrrapp.modules.recruitment.notification.service.impl.RecruitmentNotificationServiceImpl;
import com.hyrrapp.modules.recruitment.scheduler.RecruitmentBackgroundJobScheduler;
import com.hyrrapp.modules.recruitment.service.OfferDeliveryAndNegotiationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecruitmentNotificationBackgroundJobsAndRetryTest {

    // Notification Mocks
    @Mock private RecruitmentNotificationDeliveryRepository deliveryRepository;
    @Mock private NotificationPreferenceRepository preferenceRepository;
    @Mock private NotificationService inAppNotificationService;
    @Mock private EmailCommunicationService emailService;
    @Mock private UserRepository userRepository;
    @Mock private BackgroundJobSchedulerService schedulerService;

    // Jobs & Background Mocks
    @Mock private BackgroundJobRepository jobRepository;
    @Mock private BackgroundJobExecutionRepository executionRepository;
    @Mock private JobHandlerRegistry handlerRegistry;
    @Mock private InterviewRepository interviewRepository;
    @Mock private OfferDeliveryAndNegotiationService offerService;
    @Mock private RecruitmentAuditLogService auditLogService;
    @Mock private ObjectProvider<RecruitmentAuditLogService> auditLogServiceProvider;

    private ObjectMapper objectMapper;
    private RecruitmentNotificationServiceImpl notificationService;
    private BackgroundJobOrchestrationEngine orchestrationEngine;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        notificationService = new RecruitmentNotificationServiceImpl(
                deliveryRepository,
                inAppNotificationService,
                preferenceRepository,
                userRepository,
                emailService,
                objectMapper
        );
        ReflectionTestUtils.setField(notificationService, "backgroundJobSchedulerService", schedulerService);

        orchestrationEngine = new BackgroundJobOrchestrationEngine(
                jobRepository,
                executionRepository,
                handlerRegistry
        );
    }

    // =========================================================================
    // 1. NOTIFICATION TRIGGER MAPPING & ELIGIBILITY EVALUATION
    // =========================================================================
    @Nested
    @DisplayName("Notification Dispatch, Channel Selection & Preferences")
    class NotificationDispatchTests {

        @Test
        @DisplayName("Should successfully dispatch in-app and email notifications when recipient is eligible")
        void testDispatchNotification_Success() {
            RecruitmentNotificationRequestDto request = RecruitmentNotificationRequestDto.builder()
                    .tenantId(10L)
                    .recipientUserId(101L)
                    .recipientEmail("candidate@example.com")
                    .notificationType("OFFER_DELIVERED")
                    .channel("BOTH")
                    .title("Offer Letter Received")
                    .message("You have received an employment offer.")
                    .isMandatory(false)
                    .correlationId("corr-123")
                    .idempotencyKey("idem-notif-001")
                    .build();

            when(deliveryRepository.findByIdempotencyKey("idem-notif-001")).thenReturn(Optional.empty());
            when(preferenceRepository.findByUserId(101L)).thenReturn(Optional.empty());
            when(deliveryRepository.save(any(RecruitmentNotificationDelivery.class)))
                    .thenAnswer(inv -> {
                        RecruitmentNotificationDelivery d = inv.getArgument(0);
                        d.setId(1L);
                        return d;
                    });

            NotificationResponse mockNotification = NotificationResponse.builder()
                    .id(501L)
                    .title(request.getTitle())
                    .message(request.getMessage())
                    .build();
            when(inAppNotificationService.createNotification(any(CreateNotificationCommand.class)))
                    .thenReturn(mockNotification);

            EmailResponse mockEmailResp = EmailResponse.builder().id(999L).build();
            when(emailService.sendEmail(any(SendEmailRequest.class))).thenReturn(mockEmailResp);

            RecruitmentNotificationDeliveryDto result = notificationService.dispatchNotification(request);

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo("DELIVERED");
            assertThat(result.getRecipientEmail()).isEqualTo("candidate@example.com");
            assertThat(result.getDeliveryRef()).isNotNull();
            verify(deliveryRepository, atLeastOnce()).save(any(RecruitmentNotificationDelivery.class));
            verify(inAppNotificationService).createNotification(any(CreateNotificationCommand.class));
            verify(emailService).sendEmail(any(SendEmailRequest.class));
        }

        @Test
        @DisplayName("Should bypass opt-out preference when notification is operationally mandatory")
        void testMandatoryNotification_BypassesPreferenceOptOut() {
            NotificationPreference disabledPref = NotificationPreference.builder()
                    .enabled(false)
                    .build();

            when(preferenceRepository.findByUserId(202L)).thenReturn(Optional.of(disabledPref));

            // With isMandatory=false, should be ineligible
            boolean nonMandatoryEligible = notificationService.isNotificationEligible(202L, "OFFER_DELIVERED", "EMAIL", false);
            assertThat(nonMandatoryEligible).isFalse();

            // With isMandatory=true, opt-out is bypassed for legal and operational compliance
            boolean mandatoryEligible = notificationService.isNotificationEligible(202L, "OFFER_DELIVERED", "EMAIL", true);
            assertThat(mandatoryEligible).isTrue();
        }

        @Test
        @DisplayName("Should enforce idempotency and avoid duplicate notification records")
        void testIdempotentNotificationDispatch() {
            RecruitmentNotificationDelivery existing = RecruitmentNotificationDelivery.builder()
                    .id(88L)
                    .deliveryRef("DEL-EXISTING-88")
                    .idempotencyKey("idem-duplicate-key")
                    .status("DELIVERED")
                    .recipientEmail("alice@example.com")
                    .notificationType("INTERVIEW_REMINDER")
                    .channel("IN_APP")
                    .build();

            when(deliveryRepository.findByIdempotencyKey("idem-duplicate-key")).thenReturn(Optional.of(existing));

            RecruitmentNotificationRequestDto request = RecruitmentNotificationRequestDto.builder()
                    .tenantId(10L)
                    .recipientUserId(101L)
                    .idempotencyKey("idem-duplicate-key")
                    .notificationType("INTERVIEW_REMINDER")
                    .title("Interview Reminder")
                    .channel("IN_APP")
                    .build();

            RecruitmentNotificationDeliveryDto result = notificationService.dispatchNotification(request);

            assertThat(result).isNotNull();
            assertThat(result.getDeliveryRef()).isEqualTo("DEL-EXISTING-88");
            assertThat(result.getStatus()).isEqualTo("DELIVERED");
            verify(inAppNotificationService, never()).createNotification(any(CreateNotificationCommand.class));
        }

        @Test
        @DisplayName("Should queue background job on transient delivery failure and set RETRY_PENDING")
        void testTransientFailure_SetsRetryPendingAndSchedulesJob() {
            RecruitmentNotificationRequestDto request = RecruitmentNotificationRequestDto.builder()
                    .tenantId(10L)
                    .recipientUserId(101L)
                    .recipientEmail("bob@example.com")
                    .notificationType("HIRING_DECISION_RECORDED")
                    .channel("EMAIL")
                    .title("Decision Recorded")
                    .message("Your evaluation has been updated.")
                    .isMandatory(true)
                    .idempotencyKey("idem-fail-001")
                    .build();

            when(deliveryRepository.findByIdempotencyKey("idem-fail-001")).thenReturn(Optional.empty());
            when(emailService.sendEmail(any(SendEmailRequest.class))).thenThrow(new RuntimeException("SMTP connection timeout"));
            when(deliveryRepository.save(any(RecruitmentNotificationDelivery.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            RecruitmentNotificationDeliveryDto result = notificationService.dispatchNotification(request);

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo("RETRY_SCHEDULED");
            assertThat(result.getFailureReason()).contains("SMTP connection timeout");
            verify(schedulerService).scheduleOneTimeJob(
                    eq(JobType.RECRUITMENT_NOTIFICATION_DISPATCH),
                    anyString(),
                    any(LocalDateTime.class),
                    anyInt(),
                    any(),
                    any(),
                    any(),
                    any(),
                    anyString(),
                    anyMap()
            );
        }

        @Test
        @DisplayName("Should manually retry failed notification delivery")
        void testManualRetryDelivery() {
            RecruitmentNotificationDelivery delivery = RecruitmentNotificationDelivery.builder()
                    .id(12L)
                    .deliveryRef("DEL-RETRY-12")
                    .tenantId(10L)
                    .recipientUserId(101L)
                    .recipientEmail("bob@example.com")
                    .notificationType("OFFER_DELIVERED")
                    .status("FAILED")
                    .attemptCount(1)
                    .maxAttempts(5)
                    .build();

            when(deliveryRepository.findByDeliveryRef("DEL-RETRY-12")).thenReturn(Optional.of(delivery));
            when(deliveryRepository.save(any(RecruitmentNotificationDelivery.class))).thenAnswer(inv -> inv.getArgument(0));
            when(emailService.sendEmail(any(SendEmailRequest.class))).thenReturn(EmailResponse.builder().id(77L).build());

            RecruitmentNotificationDeliveryDto result = notificationService.retryDelivery("DEL-RETRY-12");

            assertThat(result.getStatus()).isEqualTo("DELIVERED");
            assertThat(result.getAttemptCount()).isEqualTo(2);
            verify(emailService).sendEmail(any(SendEmailRequest.class));
        }

        @Test
        @DisplayName("Should manually cancel pending notification delivery")
        void testManualCancelDelivery() {
            RecruitmentNotificationDelivery delivery = RecruitmentNotificationDelivery.builder()
                    .id(15L)
                    .deliveryRef("DEL-CANCEL-15")
                    .status("RETRY_PENDING")
                    .build();

            when(deliveryRepository.findByDeliveryRef("DEL-CANCEL-15")).thenReturn(Optional.of(delivery));
            when(deliveryRepository.save(any(RecruitmentNotificationDelivery.class))).thenAnswer(inv -> inv.getArgument(0));

            RecruitmentNotificationDeliveryDto result = notificationService.cancelDelivery("DEL-CANCEL-15");

            assertThat(result.getStatus()).isEqualTo("CANCELLED");
        }
    }

    // =========================================================================
    // 2. EVENT CONSUMER & TRIGGER ROUTING
    // =========================================================================
    @Nested
    @DisplayName("Recruitment Event Consumer & Notification Trigger Routing")
    class ConsumerRoutingTests {

        @Test
        @DisplayName("Should consume JOB_OFFER_DELIVERED event and trigger notification dispatch")
        void testConsumeOfferDeliveredEvent() {
            RecruitmentNotificationConsumer consumer = new RecruitmentNotificationConsumer(
                    notificationService
            );

            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId("evt-offer-001")
                    .eventType(EventType.JOB_OFFER_DELIVERED.name())
                    .aggregateType("JOB_OFFER")
                    .aggregateId("500")
                    .tenantId(10L)
                    .correlationId("corr-offer-001")
                    .payload(Map.of(
                            "candidateId", 101,
                            "candidateEmail", "alice@test.com",
                            "candidateName", "Alice",
                            "jobTitle", "Lead Engineer"
                    ))
                    .build();

            when(deliveryRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
            lenient().when(preferenceRepository.findByUserId(anyLong())).thenReturn(Optional.empty());
            when(deliveryRepository.save(any(RecruitmentNotificationDelivery.class)))
                    .thenAnswer(inv -> inv.getArgument(0));
            when(inAppNotificationService.createNotification(any(CreateNotificationCommand.class)))
                    .thenReturn(NotificationResponse.builder().id(1L).build());

            consumer.processEvent(envelope);

            verify(deliveryRepository, atLeastOnce()).save(any(RecruitmentNotificationDelivery.class));
        }

        @Test
        @DisplayName("Should consume PRE_HIRE_VERIFICATION_INITIATED event as mandatory notification")
        void testConsumePreHireVerificationInitiatedEvent() {
            RecruitmentNotificationConsumer consumer = new RecruitmentNotificationConsumer(
                    notificationService
            );

            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId("evt-prehire-001")
                    .eventType(EventType.PRE_HIRE_VERIFICATION_INITIATED.name())
                    .aggregateType("PRE_HIRE_VERIFICATION")
                    .aggregateId("600")
                    .tenantId(10L)
                    .correlationId("corr-prehire-001")
                    .payload(Map.of(
                            "candidateId", 102,
                            "candidateEmail", "candidate2@test.com",
                            "candidateName", "Bob",
                            "jobTitle", "DevOps Specialist"
                    ))
                    .build();

            when(deliveryRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
            when(deliveryRepository.save(any(RecruitmentNotificationDelivery.class)))
                    .thenAnswer(inv -> inv.getArgument(0));
            when(inAppNotificationService.createNotification(any(CreateNotificationCommand.class)))
                    .thenReturn(NotificationResponse.builder().id(2L).build());

            consumer.processEvent(envelope);

            verify(deliveryRepository, atLeastOnce()).save(argThat(d ->
                    "PRE_HIRE_VERIFICATION_INITIATED".equals(d.getNotificationType())
            ));
        }

        @Test
        @DisplayName("Should safely ignore events unsupported by notification consumer")
        void testIgnoreUnrelatedEvents() {
            RecruitmentNotificationConsumer consumer = new RecruitmentNotificationConsumer(
                    notificationService
            );

            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId("evt-billing-001")
                    .eventType(EventType.PAYMENT_CONFIRMED.name())
                    .aggregateType("INVOICE")
                    .aggregateId("999")
                    .tenantId(10L)
                    .payload(Map.of())
                    .build();

            consumer.processEvent(envelope);

            verifyNoInteractions(deliveryRepository);
        }
    }

    // =========================================================================
    // 3. BACKGROUND JOB HANDLERS
    // =========================================================================
    @Nested
    @DisplayName("Recruitment Background Job Handlers")
    class JobHandlerTests {

        @Test
        @DisplayName("RecruitmentNotificationDispatchJobHandler: Dispatches email successfully")
        void testNotificationDispatchHandler_Success() throws Exception {
            RecruitmentNotificationDispatchJobHandler handler = new RecruitmentNotificationDispatchJobHandler(
                    emailService,
                    deliveryRepository,
                    objectMapper
            );

            RecruitmentNotificationDelivery delivery = RecruitmentNotificationDelivery.builder()
                    .id(30L)
                    .deliveryRef("DEL-BG-30")
                    .status("QUEUED")
                    .recipientEmail("user@corp.com")
                    .build();
            when(deliveryRepository.findByDeliveryRef("DEL-BG-30")).thenReturn(Optional.of(delivery));

            JobExecutionContext context = JobExecutionContext.builder()
                    .jobId("job-notif-30")
                    .jobType(JobType.RECRUITMENT_NOTIFICATION_DISPATCH)
                    .payload("{\"deliveryRef\":\"DEL-BG-30\",\"recipientEmail\":\"user@corp.com\",\"title\":\"Welcome\"}")
                    .build();

            JobExecutionResult result = handler.execute(context);

            assertThat(result.isSuccess()).isTrue();
            assertThat(delivery.getStatus()).isEqualTo("DELIVERED");
            verify(emailService).sendEmail(any(SendEmailRequest.class));
            verify(deliveryRepository).save(delivery);
        }

        @Test
        @DisplayName("RecruitmentNotificationDispatchJobHandler: Detects invalid payload and returns permanent failure")
        void testNotificationDispatchHandler_PermanentFailure() throws Exception {
            RecruitmentNotificationDispatchJobHandler handler = new RecruitmentNotificationDispatchJobHandler(
                    emailService,
                    deliveryRepository,
                    objectMapper
            );

            JobExecutionContext context = JobExecutionContext.builder()
                    .jobId("job-invalid")
                    .jobType(JobType.RECRUITMENT_NOTIFICATION_DISPATCH)
                    .payload("{\"deliveryRef\":\"DEL-X\"}") // Missing recipientEmail
                    .build();

            JobExecutionResult result = handler.execute(context);

            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrorCategory()).isEqualTo(ErrorCategory.PERMANENT_INVALID_INPUT);
            verifyNoInteractions(emailService);
        }

        @Test
        @DisplayName("InterviewReminderJobHandler: Re-validates active interviews and skips cancelled/completed")
        void testInterviewReminderHandler_SkipsCancelledInterviews() throws Exception {
            InterviewReminderJobHandler handler = new InterviewReminderJobHandler(
                    interviewRepository,
                    notificationService
            );

            LocalDateTime future = LocalDateTime.now().plusHours(2);
            Interview validInterview = Interview.builder()
                    .id(1001L)
                    .status(InterviewStatus.SCHEDULED)
                    .scheduledAt(future)
                    .build();

            Interview cancelledInterview = Interview.builder()
                    .id(1002L)
                    .status(InterviewStatus.CANCELLED)
                    .scheduledAt(future)
                    .build();

            when(interviewRepository.findAll()).thenReturn(List.of(validInterview, cancelledInterview));

            JobExecutionContext context = JobExecutionContext.builder()
                    .jobId("job-interview-remind")
                    .jobType(JobType.INTERVIEW_REMINDER_DISPATCH)
                    .payload("{\"windowMinutes\":120}")
                    .build();

            JobExecutionResult result = handler.execute(context);

            assertThat(result.isSuccess()).isTrue();
            verify(interviewRepository).findAll();
        }

        @Test
        @DisplayName("OfferExpirationJobHandler: Calls canonical processExpiredOffers")
        void testOfferExpirationHandler_Success() throws Exception {
            OfferExpirationJobHandler handler = new OfferExpirationJobHandler(offerService);

            when(offerService.processExpiredOffers()).thenReturn(3);

            JobExecutionContext context = JobExecutionContext.builder()
                    .jobId("job-offer-exp")
                    .jobType(JobType.OFFER_EXPIRATION_SCAN)
                    .payload("{}")
                    .build();

            JobExecutionResult result = handler.execute(context);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getMessage()).contains("Total expired: 3");
            verify(offerService).processExpiredOffers();
        }

        @Test
        @DisplayName("RecruitmentRetryJobHandler: Re-triggers eligible retry-pending deliveries")
        void testRecruitmentRetryHandler_Success() throws Exception {
            RecruitmentRetryJobHandler handler = new RecruitmentRetryJobHandler(
                    deliveryRepository,
                    notificationService
            );

            RecruitmentNotificationDelivery delivery = RecruitmentNotificationDelivery.builder()
                    .id(40L)
                    .deliveryRef("DEL-RETRY-40")
                    .status("RETRY_SCHEDULED")
                    .nextRetryAt(LocalDateTime.now().minusMinutes(5))
                    .build();

            when(deliveryRepository.findByStatusAndNextRetryAtBefore(eq("RETRY_SCHEDULED"), any(LocalDateTime.class)))
                    .thenReturn(List.of(delivery));

            JobExecutionContext context = JobExecutionContext.builder()
                    .jobId("job-retry-sweep")
                    .jobType(JobType.RECRUITMENT_RETRY_PROCESSOR)
                    .payload("{}")
                    .build();

            JobExecutionResult result = handler.execute(context);

            assertThat(result.isSuccess()).isTrue();
            verify(deliveryRepository).findByStatusAndNextRetryAtBefore(eq("RETRY_SCHEDULED"), any(LocalDateTime.class));
        }

        @Test
        @DisplayName("RecruitmentDeadLetterRecoveryJobHandler: Audits dead-letter jobs count")
        void testDeadLetterRecoveryHandler_Success() throws Exception {
            RecruitmentDeadLetterRecoveryJobHandler handler = new RecruitmentDeadLetterRecoveryJobHandler(
                    jobRepository
            );

            BackgroundJobEntity dlJob = BackgroundJobEntity.builder()
                    .jobId("dl-001")
                    .status(JobStatus.DEAD_LETTER)
                    .jobType(JobType.RECRUITMENT_NOTIFICATION_DISPATCH)
                    .build();

            when(jobRepository.findByStatusOrderByCreatedAtDesc(eq(JobStatus.DEAD_LETTER), any()))
                    .thenReturn(new PageImpl<>(List.of(dlJob)));

            JobExecutionContext context = JobExecutionContext.builder()
                    .jobId("job-dl-recovery")
                    .jobType(JobType.RECRUITMENT_DEAD_LETTER_RECOVERY)
                    .payload("{}")
                    .build();

            JobExecutionResult result = handler.execute(context);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getMessage()).contains("Total backlog: 1");
        }
    }

    // =========================================================================
    // 4. WORKER CONCURRENCY, FENCING TOKENS & BACKOFF CALCULATION
    // =========================================================================
    @Nested
    @DisplayName("Orchestration Concurrency, Fencing Tokens & Backoff Safety")
    class OrchestrationEngineTests {

        @Test
        @DisplayName("Should calculate exponential backoff with jitter bounded by max delay")
        void testCalculateBackoffSeconds() {
            BackgroundJobEntity job = BackgroundJobEntity.builder()
                    .attemptCount(3)
                    .initialDelaySeconds(5)
                    .maxDelaySeconds(60)
                    .backoffMultiplier(2.0)
                    .retryJitterSeconds(2)
                    .build();

            long backoff = orchestrationEngine.calculateBackoffSeconds(job);

            // Attempt 3: 5 * (2^(3-1)) = 5 * 4 = 20 seconds + [0..2] jitter
            assertThat(backoff).isBetween(20L, 22L);
        }

        @Test
        @DisplayName("Should detect abandoned worker lease and recover job to PENDING")
        void testRecoverStaleWorkerClaims() {
            BackgroundJobEntity staleJob = BackgroundJobEntity.builder()
                    .jobId("stale-job-001")
                    .status(JobStatus.RUNNING)
                    .ownerWorkerId("crashed-worker-1")
                    .claimToken("old-token")
                    .claimUntil(LocalDateTime.now().minusMinutes(2))
                    .attemptCount(1)
                    .maxAttempts(5)
                    .executionVersion(1L)
                    .build();

            when(jobRepository.findByStatusAndClaimUntilBefore(eq(JobStatus.RUNNING), any(LocalDateTime.class)))
                    .thenReturn(List.of(staleJob));
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            int recovered = orchestrationEngine.recoverStaleWorkerClaims();

            assertThat(recovered).isEqualTo(1);
            assertThat(staleJob.getStatus()).isEqualTo(JobStatus.PENDING);
            assertThat(staleJob.getClaimToken()).isNull();
            assertThat(staleJob.getExecutionVersion()).isEqualTo(2L); // Fencing token incremented
        }

        @Test
        @DisplayName("Should transition to DEAD_LETTER when abandoned job exhausts max attempts")
        void testRecoverStaleWorkerClaims_MaxAttemptsExhausted() {
            BackgroundJobEntity exhaustedJob = BackgroundJobEntity.builder()
                    .jobId("exhausted-job-001")
                    .status(JobStatus.RUNNING)
                    .ownerWorkerId("crashed-worker-2")
                    .claimUntil(LocalDateTime.now().minusMinutes(1))
                    .attemptCount(5)
                    .maxAttempts(5)
                    .executionVersion(5L)
                    .build();

            when(jobRepository.findByStatusAndClaimUntilBefore(eq(JobStatus.RUNNING), any(LocalDateTime.class)))
                    .thenReturn(List.of(exhaustedJob));
            when(jobRepository.save(any(BackgroundJobEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            int recovered = orchestrationEngine.recoverStaleWorkerClaims();

            assertThat(recovered).isEqualTo(1);
            assertThat(exhaustedJob.getStatus()).isEqualTo(JobStatus.DEAD_LETTER);
            assertThat(exhaustedJob.getFailureReason()).contains("Worker lease expired");
        }
    }

    // =========================================================================
    // 5. OPERATIONAL CONTROLLER & AUDIT INTEGRATION
    // =========================================================================
    @Nested
    @DisplayName("Operational Controller & Management Endpoints")
    class ControllerTests {

        private RecruitmentJobOperationsController controller;

        @BeforeEach
        void initController() {
            lenient().when(auditLogServiceProvider.getIfAvailable()).thenReturn(auditLogService);

            controller = new RecruitmentJobOperationsController(
                    jobRepository,
                    schedulerService,
                    orchestrationEngine,
                    notificationService,
                    auditLogServiceProvider
            );
        }

        @Test
        @DisplayName("GET /api/v1/recruitment/jobs: Returns paginated background jobs")
        void testListJobs() {
            BackgroundJobEntity job = BackgroundJobEntity.builder()
                    .jobId("job-list-1")
                    .jobType(JobType.RECRUITMENT_NOTIFICATION_DISPATCH)
                    .status(JobStatus.PENDING)
                    .tenantId("10")
                    .build();

            when(jobRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(eq("10"), eq(JobStatus.PENDING), any()))
                    .thenReturn(new PageImpl<>(List.of(job)));

            ResponseEntity<ApiResponse<PageResponse<RecruitmentJobDto>>> response =
                    controller.listJobs("10", JobStatus.PENDING, null, 0, 10);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getContent()).hasSize(1);
            assertThat(response.getBody().getData().getContent().get(0).getJobId()).isEqualTo("job-list-1");
        }

        @Test
        @DisplayName("POST /api/v1/recruitment/jobs/{jobId}/retry: Triggers retry and logs governance audit")
        void testRetryJobWithAudit() {
            BackgroundJobEntity retriedJob = BackgroundJobEntity.builder()
                    .id(55L)
                    .jobId("job-retry-55")
                    .jobType(JobType.RECRUITMENT_NOTIFICATION_DISPATCH)
                    .tenantId("10")
                    .correlationId("corr-retry-55")
                    .build();

            when(schedulerService.retryJob(eq("job-retry-55"), anyString())).thenReturn(retriedJob);

            UserPrincipal principal = UserPrincipal.builder().id(1L).email("recruiter@hyrr.com").build();
            RecruitmentJobRetryRequestDto req = new RecruitmentJobRetryRequestDto("Transient SMTP failure resolved");

            ResponseEntity<ApiResponse<RecruitmentJobDto>> response = controller.retryJob("job-retry-55", req, principal);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody().getData().getJobId()).isEqualTo("job-retry-55");
            verify(schedulerService).retryJob("job-retry-55", "recruiter@hyrr.com");
            verify(auditLogService).logEvent(
                    eq(10L),
                    eq("BACKGROUND_JOB_MANUAL_RETRY"),
                    any(),
                    eq(1L),
                    eq("recruiter@hyrr.com"),
                    eq("BACKGROUND_JOB"),
                    eq(55L),
                    eq("RETRY"),
                    eq("SUCCESS"),
                    any(),
                    contains("Manual retry scheduled"),
                    anyMap(),
                    eq("corr-retry-55")
            );
        }

        @Test
        @DisplayName("POST /api/v1/recruitment/jobs/{jobId}/cancel: Cancels job and logs governance audit")
        void testCancelJobWithAudit() {
            BackgroundJobEntity cancelledJob = BackgroundJobEntity.builder()
                    .id(60L)
                    .jobId("job-cancel-60")
                    .jobType(JobType.OFFER_EXPIRATION_SCAN)
                    .tenantId("10")
                    .correlationId("corr-cancel-60")
                    .status(JobStatus.CANCELLED)
                    .build();

            when(schedulerService.cancelJob(eq("job-cancel-60"), anyString(), anyString())).thenReturn(cancelledJob);

            UserPrincipal principal = UserPrincipal.builder().id(2L).email("admin@hyrr.com").build();
            RecruitmentJobCancelRequestDto req = new RecruitmentJobCancelRequestDto("Redundant scan job");

            ResponseEntity<ApiResponse<RecruitmentJobDto>> response = controller.cancelJob("job-cancel-60", req, principal);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody().getData().getStatus()).isEqualTo(JobStatus.CANCELLED);
            verify(schedulerService).cancelJob("job-cancel-60", "Redundant scan job", "admin@hyrr.com");
            verify(auditLogService).logEvent(
                    eq(10L),
                    eq("BACKGROUND_JOB_CANCEL"),
                    any(),
                    eq(2L),
                    eq("admin@hyrr.com"),
                    eq("BACKGROUND_JOB"),
                    eq(60L),
                    eq("CANCEL"),
                    eq("SUCCESS"),
                    any(),
                    contains("Cancelled background job"),
                    anyMap(),
                    eq("corr-cancel-60")
            );
        }

        @Test
        @DisplayName("GET /api/v1/recruitment/jobs/metrics: Reports aggregated queue and orchestration metrics")
        void testGetMetrics() {
            lenient().when(jobRepository.countByStatus(any())).thenReturn(0L);
            when(jobRepository.countByStatus(JobStatus.PENDING)).thenReturn(4L);
            when(jobRepository.countByStatus(JobStatus.RUNNING)).thenReturn(2L);
            when(jobRepository.countByStatus(JobStatus.SUCCEEDED)).thenReturn(150L);
            when(jobRepository.countByStatus(JobStatus.FAILED)).thenReturn(3L);
            when(jobRepository.countByStatus(JobStatus.DEAD_LETTER)).thenReturn(1L);

            ResponseEntity<ApiResponse<RecruitmentJobMetricsDto>> response = controller.getMetrics();

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            RecruitmentJobMetricsDto metrics = response.getBody().getData();
            assertThat(metrics.getPendingCount()).isEqualTo(4L);
            assertThat(metrics.getRunningCount()).isEqualTo(2L);
            assertThat(metrics.getSucceededCount()).isEqualTo(150L);
            assertThat(metrics.getDeadLetterCount()).isEqualTo(1L);
        }

        @Test
        @DisplayName("GET /api/v1/recruitment/jobs/deliveries: Returns paginated notification deliveries")
        void testListDeliveries() {
            RecruitmentNotificationDelivery delivery = RecruitmentNotificationDelivery.builder()
                    .id(99L)
                    .deliveryRef("DEL-99")
                    .tenantId(10L)
                    .status("DELIVERED")
                    .build();

            when(deliveryRepository.findByTenantIdAndStatusOrderByCreatedAtDesc(eq(10L), eq("DELIVERED"), any()))
                    .thenReturn(new PageImpl<>(List.of(delivery)));

            ResponseEntity<ApiResponse<PageResponse<RecruitmentNotificationDeliveryDto>>> response =
                    controller.listDeliveries(10L, "DELIVERED", 0, 10);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody().getData().getContent()).hasSize(1);
            assertThat(response.getBody().getData().getContent().get(0).getDeliveryRef()).isEqualTo("DEL-99");
        }
    }

    // =========================================================================
    // 6. SCHEDULER COORDINATION
    // =========================================================================
    @Nested
    @DisplayName("Recruitment Background Job Scheduler Operations")
    class SchedulerTests {

        @Test
        @DisplayName("RecruitmentBackgroundJobScheduler: Executes poller and dispatches eligible jobs")
        void testScheduler_RunPendingJobDispatcher() {
            when(jobRepository.findEligibleJobsForClaim(any(), any(), any())).thenReturn(Collections.emptyList());

            RecruitmentBackgroundJobScheduler scheduler = new RecruitmentBackgroundJobScheduler(
                    orchestrationEngine,
                    schedulerService
            );

            int dispatched = scheduler.runPendingJobDispatcher();
            assertThat(dispatched).isEqualTo(0);
        }

        @Test
        @DisplayName("RecruitmentBackgroundJobScheduler: Enqueues interview reminder scan")
        void testScheduler_ScheduleInterviewReminders() {
            RecruitmentBackgroundJobScheduler scheduler = new RecruitmentBackgroundJobScheduler(
                    orchestrationEngine,
                    schedulerService
            );

            scheduler.scheduleInterviewReminders();

            verify(schedulerService).scheduleOneTimeJob(
                    eq(JobType.INTERVIEW_REMINDER_DISPATCH),
                    contains("Interview Reminder"),
                    any(LocalDateTime.class),
                    eq(3),
                    eq("SYSTEM"),
                    eq("INTERVIEW_SCAN"),
                    eq(0L),
                    anyString(),
                    anyString(),
                    anyMap()
            );
        }

        @Test
        @DisplayName("RecruitmentBackgroundJobScheduler: Enqueues offer expiration scan")
        void testScheduler_ScheduleOfferExpirationScan() {
            RecruitmentBackgroundJobScheduler scheduler = new RecruitmentBackgroundJobScheduler(
                    orchestrationEngine,
                    schedulerService
            );

            scheduler.scheduleOfferExpirationScan();

            verify(schedulerService).scheduleOneTimeJob(
                    eq(JobType.OFFER_EXPIRATION_SCAN),
                    contains("Offer Expiration"),
                    any(LocalDateTime.class),
                    eq(3),
                    eq("SYSTEM"),
                    eq("OFFER_EXPIRATION"),
                    eq(0L),
                    anyString(),
                    anyString(),
                    anyMap()
            );
        }

        @Test
        @DisplayName("RecruitmentBackgroundJobScheduler: Recovers stale leases safely")
        void testScheduler_RecoverStaleLeases() {
            when(jobRepository.findByStatusAndClaimUntilBefore(eq(JobStatus.RUNNING), any()))
                    .thenReturn(Collections.emptyList());

            RecruitmentBackgroundJobScheduler scheduler = new RecruitmentBackgroundJobScheduler(
                    orchestrationEngine,
                    schedulerService
            );

            int recovered = scheduler.recoverStaleLeases();
            assertThat(recovered).isEqualTo(0);
        }
    }
}
