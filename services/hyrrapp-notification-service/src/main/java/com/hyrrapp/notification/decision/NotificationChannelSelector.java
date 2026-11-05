package com.hyrrapp.notification.decision;

import com.hyrrapp.notification.catalog.NotificationFeatureCatalog;
import com.hyrrapp.notification.catalog.NotificationFeatureDefinition;
import com.hyrrapp.notification.catalog.NotificationFeatureId;
import com.hyrrapp.notification.delivery.EmailSuppressionAndRecoveryService;
import com.hyrrapp.notification.enforcement.CompanyEntitlementDto;
import com.hyrrapp.notification.enforcement.SubscriptionEntitlementClient;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import com.hyrrapp.notification.service.QuietHoursEvaluationService;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Module 31: Evaluates candidate delivery channels based on event requirements,
 * technical prerequisites, recipient preferences, quiet hours, email suppression,
 * subscription entitlements, and fallback policies.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationChannelSelector {

    private static final Pattern BASIC_EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final NotificationFeatureCatalog featureCatalog;
    private final NotificationPreferenceRepository preferenceRepository;
    private final QuietHoursEvaluationService quietHoursEvaluationService;
    private final ObjectProvider<EmailSuppressionAndRecoveryService> suppressionServiceProvider;
    private final ObjectProvider<SubscriptionEntitlementClient> entitlementClientProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ObjectProvider<com.hyrrapp.notification.featureflag.NotificationFeatureFlagService> featureFlagServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ObjectProvider<com.hyrrapp.notification.tenantconfig.service.TenantConfigurationService> tenantConfigServiceProvider;

    @Data
    @Builder
    public static class ChannelSelectionResult {
        @Builder.Default
        private Set<NotificationChannel> selectedChannels = new LinkedHashSet<>();

        @Builder.Default
        private Map<NotificationChannel, String> suppressedChannels = new LinkedHashMap<>();

        @Builder.Default
        private Map<NotificationChannel, String> deferredChannels = new LinkedHashMap<>();

        @Builder.Default
        private List<NotificationDecisionReasonCode> reasonCodes = new ArrayList<>();

        @Builder.Default
        private boolean fallbackApplied = false;
    }

    public ChannelSelectionResult selectChannels(
            NotificationDecisionRequest request,
            NotificationFeatureId featureId,
            boolean isMandatorySecurity,
            CommunicationPurpose purpose
    ) {
        Set<NotificationChannel> selected = new LinkedHashSet<>();
        Map<NotificationChannel, String> excluded = new LinkedHashMap<>();
        Map<NotificationChannel, String> deferred = new LinkedHashMap<>();
        List<NotificationDecisionReasonCode> reasons = new ArrayList<>();
        boolean fallbackApplied = false;

        Optional<NotificationFeatureDefinition> featureOpt = featureId != null
                ? featureCatalog.getFeature(featureId)
                : Optional.empty();
        NotificationFeatureDefinition feature = featureOpt.orElse(null);

        // Resolve user preference
        NotificationPreference preference = null;
        if (request.getUserId() != null) {
            preference = preferenceRepository.findByUserId(request.getUserId()).orElse(null);
        }

        // Candidate channels to inspect
        List<NotificationChannel> candidates = request.getRequestedChannel() != null
                ? List.of(request.getRequestedChannel())
                : List.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.WEBSOCKET,
                          NotificationChannel.WEBHOOK, NotificationChannel.SMS, NotificationChannel.PUSH);

        for (NotificationChannel channel : candidates) {
            // 1. Technical Prerequisites Check
            String prereqError = checkPrerequisites(channel, request);
            if (prereqError != null) {
                excluded.put(channel, prereqError);
                continue;
            }

            // 2. Transport Operational Status Check
            if (!channel.isOperational()) {
                excluded.put(channel, "Transport not operational in current platform build");
                reasons.add(NotificationDecisionReasonCode.CHANNEL_NOT_OPERATIONAL);
                continue;
            }

            // 2b. Operational Kill Switch / Feature Flag Check
            if (featureFlagServiceProvider != null) {
                com.hyrrapp.notification.featureflag.NotificationFeatureFlagService flagService = featureFlagServiceProvider.getIfAvailable();
                if (flagService != null) {
                    String flagKey = "notification.channel." + channel.name().toLowerCase() + ".enabled";
                    com.hyrrapp.notification.featureflag.FeatureFlagEvaluationResult eval = flagService.evaluate(flagKey, request.getTenantId());
                    if (eval.getReason() != null && !eval.getReason().contains("FLAG_NOT_FOUND") && !eval.isEnabled()) {
                        excluded.put(channel, "Channel disabled by operational feature flag: " + flagKey);
                        reasons.add(NotificationDecisionReasonCode.CHANNEL_NOT_OPERATIONAL);
                        continue;
                    }
                }
            }

            // 3. Feature Catalog Support Check
            if (feature != null && !feature.supportsChannel(channel)) {
                excluded.put(channel, "Channel not supported by feature " + featureId);
                reasons.add(NotificationDecisionReasonCode.CHANNEL_NOT_SUPPORTED_FOR_FEATURE);
                continue;
            }

            // 4. Subscription Entitlement Check (e.g. Webhook, SMS, Custom Digest)
            if (feature != null && feature.getRequiredEntitlementId() != null) {
                String entitlementError = checkSubscriptionEntitlement(request.getTenantId(), feature.getRequiredEntitlementId());
                if (entitlementError != null) {
                    excluded.put(channel, entitlementError);
                    reasons.add(NotificationDecisionReasonCode.SUBSCRIPTION_ENTITLEMENT_DENIED);
                    continue;
                }
            }

            // 5. Mandatory Security Check vs. Preferences
            if (isMandatorySecurity) {
                // Security notifications on essential channels (IN_APP, EMAIL) bypass opt-outs
                if (channel == NotificationChannel.IN_APP || channel == NotificationChannel.EMAIL) {
                    selected.add(channel);
                    reasons.add(NotificationDecisionReasonCode.MANDATORY_SECURITY_OVERRIDE);
                    continue;
                }
            }

            // 6. Recipient Preferences Evaluation
            if (preference != null) {
                if (!preference.isEnabled()) {
                    excluded.put(channel, "Recipient has disabled all notifications");
                    reasons.add(NotificationDecisionReasonCode.PREFERENCE_CHANNEL_DISABLED);
                    continue;
                }

                // Channel-level preference
                if (channel == NotificationChannel.EMAIL && !preference.isEmailNotificationsEnabled()) {
                    excluded.put(channel, "Recipient disabled email notifications");
                    reasons.add(NotificationDecisionReasonCode.PREFERENCE_CHANNEL_DISABLED);
                    continue;
                }
                if (channel == NotificationChannel.IN_APP && !preference.isInAppNotificationsEnabled()) {
                    excluded.put(channel, "Recipient disabled in-app notifications");
                    reasons.add(NotificationDecisionReasonCode.PREFERENCE_CHANNEL_DISABLED);
                    continue;
                }

                // Category-level preference
                if (!isCategoryPermitted(preference, request.getType())) {
                    excluded.put(channel, "Recipient disabled notifications for category of type " + request.getType());
                    reasons.add(NotificationDecisionReasonCode.PREFERENCE_CATEGORY_DISABLED);
                    continue;
                }

                // 7. Quiet Hours Policy Check
                if (feature != null && feature.isQuietHoursApplicable() && preference.isQuietHoursEnabled()) {
                    if (quietHoursEvaluationService.isInQuietHours(preference)) {
                        deferred.put(channel, "Delivery deferred due to recipient quiet hours");
                        reasons.add(NotificationDecisionReasonCode.DEFERRED_QUIET_HOURS);
                        continue;
                    }
                }
            } else if (tenantConfigServiceProvider != null && request.getTenantId() != null) {
                // Tier 5: Tenant Default Configuration (applied when recipient has not configured preferences)
                com.hyrrapp.notification.tenantconfig.service.TenantConfigurationService tenantConfigService =
                        tenantConfigServiceProvider.getIfAvailable();
                if (tenantConfigService != null) {
                    try {
                        com.hyrrapp.notification.tenantconfig.dto.EffectiveTenantConfigurationDto tenantConfig =
                                tenantConfigService.resolveEffectiveConfiguration(request.getTenantId());
                        if (tenantConfig != null) {
                            if (channel == NotificationChannel.EMAIL && !tenantConfig.isEmailChannelEnabled()) {
                                excluded.put(channel, "Tenant default policy has disabled email notifications");
                                reasons.add(NotificationDecisionReasonCode.PREFERENCE_CHANNEL_DISABLED);
                                continue;
                            }
                            if (channel == NotificationChannel.IN_APP && !tenantConfig.isInAppChannelEnabled()) {
                                excluded.put(channel, "Tenant default policy has disabled in-app notifications");
                                reasons.add(NotificationDecisionReasonCode.PREFERENCE_CHANNEL_DISABLED);
                                continue;
                            }
                        }
                    } catch (Exception ex) {
                        log.debug("Tenant configuration resolution deferred/skipped: {}", ex.getMessage());
                    }
                }
            }

            // 8. Recipient Email Suppression List Check
            if (channel == NotificationChannel.EMAIL) {
                if (isEmailSuppressed(request.getUserEmail(), request.getTenantId(), purpose)) {
                    excluded.put(channel, "Recipient email address is suppressed (bounce/complaint)");
                    reasons.add(NotificationDecisionReasonCode.RECIPIENT_SUPPRESSED);
                    continue;
                }
            }

            // Channel successfully selected
            selected.add(channel);
            reasons.add(NotificationDecisionReasonCode.CHANNEL_SELECTED);
        }

        // 9. Multi-Channel Fallback & Complementary Guarantee
        // If WEBSOCKET is selected, also guarantee IN_APP is selected so persistent inbox retains it
        if (selected.contains(NotificationChannel.WEBSOCKET) && !selected.contains(NotificationChannel.IN_APP)) {
            if (!excluded.containsKey(NotificationChannel.IN_APP) && !deferred.containsKey(NotificationChannel.IN_APP)) {
                selected.add(NotificationChannel.IN_APP);
                fallbackApplied = true;
                reasons.add(NotificationDecisionReasonCode.FALLBACK_CHANNEL_ACTIVATED);
            }
        }

        return ChannelSelectionResult.builder()
                .selectedChannels(selected)
                .suppressedChannels(excluded)
                .deferredChannels(deferred)
                .reasonCodes(reasons)
                .fallbackApplied(fallbackApplied)
                .build();
    }

    private String checkPrerequisites(NotificationChannel channel, NotificationDecisionRequest request) {
        return switch (channel) {
            case EMAIL -> {
                String email = request.getUserEmail();
                if (email == null || email.isBlank() || !BASIC_EMAIL_PATTERN.matcher(email.trim()).matches()) {
                    yield "Valid RFC-5322 recipient email address is required for EMAIL channel";
                }
                yield null;
            }
            case WEBHOOK -> {
                String url = request.getWebhookUrl();
                if (url == null || url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
                    yield "Valid HTTP/HTTPS endpoint URL is required for WEBHOOK channel";
                }
                yield null;
            }
            case IN_APP, WEBSOCKET -> {
                if (request.getUserId() == null || request.getUserId() <= 0) {
                    yield "Valid recipient userId is required for " + channel + " delivery";
                }
                yield null;
            }
            case SMS -> {
                if (request.getRecipientPhone() == null || request.getRecipientPhone().isBlank()) {
                    yield "Valid telephone number is required for SMS channel";
                }
                yield null;
            }
            default -> null;
        };
    }

    private boolean isCategoryPermitted(NotificationPreference pref, NotificationType type) {
        if (type == null) return true;
        return switch (type) {
            case APPLICATION_CREATED, APPLICATION_STATUS_CHANGED ->
                    pref.isApplicationNotificationsEnabled() && pref.isApplicationStatusNotificationsEnabled();
            case INTERVIEW_CREATED, INTERVIEW_RESCHEDULED, INTERVIEW_CANCELLED, INTERVIEW_COMPLETED ->
                    pref.isInterviewNotificationsEnabled();
            case INTERVIEW_REMINDER ->
                    pref.isInterviewReminderNotificationsEnabled();
            case VERIFICATION_CASE_CREATED, VERIFICATION_STARTED, VERIFICATION_STAGE_AVAILABLE,
                 VERIFICATION_STAGE_SUBMITTED, VERIFICATION_STAGE_APPROVED, VERIFICATION_STAGE_REJECTED,
                 VERIFICATION_ACTION_REQUIRED, VERIFICATION_STATUS_CHANGED, VERIFICATION_COMPLETED,
                 CORRECTION_REQUEST_CREATED, CORRECTION_REQUEST_UPDATED ->
                    pref.isVerificationNotificationsEnabled();
            case CALENDAR_EVENT_CREATED, CALENDAR_EVENT_UPDATED, CALENDAR_EVENT_RESCHEDULED, CALENDAR_EVENT_CANCELLED ->
                    pref.isCalendarEventNotificationsEnabled();
            case CALENDAR_EVENT_REMINDER ->
                    pref.isCalendarReminderNotificationsEnabled();
            case GENERAL, NETWORK_NEW_FOLLOWER, NETWORK_COMPANY_FOLLOWER ->
                    pref.isGeneralNotificationsEnabled();
            default -> true;
        };
    }

    private boolean isEmailSuppressed(String email, Long tenantId, CommunicationPurpose purpose) {
        if (suppressionServiceProvider == null) return false;
        EmailSuppressionAndRecoveryService suppressionService = suppressionServiceProvider.getIfAvailable();
        if (suppressionService == null || email == null) return false;

        try {
            var result = suppressionService.evaluateSuppression(email, tenantId, purpose != null ? purpose.name() : null);
            return result != null && result.isSuppressed();
        } catch (Exception ex) {
            log.warn("Suppression check failed for {}: {}. Failing open for channel evaluation.", email, ex.getMessage());
            return false;
        }
    }

    private String checkSubscriptionEntitlement(Long companyId, String requiredEntitlementId) {
        if (companyId == null || requiredEntitlementId == null) {
            return null;
        }
        if (entitlementClientProvider == null) {
            return null;
        }
        SubscriptionEntitlementClient client = entitlementClientProvider.getIfAvailable();
        if (client == null) {
            return null;
        }

        try {
            Optional<CompanyEntitlementDto> entitlementOpt = client.resolveCompanyEntitlements(companyId);
            if (entitlementOpt.isEmpty()) {
                return "Subscription entitlement unavailable for company " + companyId;
            }
            CompanyEntitlementDto entitlement = entitlementOpt.get();
            if (!entitlement.isSubscriptionActive()) {
                return "Subscription is inactive for company " + companyId;
            }
            if (entitlement.getEntitledFeatures() == null || !entitlement.getEntitledFeatures().contains(requiredEntitlementId)) {
                return "Feature " + requiredEntitlementId + " is not entitled under company's " + entitlement.getActivePlan() + " plan";
            }
        } catch (Exception ex) {
            log.warn("Subscription entitlement check failed for company {}: {}", companyId, ex.getMessage());
            return "Failed to verify subscription entitlement for feature " + requiredEntitlementId;
        }
        return null;
    }
}

