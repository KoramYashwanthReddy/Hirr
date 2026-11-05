package com.hyrrapp.notification.decision;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.catalog.NotificationFeatureCatalog;
import com.hyrrapp.notification.catalog.NotificationFeatureCatalogImpl;
import com.hyrrapp.notification.catalog.NotificationFeatureId;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService;
import com.hyrrapp.notification.enforcement.CompanyEntitlementDto;
import com.hyrrapp.notification.enforcement.SubscriptionEntitlementClient;
import com.hyrrapp.notification.entity.*;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator;
import com.hyrrapp.notification.service.NotificationPolicyService;
import com.hyrrapp.notification.service.QuietHoursEvaluationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 31: Comprehensive Verification Suite for Notification Relevance Rules,
 * Delivery Prioritization, and Channel Selection.
 */
@ExtendWith(MockitoExtension.class)
class Module31NotificationRelevancePriorityAndChannelSelectionTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationPreferenceRepository preferenceRepository;

    @Mock
    private QuietHoursEvaluationService quietHoursEvaluationService;

    @Mock
    private EmailSuppressionAndRecoveryService emailSuppressionService;

    @Mock
    private SubscriptionEntitlementClient entitlementClient;

    @Mock
    private NotificationPolicyService policyService;

    private NotificationFeatureCatalog featureCatalog;
    private NotificationConsentPolicyEvaluator consentPolicyEvaluator;
    private NotificationRelevanceEvaluator relevanceEvaluator;
    private NotificationPriorityAssigner priorityAssigner;
    private NotificationChannelSelector channelSelector;
    private NotificationDecisionEngine decisionEngine;
    private NotificationDecisionController controller;

    @BeforeEach
    void setUp() {
        InternalTenantContext.clear();

        // 1. Feature Catalog initialization
        featureCatalog = new NotificationFeatureCatalogImpl();
        ((NotificationFeatureCatalogImpl) featureCatalog).init();

        // 2. Consent Policy Evaluator
        consentPolicyEvaluator = new NotificationConsentPolicyEvaluator(preferenceRepository);

        // 3. Relevance Evaluator
        relevanceEvaluator = new NotificationRelevanceEvaluator(
                notificationRepository,
                consentPolicyEvaluator
        );

        // 4. Priority Assigner
        priorityAssigner = new NotificationPriorityAssigner();

        // 5. Providers for Channel Selector & Engine
        @SuppressWarnings("unchecked")
        ObjectProvider<EmailSuppressionAndRecoveryService> suppressionProvider = mock(ObjectProvider.class);
        lenient().when(suppressionProvider.getIfAvailable()).thenReturn(emailSuppressionService);

        @SuppressWarnings("unchecked")
        ObjectProvider<SubscriptionEntitlementClient> entitlementProvider = mock(ObjectProvider.class);
        lenient().when(entitlementProvider.getIfAvailable()).thenReturn(entitlementClient);

        @SuppressWarnings("unchecked")
        ObjectProvider<NotificationPolicyService> policyServiceProvider = mock(ObjectProvider.class);
        lenient().when(policyServiceProvider.getIfAvailable()).thenReturn(policyService);

        // 6. Channel Selector
        channelSelector = new NotificationChannelSelector(
                featureCatalog,
                preferenceRepository,
                quietHoursEvaluationService,
                suppressionProvider,
                entitlementProvider
        );

        // 7. Decision Engine
        decisionEngine = new NotificationDecisionEngine(
                relevanceEvaluator,
                priorityAssigner,
                channelSelector,
                featureCatalog,
                policyServiceProvider
        );

        // 8. Controller
        controller = new NotificationDecisionController(decisionEngine);
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    @Nested
    @DisplayName("1. Notification Relevance Evaluation Tests")
    class RelevanceEvaluationTests {

        @Test
        @DisplayName("Relevant operational event should be accepted")
        void testSupportedRelevantEvent_accepted() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(101L)
                    .userEmail("candidate@test.local")
                    .type(NotificationType.APPLICATION_CREATED)
                    .title("Application Received")
                    .message("Your application was received")
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.isDispatchPermitted()).isTrue();
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.RELEVANT_TRANSACTIONAL);
            assertThat(result.getEffectivePriority()).isEqualTo(NotificationPriority.NORMAL);
        }

        @Test
        @DisplayName("Missing notification type or coordinates should be rejected")
        void testUnsupportedType_rejected() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(null)
                    .type(null)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.getOutcome()).isEqualTo(NotificationDecisionOutcome.REJECTED);
            assertThat(result.isDispatchPermitted()).isFalse();
        }

        @Test
        @DisplayName("Deactivated recipient should suppress optional/transactional events")
        void testDeactivatedRecipient_suppressedForOptionalNotifications() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(102L)
                    .userEmail("inactive@test.local")
                    .type(NotificationType.NETWORK_NEW_FOLLOWER)
                    .recipientAccountActive(false)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.getOutcome()).isEqualTo(NotificationDecisionOutcome.SUPPRESSED);
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.IRRELEVANT_RECIPIENT_INACTIVE);
            assertThat(result.isDispatchPermitted()).isFalse();
        }

        @Test
        @DisplayName("Deactivated recipient MUST still receive essential security notifications")
        void testDeactivatedRecipient_allowedForMandatorySecurity() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(103L)
                    .userEmail("security@test.local")
                    .type(NotificationType.AUTH_PASSWORD_RESET_REQUESTED)
                    .recipientAccountActive(false)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.getOutcome()).isIn(NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE, NotificationDecisionOutcome.PARTIALLY_ELIGIBLE);
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.RELEVANT_SECURITY_MANDATORY);
            assertThat(result.getEffectivePriority()).isEqualTo(NotificationPriority.CRITICAL);
        }

        @Test
        @DisplayName("Already delivered notification with same idempotencyKey should be suppressed as duplicate")
        void testDuplicateEvent_idempotencySuppressed() {
            String key = "notif-idemp-dup-104";
            Notification existing = Notification.builder()
                    .id(50L)
                    .idempotencyKey(key)
                    .lifecycleStatus(NotificationLifecycleStatus.COMPLETED)
                    .status(NotificationStatus.READ)
                    .build();

            when(notificationRepository.findByIdempotencyKey(key)).thenReturn(Optional.of(existing));

            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(104L)
                    .userEmail("dup@test.local")
                    .type(NotificationType.APPLICATION_STATUS_CHANGED)
                    .idempotencyKey(key)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.getOutcome()).isEqualTo(NotificationDecisionOutcome.SUPPRESSED);
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.IRRELEVANT_ALREADY_DELIVERED);
            assertThat(result.isDispatchPermitted()).isFalse();
        }

        @Test
        @DisplayName("Expired notification event should be suppressed as stale")
        void testStaleEvent_suppressed() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(105L)
                    .userEmail("stale@test.local")
                    .type(NotificationType.INTERVIEW_REMINDER)
                    .expiresAt(LocalDateTime.now().minusHours(2)) // Already expired
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.getOutcome()).isEqualTo(NotificationDecisionOutcome.SUPPRESSED);
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.IRRELEVANT_STALE_EVENT);
        }

        @Test
        @DisplayName("Cross-tenant notification request must be rejected with CROSS_TENANT_VIOLATION")
        void testCrossTenantViolation_rejected() {
            InternalTenantContext.setTenantId(9001L); // Bound tenant is 9001

            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .tenantId(9002L) // Request targets company 9002
                    .userId(106L)
                    .userEmail("crosstenant@test.local")
                    .type(NotificationType.APPLICATION_CREATED)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.getOutcome()).isEqualTo(NotificationDecisionOutcome.REJECTED);
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.CROSS_TENANT_VIOLATION);
        }
    }

    @Nested
    @DisplayName("2. Delivery Prioritization & Inflation Safety Tests")
    class PrioritizationTests {

        @Test
        @DisplayName("Essential security events must map deterministically to CRITICAL priority")
        void testPriority_securityMappedToCritical() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(201L)
                    .userEmail("sec@test.local")
                    .type(NotificationType.AUTH_SECURITY_ACCOUNT_CHANGED)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.getEffectivePriority()).isEqualTo(NotificationPriority.CRITICAL);
        }

        @Test
        @DisplayName("Urgent operational deadlines and SLA warnings must map to HIGH priority")
        void testPriority_operationalDeadlinesMappedToHigh() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(202L)
                    .userEmail("deadline@test.local")
                    .type(NotificationType.INTERVIEW_REMINDER)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.getEffectivePriority()).isEqualTo(NotificationPriority.HIGH);
        }

        @Test
        @DisplayName("General social/network events must map to LOW priority")
        void testPriority_socialMappedToLow() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(203L)
                    .userEmail("network@test.local")
                    .type(NotificationType.NETWORK_NEW_FOLLOWER)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.getEffectivePriority()).isEqualTo(NotificationPriority.LOW);
        }

        @Test
        @DisplayName("Untrusted client requesting CRITICAL for optional event must be clamped to HIGH")
        void testPriority_inflationDenied() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(204L)
                    .userEmail("inflated@test.local")
                    .type(NotificationType.APPLICATION_CREATED) // Transactional, not essential security
                    .requestedPriority(NotificationPriority.CRITICAL) // Client attempts inflation
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            // Must NOT grant CRITICAL
            assertThat(result.getEffectivePriority()).isEqualTo(NotificationPriority.HIGH);
        }
    }

    @Nested
    @DisplayName("3. Channel Selection, Preferences & Fallback Tests")
    class ChannelSelectionTests {

        @Test
        @DisplayName("Default candidate channels should select IN_APP and EMAIL when eligible")
        void testChannel_inAppAndEmailSelected() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(301L)
                    .userEmail("valid@test.local")
                    .type(NotificationType.APPLICATION_STATUS_CHANGED)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.isChannelSelected(NotificationChannel.IN_APP)).isTrue();
            assertThat(result.isChannelSelected(NotificationChannel.EMAIL)).isTrue();
            assertThat(result.getOutcome()).isIn(NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE, NotificationDecisionOutcome.PARTIALLY_ELIGIBLE);
        }

        @Test
        @DisplayName("Recipient preference disabling email should exclude EMAIL and retain IN_APP")
        void testChannel_preferenceDisablesEmail() {
            Long userId = 302L;
            NotificationPreference pref = NotificationPreference.builder()
                    .userId(userId)
                    .enabled(true)
                    .inAppNotificationsEnabled(true)
                    .emailNotificationsEnabled(false) // User opt-out
                    .build();

            when(preferenceRepository.findByUserId(userId)).thenReturn(Optional.of(pref));

            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(userId)
                    .userEmail("optout@test.local")
                    .type(NotificationType.APPLICATION_STATUS_CHANGED)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.isChannelSelected(NotificationChannel.IN_APP)).isTrue();
            assertThat(result.isChannelSelected(NotificationChannel.EMAIL)).isFalse();
            assertThat(result.getSuppressedChannels()).containsKey(NotificationChannel.EMAIL);
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.PREFERENCE_CHANNEL_DISABLED);
        }

        @Test
        @DisplayName("Recipient preference disabling category should mark notification INELIGIBLE")
        void testChannel_preferenceDisablesCategory() {
            Long userId = 303L;
            NotificationPreference pref = NotificationPreference.builder()
                    .userId(userId)
                    .enabled(true)
                    .inAppNotificationsEnabled(true)
                    .emailNotificationsEnabled(true)
                    .applicationNotificationsEnabled(false) // Opt-out of application category
                    .build();

            when(preferenceRepository.findByUserId(userId)).thenReturn(Optional.of(pref));

            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(userId)
                    .userEmail("category@test.local")
                    .type(NotificationType.APPLICATION_CREATED)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.getOutcome()).isEqualTo(NotificationDecisionOutcome.INELIGIBLE);
            assertThat(result.getSelectedChannels()).isEmpty();
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.PREFERENCE_CATEGORY_DISABLED);
        }

        @Test
        @DisplayName("Mandatory security notifications must bypass user category opt-outs")
        void testChannel_mandatorySecurityBypassesPreferences() {
            Long userId = 304L;
            NotificationPreference pref = NotificationPreference.builder()
                    .userId(userId)
                    .enabled(false) // User disabled everything
                    .inAppNotificationsEnabled(false)
                    .emailNotificationsEnabled(false)
                    .build();

            when(preferenceRepository.findByUserId(userId)).thenReturn(Optional.of(pref));

            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(userId)
                    .userEmail("sec@test.local")
                    .type(NotificationType.AUTH_PASSWORD_RESET_REQUESTED)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            // Mandatory security overrides user opt-outs on essential channels
            assertThat(result.isChannelSelected(NotificationChannel.EMAIL)).isTrue();
            assertThat(result.isChannelSelected(NotificationChannel.IN_APP)).isTrue();
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.MANDATORY_SECURITY_OVERRIDE);
        }

        @Test
        @DisplayName("Non-security notifications during quiet hours must be marked ELIGIBLE_DEFERRED")
        void testChannel_quietHoursDefersDelivery() {
            Long userId = 305L;
            NotificationPreference pref = NotificationPreference.builder()
                    .userId(userId)
                    .enabled(true)
                    .quietHoursEnabled(true)
                    .build();

            when(preferenceRepository.findByUserId(userId)).thenReturn(Optional.of(pref));
            when(quietHoursEvaluationService.isInQuietHours(eq(pref))).thenReturn(true);

            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(userId)
                    .userEmail("quiet@test.local")
                    .type(NotificationType.INTERVIEW_REMINDER)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.getOutcome()).isEqualTo(NotificationDecisionOutcome.ELIGIBLE_DEFERRED);
            assertThat(result.isDeferred()).isTrue();
            assertThat(result.getDeferredChannels()).isNotEmpty();
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.DEFERRED_QUIET_HOURS);
        }

        @Test
        @DisplayName("SMS and PUSH channels must be excluded as CHANNEL_NOT_OPERATIONAL")
        void testChannel_nonOperationalChannelsExcluded() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(306L)
                    .recipientPhone("+1234567890")
                    .requestedChannel(NotificationChannel.SMS)
                    .type(NotificationType.APPLICATION_STATUS_CHANGED)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.isChannelSelected(NotificationChannel.SMS)).isFalse();
            assertThat(result.getSuppressedChannels()).containsKey(NotificationChannel.SMS);
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.CHANNEL_NOT_OPERATIONAL);
        }

        @Test
        @DisplayName("Selecting WEBSOCKET must automatically activate IN_APP fallback for inbox persistence")
        void testChannel_websocketFallbackGuaranteesInApp() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(307L)
                    .userEmail("ws@test.local")
                    .requestedChannel(NotificationChannel.WEBSOCKET)
                    .type(NotificationType.APPLICATION_STATUS_CHANGED)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.isChannelSelected(NotificationChannel.WEBSOCKET)).isTrue();
            assertThat(result.isChannelSelected(NotificationChannel.IN_APP)).isTrue();
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.FALLBACK_CHANNEL_ACTIVATED);
        }

        @Test
        @DisplayName("Suppressed recipient email address excludes EMAIL while leaving IN_APP eligible")
        void testChannel_emailSuppressedLeavesInAppEligible() {
            String suppressedEmail = "bounced@test.local";
            when(emailSuppressionService.evaluateSuppression(eq(suppressedEmail), any(), any()))
                    .thenReturn(EmailSuppressionAndRecoveryService.SuppressionEvaluationResult.builder()
                            .suppressed(true)
                            .reason(EmailRecipientSuppression.SuppressionReason.HARD_BOUNCE)
                            .build());

            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(308L)
                    .userEmail(suppressedEmail)
                    .type(NotificationType.APPLICATION_STATUS_CHANGED)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.isChannelSelected(NotificationChannel.EMAIL)).isFalse();
            assertThat(result.isChannelSelected(NotificationChannel.IN_APP)).isTrue();
            assertThat(result.getOutcome()).isEqualTo(NotificationDecisionOutcome.PARTIALLY_ELIGIBLE);
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.RECIPIENT_SUPPRESSED);
        }

        @Test
        @DisplayName("Outbound webhook requires active enterprise subscription entitlement")
        void testChannel_subscriptionEntitlementRequiredForWebhook() {
            Long companyId = 4001L;

            // Company only has STANDARD plan without ENT_NOTIFICATION_OUTBOUND_WEBHOOK
            when(entitlementClient.resolveCompanyEntitlements(companyId)).thenReturn(Optional.of(
                    CompanyEntitlementDto.builder()
                            .companyId(companyId)
                            .activePlan("STANDARD")
                            .subscriptionActive(true)
                            .entitledFeatures(Set.of("ENT_NOTIFICATION_BILLING_ALERTS"))
                            .build()
            ));

            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .tenantId(companyId)
                    .userId(309L)
                    .webhookUrl("https://partner.corp/webhook")
                    .requestedChannel(NotificationChannel.WEBHOOK)
                    .type(NotificationType.APPLICATION_STATUS_CHANGED)
                    .build();

            NotificationDecisionResult result = decisionEngine.evaluate(request);

            assertThat(result.isChannelSelected(NotificationChannel.WEBHOOK)).isFalse();
            assertThat(result.getReasonCodes()).contains(NotificationDecisionReasonCode.SUBSCRIPTION_ENTITLEMENT_DENIED);
        }
    }

    @Nested
    @DisplayName("4. Notification Decision REST Controller & Tenant Isolation Tests")
    class ControllerTests {

        @Test
        @DisplayName("POST /api/v1/notification-decisions/evaluate returns decision result")
        void testController_evaluate_success() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(501L)
                    .userEmail("eval@test.local")
                    .type(NotificationType.APPLICATION_CREATED)
                    .title("New Application")
                    .message("Application submitted")
                    .build();

            ResponseEntity<ApiResponse<NotificationDecisionResult>> response =
                    controller.evaluateDecision(request);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().isSuccess()).isTrue();
            assertThat(response.getBody().getData().getEffectivePriority()).isEqualTo(NotificationPriority.NORMAL);
        }

        @Test
        @DisplayName("POST /api/v1/notification-decisions/evaluate rejects cross-tenant requests with 403 Forbidden")
        void testController_evaluate_crossTenantForbidden() {
            InternalTenantContext.setTenantId(7001L);

            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .tenantId(7002L) // Mismatched tenant
                    .userId(502L)
                    .type(NotificationType.APPLICATION_CREATED)
                    .build();

            ResponseEntity<ApiResponse<NotificationDecisionResult>> response =
                    controller.evaluateDecision(request);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().isSuccess()).isFalse();
            assertThat(response.getBody().getMessage()).contains("Tenant isolation violation");
        }

        @Test
        @DisplayName("POST /api/v1/notification-decisions/preview returns dryRun decision result")
        void testController_preview_dryRun() {
            NotificationDecisionRequest request = NotificationDecisionRequest.builder()
                    .userId(503L)
                    .userEmail("preview@test.local")
                    .type(NotificationType.INTERVIEW_REMINDER)
                    .build();

            ResponseEntity<ApiResponse<NotificationDecisionResult>> response =
                    controller.previewDecision(request);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().isDryRun()).isTrue();
        }
    }
}
