package com.hyrrapp.notification.explainability;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.controller.AdminNotificationQualityAndExplainabilityController;
import com.hyrrapp.notification.controller.NotificationController;
import com.hyrrapp.notification.decision.*;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.feedback.*;
import com.hyrrapp.notification.quality.*;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.security.NotificationPrincipal;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 32: Comprehensive Verification Suite for Notification Policy Explainability,
 * Recipient Feedback, and Delivery Quality Monitoring.
 */
@ExtendWith(MockitoExtension.class)
class Module32NotificationExplainabilityFeedbackAndQualityTest {

    @Mock
    private NotificationDecisionAuditRepository decisionAuditRepository;

    @Mock
    private NotificationFeedbackRepository feedbackRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Mock
    private NotificationConsentPolicyEvaluator consentPolicyEvaluator;

    private NotificationExplainabilityServiceImpl explainabilityService;
    private NotificationFeedbackServiceImpl feedbackService;
    private NotificationQualityMetricsServiceImpl qualityMetricsService;
    private AdminNotificationQualityAndExplainabilityController adminController;

    private static final Long TENANT_ID = 1001L;
    private static final Long USER_ID = 2001L;

    @BeforeEach
    void setUp() {
        InternalTenantContext.setTenantId(TENANT_ID);

        explainabilityService = new NotificationExplainabilityServiceImpl(
                decisionAuditRepository,
                notificationRepository,
                feedbackRepository
        );

        feedbackService = new NotificationFeedbackServiceImpl(
                feedbackRepository,
                notificationRepository,
                consentPolicyEvaluator
        );

        qualityMetricsService = new NotificationQualityMetricsServiceImpl(
                decisionAuditRepository,
                deliveryRecordRepository,
                notificationRepository,
                feedbackRepository
        );

        adminController = new AdminNotificationQualityAndExplainabilityController(
                explainabilityService,
                qualityMetricsService,
                feedbackService
        );
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    // =========================================================================
    // 1. Explainability & Audit Persistence Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Decision Explainability & Audit Persistence")
    class ExplainabilityAuditTests {

        @Test
        @DisplayName("Record decision audit correctly persists structured decision evidence")
        void testRecordDecisionAudit_persistsStructuredEvidence() {
            NotificationDecisionResult decision = NotificationDecisionResult.builder()
                    .decisionId("dec-abc-123")
                    .outcome(NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE)
                    .effectivePriority(NotificationPriority.HIGH)
                    .selectedChannels(new LinkedHashSet<>(List.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL)))
                    .reasonCodes(List.of(NotificationDecisionReasonCode.RELEVANT_OPERATIONAL, NotificationDecisionReasonCode.CHANNEL_SELECTED))
                    .explanation("Immediate delivery eligible on all requested channels")
                    .matchedPolicyKey("INTERVIEW_POLICY")
                    .matchedPolicyVersion(2)
                    .correlationId("corr-111")
                    .idempotencyKey("idemp-222")
                    .fallbackApplied(false)
                    .dryRun(false)
                    .build();

            when(decisionAuditRepository.save(any(NotificationDecisionAudit.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            NotificationDecisionAudit audit = explainabilityService.recordDecisionAudit(
                    decision, 501L, TENANT_ID, USER_ID, "INTERVIEW_SCHEDULED");

            assertThat(audit).isNotNull();
            assertThat(audit.getDecisionId()).isEqualTo("dec-abc-123");
            assertThat(audit.getNotificationId()).isEqualTo(501L);
            assertThat(audit.getTenantId()).isEqualTo(TENANT_ID);
            assertThat(audit.getUserId()).isEqualTo(USER_ID);
            assertThat(audit.getEventType()).isEqualTo("INTERVIEW_SCHEDULED");
            assertThat(audit.getOutcome()).isEqualTo(NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE);
            assertThat(audit.getEffectivePriority()).isEqualTo(NotificationPriority.HIGH);
            assertThat(audit.getSelectedChannels()).contains("IN_APP", "EMAIL");
            assertThat(audit.getReasonCodes()).contains("RELEVANT_OPERATIONAL", "CHANNEL_SELECTED");
            assertThat(audit.getPrimaryReasonCode()).isEqualTo(NotificationDecisionReasonCode.RELEVANT_OPERATIONAL);

            verify(decisionAuditRepository, times(1)).save(any(NotificationDecisionAudit.class));
        }

        @Test
        @DisplayName("Suppression decision is recorded with explicit suppression reason and null notificationId")
        void testRecordDecisionAudit_suppressionRecordedWithReason() {
            NotificationDecisionResult decision = NotificationDecisionResult.builder()
                    .decisionId("dec-supp-999")
                    .outcome(NotificationDecisionOutcome.SUPPRESSED)
                    .effectivePriority(NotificationPriority.LOW)
                    .reasonCodes(List.of(NotificationDecisionReasonCode.IRRELEVANT_ALREADY_DELIVERED))
                    .explanation("Suppressed duplicate delivery via idempotency key")
                    .idempotencyKey("key-duplicate-1")
                    .build();

            when(decisionAuditRepository.save(any(NotificationDecisionAudit.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            NotificationDecisionAudit audit = explainabilityService.recordDecisionAudit(
                    decision, null, TENANT_ID, USER_ID, "APPLICATION_STATUS_CHANGED");

            assertThat(audit.getOutcome()).isEqualTo(NotificationDecisionOutcome.SUPPRESSED);
            assertThat(audit.getNotificationId()).isNull();
            assertThat(audit.getPrimaryReasonCode()).isEqualTo(NotificationDecisionReasonCode.IRRELEVANT_ALREADY_DELIVERED);
        }

        @Test
        @DisplayName("Linking decision to notification updates notification ID correctly")
        void testLinkDecisionToNotification() {
            NotificationDecisionAudit existing = NotificationDecisionAudit.builder()
                    .decisionId("dec-link-1")
                    .notificationId(null)
                    .build();

            when(decisionAuditRepository.findByDecisionId("dec-link-1")).thenReturn(Optional.of(existing));

            explainabilityService.linkDecisionToNotification("dec-link-1", 777L);

            assertThat(existing.getNotificationId()).isEqualTo(777L);
            verify(decisionAuditRepository).save(existing);
        }

        @Test
        @DisplayName("Recipient explanation endpoint returns sanitized, user-friendly explanation")
        void testGetExplanationForRecipient_sanitizedUserView() {
            Notification notification = Notification.builder()
                    .id(100L)
                    .userId(USER_ID)
                    .tenantId(TENANT_ID)
                    .title("Interview Scheduled")
                    .type(NotificationType.INTERVIEW_CREATED)
                    .channel(NotificationChannel.IN_APP)
                    .status(NotificationStatus.READ)
                    .lifecycleStatus(NotificationLifecycleStatus.COMPLETED)
                    .priority(NotificationPriority.HIGH)
                    .createdAt(LocalDateTime.now())
                    .build();

            NotificationDecisionAudit audit = NotificationDecisionAudit.builder()
                    .decisionId("dec-100")
                    .notificationId(100L)
                    .tenantId(TENANT_ID)
                    .outcome(NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE)
                    .selectedChannels("IN_APP,EMAIL")
                    .reasonCodes("RELEVANT_OPERATIONAL,CHANNEL_SELECTED")
                    .fallbackApplied(false)
                    .build();

            when(notificationRepository.findById(100L)).thenReturn(Optional.of(notification));
            when(decisionAuditRepository.findByNotificationId(100L)).thenReturn(Optional.of(audit));
            when(feedbackRepository.findByNotificationIdAndUserId(100L, USER_ID)).thenReturn(Optional.empty());

            NotificationExplanationResponse response = explainabilityService.getExplanationForRecipient(100L, USER_ID, TENANT_ID);

            assertThat(response).isNotNull();
            assertThat(response.getNotificationId()).isEqualTo(100L);
            assertThat(response.getTitle()).isEqualTo("Interview Scheduled");
            assertThat(response.getOutcome()).isEqualTo(NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE);
            assertThat(response.getSelectedChannels()).contains(NotificationChannel.IN_APP, NotificationChannel.EMAIL);
            assertThat(response.isRead()).isTrue();
            assertThat(response.isQuietHoursApplied()).isFalse();
            assertThat(response.isFallbackApplied()).isFalse();
            assertThat(response.getUserVisibleExplanation()).contains("preferences");
        }

        @Test
        @DisplayName("Recipient explanation flags quiet hours deferral accurately")
        void testGetExplanationForRecipient_quietHoursFlagged() {
            Notification notification = Notification.builder()
                    .id(101L)
                    .userId(USER_ID)
                    .tenantId(TENANT_ID)
                    .title("Weekly Digest")
                    .status(NotificationStatus.UNREAD)
                    .lifecycleStatus(NotificationLifecycleStatus.PENDING)
                    .priority(NotificationPriority.LOW)
                    .build();

            NotificationDecisionAudit audit = NotificationDecisionAudit.builder()
                    .decisionId("dec-101")
                    .notificationId(101L)
                    .tenantId(TENANT_ID)
                    .outcome(NotificationDecisionOutcome.ELIGIBLE_DEFERRED)
                    .selectedChannels("IN_APP")
                    .reasonCodes("DEFERRED_QUIET_HOURS")
                    .fallbackApplied(false)
                    .build();

            when(notificationRepository.findById(101L)).thenReturn(Optional.of(notification));
            when(decisionAuditRepository.findByNotificationId(101L)).thenReturn(Optional.of(audit));

            NotificationExplanationResponse response = explainabilityService.getExplanationForRecipient(101L, USER_ID, TENANT_ID);

            assertThat(response.isQuietHoursApplied()).isTrue();
            assertThat(response.getUserVisibleExplanation()).contains("quiet hours");
        }

        @Test
        @DisplayName("Recipient explanation rejects unauthorized user or cross-tenant access")
        void testGetExplanationForRecipient_rejectsUnauthorizedOrCrossTenant() {
            Notification notification = Notification.builder()
                    .id(102L)
                    .userId(9999L) // Different user
                    .tenantId(TENANT_ID)
                    .build();

            when(notificationRepository.findById(102L)).thenReturn(Optional.of(notification));

            assertThatThrownBy(() -> explainabilityService.getExplanationForRecipient(102L, USER_ID, TENANT_ID))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("not authorized");
        }
    }

    // =========================================================================
    // 2. Delivery Quality Metrics Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Delivery Quality Metrics Measurement")
    class QualityMetricsTests {

        @Test
        @DisplayName("Quality metrics calculates stage counts and derived rates accurately")
        void testQualityMetrics_calculatesCountsAndRates() {
            when(decisionAuditRepository.countSince(eq(TENANT_ID), any(LocalDateTime.class))).thenReturn(100L);
            when(decisionAuditRepository.countByOutcomeSince(eq(TENANT_ID), eq(NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE), any(LocalDateTime.class))).thenReturn(80L);
            when(decisionAuditRepository.countByOutcomeSince(eq(TENANT_ID), eq(NotificationDecisionOutcome.PARTIALLY_ELIGIBLE), any(LocalDateTime.class))).thenReturn(10L);
            when(decisionAuditRepository.countByOutcomeSince(eq(TENANT_ID), eq(NotificationDecisionOutcome.ELIGIBLE_DEFERRED), any(LocalDateTime.class))).thenReturn(5L);
            when(decisionAuditRepository.countByOutcomeSince(eq(TENANT_ID), eq(NotificationDecisionOutcome.SUPPRESSED), any(LocalDateTime.class))).thenReturn(5L);

            when(deliveryRecordRepository.countByCreatedAtBetween(any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(90L);
            when(deliveryRecordRepository.countByStatusAndCreatedAtBetween(eq(NotificationDeliveryRecord.DeliveryStatus.SENT), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(10L);
            when(deliveryRecordRepository.countByStatusAndCreatedAtBetween(eq(NotificationDeliveryRecord.DeliveryStatus.DELIVERED), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(75L);
            when(deliveryRecordRepository.countByStatusAndCreatedAtBetween(eq(NotificationDeliveryRecord.DeliveryStatus.FAILED), any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(5L);

            when(feedbackRepository.countSince(eq(TENANT_ID), any(LocalDateTime.class))).thenReturn(20L);
            when(feedbackRepository.countByTypeSince(eq(TENANT_ID), eq(FeedbackType.HELPFUL), any(LocalDateTime.class))).thenReturn(18L);

            NotificationQualityMetricsResponse metrics = qualityMetricsService.getQualityMetrics("24h", null, null, TENANT_ID);

            assertThat(metrics).isNotNull();
            assertThat(metrics.getTotalDecisions()).isEqualTo(100L);
            assertThat(metrics.getEligibleCount()).isEqualTo(90L);
            assertThat(metrics.getDeferredCount()).isEqualTo(5L);
            assertThat(metrics.getSuppressedCount()).isEqualTo(5L);
            assertThat(metrics.getDispatchAttemptCount()).isEqualTo(90L);
            assertThat(metrics.getProviderAcceptedCount()).isEqualTo(85L); // 10 SENT + 75 DELIVERED
            assertThat(metrics.getConfirmedDeliveredCount()).isEqualTo(75L);
            assertThat(metrics.getTerminalFailedCount()).isEqualTo(5L);

            // Provider acceptance rate: 85 / 90 = 0.9444
            assertThat(metrics.getProviderAcceptanceRate()).isEqualTo(0.9444);
            // Confirmed delivery rate: 75 / 90 = 0.8333
            assertThat(metrics.getConfirmedDeliveryRate()).isEqualTo(0.8333);
            // Terminal failure rate: 5 / 90 = 0.0556
            assertThat(metrics.getTerminalFailureRate()).isEqualTo(0.0556);
            // Feedback helpful rate: 18 / 20 = 0.9000
            assertThat(metrics.getFeedbackHelpfulRate()).isEqualTo(0.9000);
        }

        @Test
        @DisplayName("Quality metrics handles zero activity gracefully without division by zero")
        void testQualityMetrics_handlesZeroActivity() {
            when(decisionAuditRepository.countSince(eq(TENANT_ID), any(LocalDateTime.class))).thenReturn(0L);
            when(deliveryRecordRepository.countByCreatedAtBetween(any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(0L);
            when(feedbackRepository.countSince(eq(TENANT_ID), any(LocalDateTime.class))).thenReturn(0L);

            NotificationQualityMetricsResponse metrics = qualityMetricsService.getQualityMetrics("1h", null, null, TENANT_ID);

            assertThat(metrics.getTotalDecisions()).isEqualTo(0L);
            assertThat(metrics.getDispatchAttemptCount()).isEqualTo(0L);
            assertThat(metrics.getSuppressionRate()).isEqualTo(0.0);
            assertThat(metrics.getTerminalFailureRate()).isEqualTo(0.0);
            assertThat(metrics.getProviderAcceptanceRate()).isEqualTo(1.0); // Clean baseline default
        }
    }

    // =========================================================================
    // 3. Recipient Feedback Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Recipient Feedback & Privacy Protection")
    class RecipientFeedbackTests {

        @Test
        @DisplayName("Authorized recipient can submit feedback successfully")
        void testSubmitFeedback_success() {
            Notification notification = Notification.builder()
                    .id(200L)
                    .userId(USER_ID)
                    .tenantId(TENANT_ID)
                    .title("Offer Letter Ready")
                    .correlationId("corr-200")
                    .build();

            when(notificationRepository.findById(200L)).thenReturn(Optional.of(notification));
            when(feedbackRepository.findByNotificationIdAndUserId(200L, USER_ID)).thenReturn(Optional.empty());
            when(feedbackRepository.save(any(NotificationFeedback.class))).thenAnswer(inv -> inv.getArgument(0));

            SubmitFeedbackRequest request = SubmitFeedbackRequest.builder()
                    .feedbackType(FeedbackType.HELPFUL)
                    .comment("Prompt and clear information")
                    .build();

            NotificationFeedbackResponse response = feedbackService.submitFeedback(200L, USER_ID, TENANT_ID, request);

            assertThat(response).isNotNull();
            assertThat(response.getNotificationId()).isEqualTo(200L);
            assertThat(response.getUserId()).isEqualTo(USER_ID);
            assertThat(response.getFeedbackType()).isEqualTo(FeedbackType.HELPFUL);
            assertThat(response.getComment()).isEqualTo("Prompt and clear information");
            assertThat(response.getStatus()).isEqualTo(FeedbackStatus.SUBMITTED);

            verify(feedbackRepository).save(any(NotificationFeedback.class));
        }

        @Test
        @DisplayName("Submitting feedback again for the same notification updates idempotently")
        void testSubmitFeedback_idempotentUpdate() {
            Notification notification = Notification.builder()
                    .id(201L)
                    .userId(USER_ID)
                    .tenantId(TENANT_ID)
                    .build();

            NotificationFeedback existing = NotificationFeedback.builder()
                    .id(1L)
                    .notificationId(201L)
                    .userId(USER_ID)
                    .tenantId(TENANT_ID)
                    .feedbackType(FeedbackType.UNHELPFUL)
                    .comment("Old comment")
                    .status(FeedbackStatus.SUBMITTED)
                    .build();

            when(notificationRepository.findById(201L)).thenReturn(Optional.of(notification));
            when(feedbackRepository.findByNotificationIdAndUserId(201L, USER_ID)).thenReturn(Optional.of(existing));
            when(feedbackRepository.save(any(NotificationFeedback.class))).thenAnswer(inv -> inv.getArgument(0));

            SubmitFeedbackRequest request = SubmitFeedbackRequest.builder()
                    .feedbackType(FeedbackType.HELPFUL)
                    .comment("Updated rating after checking inbox")
                    .build();

            NotificationFeedbackResponse response = feedbackService.submitFeedback(201L, USER_ID, TENANT_ID, request);

            assertThat(response.getFeedbackType()).isEqualTo(FeedbackType.HELPFUL);
            assertThat(response.getComment()).isEqualTo("Updated rating after checking inbox");
            assertThat(existing.getFeedbackType()).isEqualTo(FeedbackType.HELPFUL);
        }

        @Test
        @DisplayName("User cannot submit feedback for another user's notification")
        void testSubmitFeedback_rejectsUnauthorizedUser() {
            Notification notification = Notification.builder()
                    .id(202L)
                    .userId(8888L) // Different user
                    .tenantId(TENANT_ID)
                    .build();

            when(notificationRepository.findById(202L)).thenReturn(Optional.of(notification));

            SubmitFeedbackRequest request = SubmitFeedbackRequest.builder()
                    .feedbackType(FeedbackType.IRRELEVANT)
                    .build();

            assertThatThrownBy(() -> feedbackService.submitFeedback(202L, USER_ID, TENANT_ID, request))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("not authorized");
        }

        @Test
        @DisplayName("Cross-tenant feedback submission is rejected")
        void testSubmitFeedback_rejectsCrossTenant() {
            Notification notification = Notification.builder()
                    .id(203L)
                    .userId(USER_ID)
                    .tenantId(9999L) // Target belongs to company 9999
                    .build();

            when(notificationRepository.findById(203L)).thenReturn(Optional.of(notification));

            SubmitFeedbackRequest request = SubmitFeedbackRequest.builder()
                    .feedbackType(FeedbackType.HELPFUL)
                    .build();

            assertThatThrownBy(() -> feedbackService.submitFeedback(203L, USER_ID, TENANT_ID, request))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Tenant isolation violation");
        }

        @Test
        @DisplayName("Oversized comments are safely truncated to maximum 500 characters")
        void testSubmitFeedback_truncatesOversizedComment() {
            Notification notification = Notification.builder()
                    .id(204L)
                    .userId(USER_ID)
                    .tenantId(TENANT_ID)
                    .build();

            when(notificationRepository.findById(204L)).thenReturn(Optional.of(notification));
            when(feedbackRepository.findByNotificationIdAndUserId(204L, USER_ID)).thenReturn(Optional.empty());
            when(feedbackRepository.save(any(NotificationFeedback.class))).thenAnswer(inv -> inv.getArgument(0));

            String longComment = "A".repeat(650);
            SubmitFeedbackRequest request = SubmitFeedbackRequest.builder()
                    .feedbackType(FeedbackType.UNWANTED)
                    .comment(longComment)
                    .build();

            NotificationFeedbackResponse response = feedbackService.submitFeedback(204L, USER_ID, TENANT_ID, request);

            assertThat(response.getComment()).hasSize(500);
        }
    }

    // =========================================================================
    // 4. REST Controller & Diagnostic Access Controls
    // =========================================================================
    @Nested
    @DisplayName("4. REST Controller & Diagnostic Access Controls")
    class ControllerAccessTests {

        @Test
        @DisplayName("Admin can search decision audits for their tenant")
        void testAdminSearchDecisionAudits_success() {
            NotificationDecisionAudit audit = NotificationDecisionAudit.builder()
                    .decisionId("dec-search-1")
                    .tenantId(TENANT_ID)
                    .userId(USER_ID)
                    .outcome(NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE)
                    .effectivePriority(NotificationPriority.NORMAL)
                    .selectedChannels("IN_APP")
                    .evaluatedAt(LocalDateTime.now())
                    .build();

            Page<NotificationDecisionAudit> page = new PageImpl<>(List.of(audit));
            when(decisionAuditRepository.findTenantSafeFiltered(eq(TENANT_ID), isNull(), isNull(), isNull(), any(Pageable.class)))
                    .thenReturn(page);

            Authentication auth = new UsernamePasswordAuthenticationToken(
                    "admin-user", "cred", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

            ResponseEntity<ApiResponse<PageResponse<AdminDecisionExplanationResponse>>> response =
                    adminController.searchDecisionAudits(null, null, null, 0, 20, "desc", auth);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getContent()).hasSize(1);
            assertThat(response.getBody().getData().getContent().get(0).getDecisionId()).isEqualTo("dec-search-1");
        }

        @Test
        @DisplayName("Admin cannot inspect decision audit belonging to another tenant")
        void testAdminGetDecisionExplanation_crossTenantRejected() {
            NotificationDecisionAudit crossTenantAudit = NotificationDecisionAudit.builder()
                    .decisionId("dec-cross-1")
                    .tenantId(8888L) // Belongs to company 8888
                    .outcome(NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE)
                    .build();

            when(decisionAuditRepository.findByDecisionId("dec-cross-1")).thenReturn(Optional.of(crossTenantAudit));

            // Caller is tenant 1001 with ROLE_ADMIN (not superadmin)
            Authentication auth = new UsernamePasswordAuthenticationToken(
                    "tenant-admin", "cred", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));

            assertThatThrownBy(() -> adminController.getDecisionExplanation("dec-cross-1", auth))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Tenant isolation violation");
        }

        @Test
        @DisplayName("Super Admin can inspect decisions across all tenants")
        void testSuperAdminGetDecisionExplanation_permitted() {
            NotificationDecisionAudit crossTenantAudit = NotificationDecisionAudit.builder()
                    .decisionId("dec-cross-2")
                    .tenantId(8888L)
                    .outcome(NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE)
                    .effectivePriority(NotificationPriority.HIGH)
                    .selectedChannels("EMAIL")
                    .evaluatedAt(LocalDateTime.now())
                    .build();

            when(decisionAuditRepository.findByDecisionId("dec-cross-2")).thenReturn(Optional.of(crossTenantAudit));

            Authentication superAuth = new UsernamePasswordAuthenticationToken(
                    "superadmin-user", "cred", List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")));

            ResponseEntity<ApiResponse<AdminDecisionExplanationResponse>> response =
                    adminController.getDecisionExplanation("dec-cross-2", superAuth);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getTenantId()).isEqualTo(8888L);
        }
    }
}
