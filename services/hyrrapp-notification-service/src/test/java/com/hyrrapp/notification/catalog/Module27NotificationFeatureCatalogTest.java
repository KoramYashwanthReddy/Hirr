package com.hyrrapp.notification.catalog;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.controller.NotificationFeatureCatalogController;
import com.hyrrapp.notification.dto.*;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator;
import com.hyrrapp.notification.service.QuietHoursEvaluationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Module 27: Comprehensive Test Suite for Notification Feature Catalog,
 * Channel Eligibility Evaluator, and Policy Dependency Validation Engine.
 */
@ExtendWith(MockitoExtension.class)
class Module27NotificationFeatureCatalogTest {

    private NotificationFeatureCatalogImpl catalog;

    @Mock
    private NotificationPreferenceRepository preferenceRepository;

    @Mock
    private QuietHoursEvaluationService quietHoursEvaluationService;

    private ChannelEligibilityEvaluator eligibilityEvaluator;
    private PolicyDependencyValidationEngine policyDependencyEngine;
    private NotificationFeatureCatalogController controller;

    @BeforeEach
    void setUp() {
        catalog = new NotificationFeatureCatalogImpl();
        catalog.init();

        eligibilityEvaluator = new ChannelEligibilityEvaluator(
                catalog,
                preferenceRepository,
                quietHoursEvaluationService
        );

        policyDependencyEngine = new PolicyDependencyValidationEngine(catalog);

        controller = new NotificationFeatureCatalogController(
                catalog,
                eligibilityEvaluator,
                policyDependencyEngine
        );
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.setTenantId((String) null);
    }

    @Nested
    @DisplayName("1. Feature Catalog Uniqueness, Completeness & Immutability")
    class FeatureCatalogIntegrityTests {

        @Test
        @DisplayName("Should initialize canonical features with unique IDs and categories")
        void shouldInitializeCanonicalFeatures() {
            List<NotificationFeatureDefinition> features = catalog.getAllFeatures();
            assertThat(features).isNotEmpty();
            assertThat(catalog.getFeatureCount()).isGreaterThanOrEqualTo(12);

            long uniqueKeys = features.stream().map(NotificationFeatureDefinition::getFeatureKey).distinct().count();
            assertThat(uniqueKeys).isEqualTo(features.size());

            long uniqueIds = features.stream().map(NotificationFeatureDefinition::getFeatureId).distinct().count();
            assertThat(uniqueIds).isEqualTo(features.size());
        }

        @Test
        @DisplayName("Should retrieve feature by ID and Key case-insensitively")
        void shouldRetrieveFeatureByIdAndKey() {
            Optional<NotificationFeatureDefinition> opt = catalog.getFeature(NotificationFeatureId.AUTH_ACCOUNT_SECURITY);
            assertThat(opt).isPresent();
            assertThat(opt.get().getFeatureKey()).isEqualTo("AUTH_ACCOUNT_SECURITY");
            assertThat(opt.get().isMandatorySecurity()).isTrue();

            Optional<NotificationFeatureDefinition> byKey = catalog.getFeatureByKey("auth_account_security");
            assertThat(byKey).isPresent();
            assertThat(byKey.get().getFeatureId()).isEqualTo(NotificationFeatureId.AUTH_ACCOUNT_SECURITY);
        }

        @Test
        @DisplayName("Should filter features by category and channel")
        void shouldFilterByCategoryAndChannel() {
            List<NotificationFeatureDefinition> securityFeatures = catalog.getFeaturesByCategory("SECURITY");
            assertThat(securityFeatures).hasSize(2);

            List<NotificationFeatureDefinition> emailFeatures = catalog.getFeaturesByChannel(NotificationChannel.EMAIL);
            assertThat(emailFeatures).isNotEmpty();

            List<NotificationFeatureDefinition> webhookFeatures = catalog.getFeaturesByChannel(NotificationChannel.WEBHOOK);
            assertThat(webhookFeatures).isNotEmpty();
            assertThat(webhookFeatures).allMatch(f -> f.supportsChannel(NotificationChannel.WEBHOOK));
        }

