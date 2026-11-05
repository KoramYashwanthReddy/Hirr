package com.hyrrapp.notification.catalog;

import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.service.QuietHoursEvaluationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Module 27: Authoritative Channel Eligibility Evaluator.
 * Evaluates whether a notification feature is eligible for delivery over a given channel
 * taking into account technical prerequisites, recipient context, user preferences,
 * mandatory security exemptions, quiet hours, and tenant isolation boundaries.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChannelEligibilityEvaluator {

    private final NotificationFeatureCatalog featureCatalog;
    private final NotificationPreferenceRepository preferenceRepository;
    private final QuietHoursEvaluationService quietHoursEvaluationService;

    private static final Pattern BASIC_EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public ChannelEligibilityResult evaluate(ChannelEligibilityEvaluationContext context) {
        if (context == null) {
            return ChannelEligibilityResult.ineligible(
                    null, null, "NULL_CONTEXT", "Evaluation context must not be null");
        }

        NotificationFeatureId featureId = context.getFeatureId();
        NotificationChannel channel = context.getChannel();

        if (channel == null) {
            return ChannelEligibilityResult.ineligible(
                    null, featureId, "MISSING_CHANNEL", "Target channel must be specified");
        }

        // 1. Feature Catalog Check
        Optional<NotificationFeatureDefinition> featureOpt = featureCatalog.getFeature(featureId);
        if (featureOpt.isEmpty()) {
            return ChannelEligibilityResult.ineligible(
                    channel, featureId, "UNKNOWN_FEATURE", "Notification feature is not registered in the catalog");
        }
        NotificationFeatureDefinition feature = featureOpt.get();

        // 2. Channel Support Check
        if (!feature.supportsChannel(channel)) {
            return ChannelEligibilityResult.ineligible(
                    channel, featureId, "CHANNEL_NOT_SUPPORTED_FOR_FEATURE",
                    "Channel " + channel + " is not supported by feature " + featureId);
        }

        // 3. Platform Transport Operational Status Check
        if (!channel.isOperational()) {
            return ChannelEligibilityResult.ineligible(
                    channel, featureId, "CHANNEL_NOT_OPERATIONAL",
                    "Channel " + channel + " transport is not operational in the current platform build");
        }

        // 4. Recipient Technical Prerequisites Check
        ChannelEligibilityResult prerequisiteCheck = checkTechnicalPrerequisites(channel, featureId, context);
        if (prerequisiteCheck != null) {
            return prerequisiteCheck;
        }

        // 5. Tenant Isolation Boundary Check
        if (context.getCompanyId() != null) {
            Long activeTenantId = InternalTenantContext.getCompanyId();
            if (activeTenantId != null && !activeTenantId.equals(context.getCompanyId())) {
                log.warn("Tenant isolation violation: requested companyId {} does not match active tenant {}",
                        context.getCompanyId(), activeTenantId);
                return ChannelEligibilityResult.ineligible(
                        channel, featureId, "TENANT_CONTEXT_MISMATCH",
                        "Cross-tenant access violation: requested company does not match active tenant context");
            }
        }

        // 6. Mandatory Security vs. User Consent & Preferences
        if (feature.isMandatorySecurity()) {
            // Essential security notifications override user opt-outs on essential channels
            return ChannelEligibilityResult.eligibleWithBypass(
                    channel, featureId, "MANDATORY_SECURITY_BYPASS",
                    "Mandatory security notification overrides user preference opt-outs");
        }

        // Optional/transactional features evaluate user preferences
        NotificationPreference preference = resolvePreference(context);
        if (preference != null) {
            ChannelEligibilityResult preferenceCheck = checkUserPreferences(channel, feature, preference);
            if (preferenceCheck != null) {
                return preferenceCheck;
            }

            // 7. Quiet Hours Policy Check
            if (feature.isQuietHoursApplicable() && preference.isQuietHoursEnabled()) {
                if (quietHoursEvaluationService.isInQuietHours(preference, context.getEffectiveEvaluationTime())) {
                    return ChannelEligibilityResult.deferred(
                            channel, featureId, "DEFERRED_QUIET_HOURS",
                            "Notification delivery deferred due to recipient quiet hours window");
                }
            }
        }

        // 8. Eligible
        return ChannelEligibilityResult.eligible(channel, featureId, feature.getRequiredEntitlementId());
    }

    private ChannelEligibilityResult checkTechnicalPrerequisites(
            NotificationChannel channel,
            NotificationFeatureId featureId,
            ChannelEligibilityEvaluationContext context
    ) {
        switch (channel) {
            case EMAIL -> {
                String email = context.getRecipientEmail();
                if (email == null || email.isBlank() || !BASIC_EMAIL_PATTERN.matcher(email.trim()).matches()) {
                    return ChannelEligibilityResult.ineligible(
                            channel, featureId, "MISSING_EMAIL_ADDRESS",
                            "A valid RFC-5322 recipient email address is required for EMAIL channel delivery");
                }
            }
            case WEBHOOK -> {
                String webhookUrl = context.getWebhookUrl();
                if (webhookUrl == null || webhookUrl.isBlank() ||
                        (!webhookUrl.startsWith("http://") && !webhookUrl.startsWith("https://"))) {
                    return ChannelEligibilityResult.ineligible(
                            channel, featureId, "MISSING_WEBHOOK_URL",
                            "A valid HTTP/HTTPS endpoint URL is required for WEBHOOK channel dispatch");
                }
            }
            case SMS -> {
                String phone = context.getRecipientPhone();
                if (phone == null || phone.isBlank()) {
                    return ChannelEligibilityResult.ineligible(
                            channel, featureId, "MISSING_PHONE_NUMBER",
                            "A valid telephone number is required for SMS channel dispatch");
                }
            }
            case IN_APP, WEBSOCKET -> {
                if (context.getUserId() == null) {
                    return ChannelEligibilityResult.ineligible(
                            channel, featureId, "MISSING_USER_ID",
                            "A non-null recipient userId is required for " + channel + " delivery");
                }
            }
            default -> {
            }
        }
        return null;
    }

    private NotificationPreference resolvePreference(ChannelEligibilityEvaluationContext context) {
        if (context.getPreferenceOverride() != null) {
            return context.getPreferenceOverride();
        }
        if (context.getUserId() != null) {
            try {
                return preferenceRepository.findByUserId(context.getUserId()).orElse(null);
            } catch (Exception ex) {
                log.warn("Failed to retrieve user preferences for userId {}: {}", context.getUserId(), ex.getMessage());
            }
        }
        return null;
    }

    private ChannelEligibilityResult checkUserPreferences(
            NotificationChannel channel,
            NotificationFeatureDefinition feature,
            NotificationPreference pref
    ) {
        if (!pref.isEnabled()) {
            return ChannelEligibilityResult.ineligible(
                    channel, feature.getFeatureId(), "NOTIFICATIONS_DISABLED_BY_USER",
                    "User has globally disabled notifications");
        }

        if (channel == NotificationChannel.EMAIL && !pref.isEmailNotificationsEnabled()) {
            return ChannelEligibilityResult.ineligible(
                    channel, feature.getFeatureId(), "USER_OPTED_OUT_OF_EMAIL",
                    "User has opted out of email notifications");
        }

        if (channel == NotificationChannel.IN_APP && !pref.isInAppNotificationsEnabled()) {
            return ChannelEligibilityResult.ineligible(
                    channel, feature.getFeatureId(), "USER_OPTED_OUT_OF_IN_APP",
                    "User has opted out of in-app notifications");
        }

        NotificationFeatureId featureId = feature.getFeatureId();
        if (featureId == NotificationFeatureId.RECRUITMENT_APPLICATION_UPDATE && !pref.isApplicationNotificationsEnabled()) {
            return ChannelEligibilityResult.ineligible(
                    channel, featureId, "USER_OPTED_OUT_OF_APPLICATION_NOTIFICATIONS",
                    "User has opted out of application pipeline updates");
        }

        if (featureId == NotificationFeatureId.INTERVIEW_SCHEDULING && !pref.isInterviewNotificationsEnabled()) {
            return ChannelEligibilityResult.ineligible(
                    channel, featureId, "USER_OPTED_OUT_OF_INTERVIEW_NOTIFICATIONS",
                    "User has opted out of interview lifecycle notifications");
        }

        if (featureId == NotificationFeatureId.INTERVIEW_REMINDER && !pref.isInterviewReminderNotificationsEnabled()) {
            return ChannelEligibilityResult.ineligible(
                    channel, featureId, "USER_OPTED_OUT_OF_INTERVIEW_REMINDER",
                    "User has opted out of interview reminders");
        }

        if (featureId == NotificationFeatureId.VERIFICATION_GOVERNANCE && !pref.isVerificationNotificationsEnabled()) {
            return ChannelEligibilityResult.ineligible(
                    channel, featureId, "USER_OPTED_OUT_OF_VERIFICATION",
                    "User has opted out of verification governance notifications");
        }

        if (featureId == NotificationFeatureId.CALENDAR_EVENT && !pref.isCalendarEventNotificationsEnabled()) {
            return ChannelEligibilityResult.ineligible(
                    channel, featureId, "USER_OPTED_OUT_OF_CALENDAR_EVENTS",
                    "User has opted out of calendar event notifications");
        }

        return null;
    }
}