        @Test
        @DisplayName("Should map NotificationType to authoritative feature")
        void shouldMapNotificationTypeToFeature() {
            Optional<NotificationFeatureDefinition> featureOpt =
                    catalog.findFeatureForNotificationType(NotificationType.AUTH_PASSWORD_RESET_REQUESTED);
            assertThat(featureOpt).isPresent();
            assertThat(featureOpt.get().getFeatureId()).isEqualTo(NotificationFeatureId.AUTH_PASSWORD_RESET);

            Optional<NotificationFeatureDefinition> subOpt =
                    catalog.findFeatureForNotificationType(NotificationType.SUBSCRIPTION_ACTIVATED);
            assertThat(subOpt).isPresent();
            assertThat(subOpt.get().getFeatureId()).isEqualTo(NotificationFeatureId.SUBSCRIPTION_LIFECYCLE);
        }

        @Test
        @DisplayName("Supported channels and types sets must be immutable")
        void shouldEnforceImmutability() {
            NotificationFeatureDefinition feature = catalog.getFeature(NotificationFeatureId.RECRUITMENT_APPLICATION_UPDATE).orElseThrow();
            assertThatThrownBy(() -> feature.getSupportedChannels().add(NotificationChannel.SMS))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    @DisplayName("2. Channel Catalog & Transport Availability")
    class ChannelCatalogTests {

        @Test
        @DisplayName("Should register all 6 delivery channels with correct operational status")
        void shouldRegisterAllChannels() {
            List<NotificationChannelDefinition> channels = catalog.getAllChannels();
            assertThat(channels).hasSize(6);

            assertThat(catalog.getChannel(NotificationChannel.IN_APP).orElseThrow().isOperational()).isTrue();
            assertThat(catalog.getChannel(NotificationChannel.EMAIL).orElseThrow().isOperational()).isTrue();
            assertThat(catalog.getChannel(NotificationChannel.WEBSOCKET).orElseThrow().isOperational()).isTrue();
            assertThat(catalog.getChannel(NotificationChannel.WEBHOOK).orElseThrow().isOperational()).isTrue();

            assertThat(catalog.getChannel(NotificationChannel.SMS).orElseThrow().isOperational()).isFalse();
            assertThat(catalog.getChannel(NotificationChannel.PUSH).orElseThrow().isOperational()).isFalse();
        }

        @Test
        @DisplayName("Should declare correct technical prerequisites and endpoints")
        void shouldDeclareTechnicalPrerequisites() {
            NotificationChannelDefinition emailDef = catalog.getChannel(NotificationChannel.EMAIL).orElseThrow();
            assertThat(emailDef.isRecipientEndpointRequired()).isTrue();
            assertThat(emailDef.getTargetEndpointField()).isEqualTo("userEmail");
            assertThat(emailDef.isSupportsQuietHours()).isTrue();

            NotificationChannelDefinition inAppDef = catalog.getChannel(NotificationChannel.IN_APP).orElseThrow();
            assertThat(inAppDef.isRecipientEndpointRequired()).isFalse();
            assertThat(inAppDef.isSupportsQuietHours()).isFalse();
        }
    }

    @Nested
    @DisplayName("3. Channel Eligibility Evaluator")
    class ChannelEligibilityTests {

        @Test
        @DisplayName("Should mark mandatory security notifications as eligible and bypass user opt-outs")
        void shouldBypassOptOutsForMandatorySecurity() {
            ChannelEligibilityEvaluationContext context = ChannelEligibilityEvaluationContext.builder()
                    .featureId(NotificationFeatureId.AUTH_ACCOUNT_SECURITY)
                    .channel(NotificationChannel.EMAIL)
                    .userId(101L)
                    .recipientEmail("user@example.com")
                    .preferenceOverride(NotificationPreference.builder()
                            .enabled(false)
                            .emailNotificationsEnabled(false)
                            .build())
                    .build();

            ChannelEligibilityResult result = eligibilityEvaluator.evaluate(context);
            assertThat(result.isEligible()).isTrue();
            assertThat(result.isBypassApplied()).isTrue();
            assertThat(result.getReasonCode()).isEqualTo("MANDATORY_SECURITY_BYPASS");
        }

        @Test
        @DisplayName("Should suppress optional notifications when user opted out of email")
        void shouldSuppressWhenUserOptedOutOfEmail() {
            ChannelEligibilityEvaluationContext context = ChannelEligibilityEvaluationContext.builder()
                    .featureId(NotificationFeatureId.RECRUITMENT_APPLICATION_UPDATE)
                    .channel(NotificationChannel.EMAIL)
                    .userId(102L)
                    .recipientEmail("candidate@example.com")
                    .preferenceOverride(NotificationPreference.builder()
                            .enabled(true)
                            .emailNotificationsEnabled(false)
                            .applicationNotificationsEnabled(true)
                            .build())
                    .build();

            ChannelEligibilityResult result = eligibilityEvaluator.evaluate(context);
            assertThat(result.isEligible()).isFalse();
            assertThat(result.getReasonCode()).isEqualTo("USER_OPTED_OUT_OF_EMAIL");
        }

        @Test
        @DisplayName("Should reject delivery when email address is invalid or missing")
        void shouldRejectInvalidEmail() {
            ChannelEligibilityEvaluationContext context = ChannelEligibilityEvaluationContext.builder()
                    .featureId(NotificationFeatureId.AUTH_PASSWORD_RESET)
                    .channel(NotificationChannel.EMAIL)
                    .userId(103L)
                    .recipientEmail("invalid-email-address")
                    .build();

            ChannelEligibilityResult result = eligibilityEvaluator.evaluate(context);
            assertThat(result.isEligible()).isFalse();
            assertThat(result.getReasonCode()).isEqualTo("MISSING_EMAIL_ADDRESS");
        }

        @Test
        @DisplayName("Should reject delivery when channel is not operational")
        void shouldRejectNonOperationalChannel() {
            ChannelEligibilityEvaluationContext context = ChannelEligibilityEvaluationContext.builder()
                    .featureId(NotificationFeatureId.INTERVIEW_REMINDER)
                    .channel(NotificationChannel.SMS)
                    .userId(104L)
                    .recipientPhone("+15551234567")
                    .build();

            ChannelEligibilityResult result = eligibilityEvaluator.evaluate(context);
            assertThat(result.isEligible()).isFalse();
            assertThat(result.getReasonCode()).isEqualTo("CHANNEL_NOT_OPERATIONAL");
        }

        @Test
        @DisplayName("Should defer delivery when recipient is within quiet hours window")
        void shouldDeferDeliveryDuringQuietHours() {
            NotificationPreference pref = NotificationPreference.builder()
                    .enabled(true)
                    .emailNotificationsEnabled(true)
                    .applicationNotificationsEnabled(true)
                    .quietHoursEnabled(true)
                    .build();

            when(quietHoursEvaluationService.isInQuietHours(eq(pref), any(Instant.class))).thenReturn(true);

            ChannelEligibilityEvaluationContext context = ChannelEligibilityEvaluationContext.builder()
                    .featureId(NotificationFeatureId.RECRUITMENT_APPLICATION_UPDATE)
                    .channel(NotificationChannel.EMAIL)
                    .userId(105L)
                    .recipientEmail("user@example.com")
                    .preferenceOverride(pref)
                    .build();

            ChannelEligibilityResult result = eligibilityEvaluator.evaluate(context);
            assertThat(result.isEligible()).isFalse();
            assertThat(result.isDeferred()).isTrue();
            assertThat(result.getReasonCode()).isEqualTo("DEFERRED_QUIET_HOURS");
        }

        @Test
        @DisplayName("Should enforce tenant isolation and reject cross-tenant mismatch")
        void shouldEnforceTenantIsolation() {
            InternalTenantContext.setTenantId("500");

            ChannelEligibilityEvaluationContext context = ChannelEligibilityEvaluationContext.builder()
                    .featureId(NotificationFeatureId.SUBSCRIPTION_LIFECYCLE)
                    .channel(NotificationChannel.EMAIL)
                    .userId(106L)
                    .companyId(999L) // Mismatch
                    .recipientEmail("billing@othercompany.com")
                    .build();

            ChannelEligibilityResult result = eligibilityEvaluator.evaluate(context);
            assertThat(result.isEligible()).isFalse();
            assertThat(result.getReasonCode()).isEqualTo("TENANT_CONTEXT_MISMATCH");
        }
    }

    @Nested
    @DisplayName("4. Policy Dependency Engine & Validation")
    class PolicyDependencyEngineTests {

        @Test
        @DisplayName("All registered catalog features must pass policy dependency validation")
        void shouldValidateAllFeaturesSuccessfully() {
            List<PolicyDependencyReport> reports = policyDependencyEngine.validateAllFeatures();
            assertThat(reports).isNotEmpty();
            assertThat(reports).allMatch(PolicyDependencyReport::isValid);
        }

        @Test
        @DisplayName("Should flag validation errors on invalid feature configuration")
        void shouldFlagInvalidConfiguration() {
            NotificationFeatureDefinition invalidFeature = NotificationFeatureDefinition.builder()
                    .featureId(NotificationFeatureId.GENERAL_ANNOUNCEMENT)
                    .featureKey("INVALID")
                    .category("SYSTEM")
                    .communicationPurpose(NotificationConsentPolicyEvaluator.CommunicationPurpose.OPTIONAL_GENERAL_AND_SOCIAL)
                    .mandatorySecurity(true) // Violation: cannot be mandatory security with optional purpose
                    .quietHoursApplicable(true) // Violation: cannot have quiet hours if mandatory security
                    .requiredTemplateId("") // Violation: missing template ID
                    .supportedChannels(java.util.Set.of(NotificationChannel.EMAIL))
                    .defaultChannel(NotificationChannel.IN_APP) // Violation: default not in supported
                    .requiredEntitlementId("INVALID_NO_PREFIX") // Violation: missing ENT_
                    .associatedNotificationTypes(java.util.Set.of()) // Violation: empty types
                    .build();

            PolicyDependencyReport report = policyDependencyEngine.validateFeatureDependencies(invalidFeature);
            assertThat(report.isValid()).isFalse();
            assertThat(report.getValidationErrors()).hasSizeGreaterThanOrEqualTo(5);
        }
    }

    @Nested
    @DisplayName("5. Subscription Entitlement Contract Integration")
    class SubscriptionEntitlementContractTests {

        @Test
        @DisplayName("Should declare entitlement IDs cleanly for premium features without enforcing quotas locally")
        void shouldDeclareEntitlementMetadataWithoutEnforcingQuotas() {
            NotificationFeatureDefinition webhookDef =
                    catalog.getFeature(NotificationFeatureId.ENTERPRISE_WEBHOOK).orElseThrow();
            assertThat(webhookDef.hasEntitlementDependency()).isTrue();
            assertThat(webhookDef.getRequiredEntitlementId()).isEqualTo("ENT_NOTIFICATION_OUTBOUND_WEBHOOK");

            NotificationFeatureDefinition subDef =
                    catalog.getFeature(NotificationFeatureId.SUBSCRIPTION_LIFECYCLE).orElseThrow();
            assertThat(subDef.hasEntitlementDependency()).isTrue();
            assertThat(subDef.getRequiredEntitlementId()).isEqualTo("ENT_NOTIFICATION_BILLING_ALERTS");

            ChannelEligibilityEvaluationContext context = ChannelEligibilityEvaluationContext.builder()
                    .featureId(NotificationFeatureId.ENTERPRISE_WEBHOOK)
                    .channel(NotificationChannel.WEBHOOK)
                    .webhookUrl("https://hooks.example.com/ats")
                    .build();

            ChannelEligibilityResult result = eligibilityEvaluator.evaluate(context);
            assertThat(result.isEligible()).isTrue();
            assertThat(result.getRequiredEntitlementId()).isEqualTo("ENT_NOTIFICATION_OUTBOUND_WEBHOOK");
        }
    }

    @Nested
    @DisplayName("6. REST Controller Contract Integration")
    class RestControllerTests {

        @Test
        @DisplayName("Should return all features and filter by category")
        void shouldReturnFeaturesViaRest() {
            ResponseEntity<ApiResponse<List<NotificationFeatureDto>>> response =
                    controller.getAllFeatures(null, null);
            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData()).hasSize(12);

            ResponseEntity<ApiResponse<List<NotificationFeatureDto>>> securityResponse =
                    controller.getAllFeatures("SECURITY", null);
            assertThat(securityResponse.getBody().getData()).hasSize(2);
        }

        @Test
        @DisplayName("Should return channel catalog via REST")
        void shouldReturnChannelsViaRest() {
            ResponseEntity<ApiResponse<List<NotificationChannelDto>>> response =
                    controller.getAllChannels();
            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody().getData()).hasSize(6);
        }

        @Test
        @DisplayName("Should evaluate eligibility via REST endpoint")
        void shouldEvaluateEligibilityViaRest() {
            EvaluateEligibilityRequestDto request = EvaluateEligibilityRequestDto.builder()
                    .featureId("AUTH_PASSWORD_RESET")
                    .channel("EMAIL")
                    .userId(200L)
                    .recipientEmail("reset@example.com")
                    .build();

            ResponseEntity<ApiResponse<ChannelEligibilityResponseDto>> response =
                    controller.evaluateEligibility(request);
            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody().getData().isEligible()).isTrue();
            assertThat(response.getBody().getData().isBypassApplied()).isTrue();
        }
    }
}

