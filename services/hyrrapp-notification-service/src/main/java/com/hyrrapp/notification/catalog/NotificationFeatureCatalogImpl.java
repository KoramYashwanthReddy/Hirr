package com.hyrrapp.notification.catalog;

import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Module 27: Centralized Notification Feature Catalog Implementation.
 * Thread-safe, immutable registry of all HirrApp notification features and channels.
 */
@Slf4j
@Component
public class NotificationFeatureCatalogImpl implements NotificationFeatureCatalog {

    private final Map<NotificationFeatureId, NotificationFeatureDefinition> featureMap = new ConcurrentHashMap<>();
    private final Map<String, NotificationFeatureDefinition> featureKeyMap = new ConcurrentHashMap<>();
    private final Map<NotificationChannel, NotificationChannelDefinition> channelMap = new ConcurrentHashMap<>();
    private final Map<NotificationType, NotificationFeatureDefinition> typeToFeatureMap = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        registerChannels();
        registerFeatures();
        validateCatalogIntegrity();
        log.info("Initialized NotificationFeatureCatalog with {} features and {} delivery channels",
                featureMap.size(), channelMap.size());
    }

    private void registerChannels() {
        registerChannel(NotificationChannelDefinition.of(
                NotificationChannel.IN_APP,
                "In-App Notification Inbox",
                "Persistent in-app notification inbox stored in the database",
                "Valid recipient user ID",
                false,
                false,
                false,
                "userId"
        ));

        registerChannel(NotificationChannelDefinition.of(
                NotificationChannel.EMAIL,
                "Transactional Outbound Email",
                "High-deliverability transactional email dispatch via SMTP/SES",
                "RFC-5322 valid email address",
                true,
                true,
                false,
                "userEmail"
        ));

        registerChannel(NotificationChannelDefinition.of(
                NotificationChannel.WEBSOCKET,
                "Real-Time WebSocket / SSE",
                "Live client browser event delivery via active WebSocket connection",
                "Active connected WebSocket session",
                false,
                false,
                true,
                "userId"
        ));

        registerChannel(NotificationChannelDefinition.of(
                NotificationChannel.WEBHOOK,
                "Enterprise Outbound Webhook",
                "Secure HTTP/HTTPS webhook dispatch with HMAC signing",
                "Valid HTTP/HTTPS target endpoint URL",
                true,
                false,
                true,
                "webhookUrl"
        ));

        registerChannel(NotificationChannelDefinition.of(
                NotificationChannel.SMS,
                "SMS Mobile Text Messaging",
                "Cellular text message dispatch (Planned - Roadmap Module 22)",
                "E.164 formatted telephone number",
                true,
                true,
                true,
                "phoneNumber"
        ));

        registerChannel(NotificationChannelDefinition.of(
                NotificationChannel.PUSH,
                "Browser & Mobile Push Notifications",
                "Push notifications via WebPush / APNs / FCM (Planned - Roadmap Module 25)",
                "Valid device registration token or push subscription endpoint",
                true,
                true,
                true,
                "deviceToken"
        ));
    }

    private void registerChannel(NotificationChannelDefinition def) {
        channelMap.put(def.getChannel(), def);
    }

    private void registerFeatures() {
        // 1. Account Security
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.AUTH_ACCOUNT_SECURITY)
                .featureKey("AUTH_ACCOUNT_SECURITY")
                .displayName("Account Security & Integrity Alerts")
                .description("Critical security alerts for compromised credentials, anomalous logins, and administrative actions")
                .category("SECURITY")
                .communicationPurpose(CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE)
                .supportedChannels(Set.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.WEBSOCKET))
                .defaultChannel(NotificationChannel.EMAIL)
                .mandatorySecurity(true)
                .quietHoursApplicable(false)
                .requiredTemplateId("tpl-auth-security-alert-v1")
                .rateLimitPolicyKey("RATE_LIMIT_CRITICAL_SECURITY")
                .associatedNotificationTypes(Set.of(
                        NotificationType.AUTH_SECURITY_ACCOUNT_CHANGED,
                        NotificationType.ADMIN_ACCOUNT_SUSPENDED,
                        NotificationType.ADMIN_ACCOUNT_REACTIVATED,
                        NotificationType.COMPANY_SUSPENDED
                ))
                .build());

        // 2. Password Reset
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.AUTH_PASSWORD_RESET)
                .featureKey("AUTH_PASSWORD_RESET")
                .displayName("Authentication & Password Verification")
                .description("One-time passwords, verification links, and password reset workflows")
                .category("SECURITY")
                .communicationPurpose(CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE)
                .supportedChannels(Set.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL))
                .defaultChannel(NotificationChannel.EMAIL)
                .mandatorySecurity(true)
                .quietHoursApplicable(false)
                .requiredTemplateId("tpl-auth-verification-v1")
                .rateLimitPolicyKey("RATE_LIMIT_CRITICAL_SECURITY")
                .associatedNotificationTypes(Set.of(
                        NotificationType.AUTH_PASSWORD_RESET_REQUESTED,
                        NotificationType.AUTH_PASSWORD_RESET_COMPLETED,
                        NotificationType.AUTH_EMAIL_VERIFICATION_REQUESTED,
                        NotificationType.EMAIL_VERIFICATION_COMPLETED,
                        NotificationType.AUTH_REGISTRATION_CONFIRMED
                ))
                .build());

        // 3. Recruitment Application Update
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.RECRUITMENT_APPLICATION_UPDATE)
                .featureKey("RECRUITMENT_APPLICATION_UPDATE")
                .displayName("Recruitment Application Pipeline Updates")
                .description("Candidate application status changes, stage progressions, and review updates")
                .category("RECRUITMENT")
                .communicationPurpose(CommunicationPurpose.RECRUITMENT_TRANSACTIONAL)
                .supportedChannels(Set.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.WEBSOCKET))
                .defaultChannel(NotificationChannel.IN_APP)
                .mandatorySecurity(false)
                .quietHoursApplicable(true)
                .requiredTemplateId("tpl-recruitment-application-v1")
                .rateLimitPolicyKey("RATE_LIMIT_STANDARD_TRANSACTIONAL")
                .associatedNotificationTypes(Set.of(
                        NotificationType.APPLICATION_CREATED,
                        NotificationType.APPLICATION_STATUS_CHANGED
                ))
                .build());

        // 4. Interview Scheduling
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.INTERVIEW_SCHEDULING)
                .featureKey("INTERVIEW_SCHEDULING")
                .displayName("Interview Scheduling & Lifecycle")
                .description("Interview invitations, rescheduled sessions, cancellations, and completion notifications")
                .category("RECRUITMENT")
                .communicationPurpose(CommunicationPurpose.RECRUITMENT_TRANSACTIONAL)
                .supportedChannels(Set.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.WEBSOCKET))
                .defaultChannel(NotificationChannel.EMAIL)
                .mandatorySecurity(false)
                .quietHoursApplicable(true)
                .requiredTemplateId("tpl-interview-lifecycle-v1")
                .rateLimitPolicyKey("RATE_LIMIT_STANDARD_TRANSACTIONAL")
                .associatedNotificationTypes(Set.of(
                        NotificationType.INTERVIEW_CREATED,
                        NotificationType.INTERVIEW_RESCHEDULED,
                        NotificationType.INTERVIEW_CANCELLED,
                        NotificationType.INTERVIEW_COMPLETED,
                        NotificationType.INTERVIEW_NO_SHOW
                ))
                .build());

        // 5. Interview Reminder
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.INTERVIEW_REMINDER)
                .featureKey("INTERVIEW_REMINDER")
                .displayName("Interview Time-Sensitive Reminders")
                .description("Urgent countdown reminders prior to upcoming interview sessions")
                .category("RECRUITMENT")
                .communicationPurpose(CommunicationPurpose.SCHEDULE_AND_REMINDER)
                .supportedChannels(Set.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.WEBSOCKET, NotificationChannel.SMS))
                .defaultChannel(NotificationChannel.IN_APP)
                .mandatorySecurity(false)
                .quietHoursApplicable(true)
                .requiredTemplateId("tpl-interview-reminder-v1")
                .requiredEntitlementId("ENT_NOTIFICATION_SMS_REMINDERS")
                .rateLimitPolicyKey("RATE_LIMIT_TIMELY_REMINDER")
                .associatedNotificationTypes(Set.of(
                        NotificationType.INTERVIEW_REMINDER
                ))
                .build());

        // 6. Verification Governance
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.VERIFICATION_GOVERNANCE)
                .featureKey("VERIFICATION_GOVERNANCE")
                .displayName("Company KYC & Verification Governance")
                .description("Business verification workflow stages, reviewer requests, and SLA notifications")
                .category("GOVERNANCE")
                .communicationPurpose(CommunicationPurpose.VERIFICATION_WORKFLOW)
                .supportedChannels(Set.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.WEBSOCKET))
                .defaultChannel(NotificationChannel.IN_APP)
                .mandatorySecurity(false)
                .quietHoursApplicable(true)
                .requiredTemplateId("tpl-verification-case-v1")
                .rateLimitPolicyKey("RATE_LIMIT_GOVERNANCE")
                .associatedNotificationTypes(Set.of(
                        NotificationType.VERIFICATION_CASE_CREATED,
                        NotificationType.VERIFICATION_STARTED,
                        NotificationType.VERIFICATION_STAGE_AVAILABLE,
                        NotificationType.VERIFICATION_STAGE_SUBMITTED,
                        NotificationType.VERIFICATION_STAGE_APPROVED,
                        NotificationType.VERIFICATION_STAGE_REJECTED,
                        NotificationType.VERIFICATION_ACTION_REQUIRED,
                        NotificationType.VERIFICATION_STATUS_CHANGED,
                        NotificationType.VERIFICATION_COMPLETED,
                        NotificationType.VERIFICATION_EVIDENCE_UPLOADED,
                        NotificationType.CORRECTION_REQUEST_CREATED,
                        NotificationType.CORRECTION_REQUEST_UPDATED,
                        NotificationType.CORRECTION_RESPONSE_SUBMITTED,
                        NotificationType.VERIFICATION_RESUBMITTED,
                        NotificationType.ADDITIONAL_CORRECTION_REQUIRED,
                        NotificationType.VERIFICATION_CASE_ASSIGNED,
                        NotificationType.VERIFICATION_REVIEWER_REASSIGNED,
                        NotificationType.VERIFICATION_REVIEWER_ACTION_REQUIRED,
                        NotificationType.VERIFICATION_MESSAGE_RECEIVED,
                        NotificationType.CLARIFICATION_REQUESTED,
                        NotificationType.COMPANY_APPROVED,
                        NotificationType.COMPANY_VERIFICATION_REJECTED,
                        NotificationType.COMPANY_STATUS_CHANGED,
                        NotificationType.COMPANY_REGISTRATION_RECEIVED,
                        NotificationType.VERIFICATION_SLA_WARNING,
                        NotificationType.VERIFICATION_SLA_BREACHED,
                        NotificationType.VERIFICATION_ESCALATED,
                        NotificationType.VERIFICATION_REVERIFICATION_REQUIRED
                ))
                .build());

        // 7. Subscription Lifecycle
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.SUBSCRIPTION_LIFECYCLE)
                .featureKey("SUBSCRIPTION_LIFECYCLE")
                .displayName("Subscription & Billing Lifecycle Notifications")
                .description("Company subscription activations, plan renewals, cancellations, and payment expiry warnings")
                .category("BILLING_SUBSCRIPTION")
                .communicationPurpose(CommunicationPurpose.RECRUITMENT_TRANSACTIONAL)
                .supportedChannels(Set.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL))
                .defaultChannel(NotificationChannel.EMAIL)
                .mandatorySecurity(false)
                .quietHoursApplicable(true)
                .requiredTemplateId("tpl-subscription-status-v1")
                .requiredEntitlementId("ENT_NOTIFICATION_BILLING_ALERTS")
                .rateLimitPolicyKey("RATE_LIMIT_STANDARD_TRANSACTIONAL")
                .associatedNotificationTypes(Set.of(
                        NotificationType.SUBSCRIPTION_ACTIVATED,
                        NotificationType.SUBSCRIPTION_UPDATED,
                        NotificationType.SUBSCRIPTION_CANCELLED,
                        NotificationType.SUBSCRIPTION_EXPIRED
                ))
                .build());

        // 8. Calendar Events
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.CALENDAR_EVENT)
                .featureKey("CALENDAR_EVENT")
                .displayName("Calendar Scheduling & Participant Notifications")
                .description("Calendar invitations, attendance confirmations, and calendar event changes")
                .category("CALENDAR")
                .communicationPurpose(CommunicationPurpose.SCHEDULE_AND_REMINDER)
                .supportedChannels(Set.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.WEBSOCKET))
                .defaultChannel(NotificationChannel.IN_APP)
                .mandatorySecurity(false)
                .quietHoursApplicable(true)
                .requiredTemplateId("tpl-calendar-event-v1")
                .rateLimitPolicyKey("RATE_LIMIT_TIMELY_REMINDER")
                .associatedNotificationTypes(Set.of(
                        NotificationType.CALENDAR_EVENT_CREATED,
                        NotificationType.CALENDAR_EVENT_UPDATED,
                        NotificationType.CALENDAR_EVENT_RESCHEDULED,
                        NotificationType.CALENDAR_EVENT_CANCELLED,
                        NotificationType.CALENDAR_EVENT_REMINDER,
                        NotificationType.CALENDAR_PARTICIPANT_INVITED,
                        NotificationType.CALENDAR_INVITATION_ACCEPTED,
                        NotificationType.CALENDAR_INVITATION_DECLINED,
                        NotificationType.CALENDAR_ATTENDANCE_RECORDED
                ))
                .build());

        // 9. Communication Digest
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.COMMUNICATION_DIGEST)
                .featureKey("COMMUNICATION_DIGEST")
                .displayName("Aggregated Notification Digest")
                .description("Periodic daily and weekly digests summarizing candidate activity and notifications")
                .category("COMMUNICATION")
                .communicationPurpose(CommunicationPurpose.OPTIONAL_GENERAL_AND_SOCIAL)
                .supportedChannels(Set.of(NotificationChannel.EMAIL))
                .defaultChannel(NotificationChannel.EMAIL)
                .mandatorySecurity(false)
                .quietHoursApplicable(true)
                .requiredTemplateId("tpl-notification-digest-v1")
                .requiredEntitlementId("ENT_NOTIFICATION_CUSTOM_DIGEST")
                .rateLimitPolicyKey("RATE_LIMIT_LOW_PRIORITY_BATCH")
                .associatedNotificationTypes(Set.of(NotificationType.GENERAL))
                .build());

        // 10. Realtime Messaging
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.MESSAGING_REALTIME)
                .featureKey("MESSAGING_REALTIME")
                .displayName("Real-Time In-Browser Messaging")
                .description("Immediate browser WebSocket/SSE updates for active online users")
                .category("COMMUNICATION")
                .communicationPurpose(CommunicationPurpose.RECRUITMENT_TRANSACTIONAL)
                .supportedChannels(Set.of(NotificationChannel.WEBSOCKET, NotificationChannel.IN_APP))
                .defaultChannel(NotificationChannel.WEBSOCKET)
                .mandatorySecurity(false)
                .quietHoursApplicable(false)
                .requiredTemplateId("tpl-realtime-message-v1")
                .rateLimitPolicyKey("RATE_LIMIT_REALTIME")
                .associatedNotificationTypes(Set.of(NotificationType.GENERAL))
                .build());

        // 11. Enterprise Webhook
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.ENTERPRISE_WEBHOOK)
                .featureKey("ENTERPRISE_WEBHOOK")
                .displayName("Enterprise Outbound Webhooks")
                .description("Outbound webhook notifications sent to external customer ATS and HRIS integrations")
                .category("INTEGRATION")
                .communicationPurpose(CommunicationPurpose.RECRUITMENT_TRANSACTIONAL)
                .supportedChannels(Set.of(NotificationChannel.WEBHOOK))
                .defaultChannel(NotificationChannel.WEBHOOK)
                .mandatorySecurity(false)
                .quietHoursApplicable(false)
                .requiredTemplateId("tpl-enterprise-webhook-v1")
                .requiredEntitlementId("ENT_NOTIFICATION_OUTBOUND_WEBHOOK")
                .rateLimitPolicyKey("RATE_LIMIT_WEBHOOK_DISPATCH")
                .associatedNotificationTypes(Set.of(
                        NotificationType.APPLICATION_CREATED,
                        NotificationType.APPLICATION_STATUS_CHANGED,
                        NotificationType.INTERVIEW_CREATED,
                        NotificationType.INTERVIEW_COMPLETED,
                        NotificationType.SUBSCRIPTION_ACTIVATED
                ))
                .build());

        // 12. General Announcement
        registerFeature(NotificationFeatureDefinition.builder()
                .featureId(NotificationFeatureId.GENERAL_ANNOUNCEMENT)
                .featureKey("GENERAL_ANNOUNCEMENT")
                .displayName("Platform Broadcasts & Announcements")
                .description("System-wide updates, platform maintenance windows, company invitations, and social events")
                .category("SYSTEM")
                .communicationPurpose(CommunicationPurpose.OPTIONAL_GENERAL_AND_SOCIAL)
                .supportedChannels(Set.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL))
                .defaultChannel(NotificationChannel.IN_APP)
                .mandatorySecurity(false)
                .quietHoursApplicable(true)
                .requiredTemplateId("tpl-general-notice-v1")
                .rateLimitPolicyKey("RATE_LIMIT_LOW_PRIORITY_BATCH")
                .associatedNotificationTypes(Set.of(
                        NotificationType.ROLE_ACTIVATED,
                        NotificationType.COMPANY_INVITATION,
                        NotificationType.INVITATION_ACCEPTED,
                        NotificationType.INVITATION_REVOKED,
                        NotificationType.INVITATION_EXPIRED,
                        NotificationType.NETWORK_NEW_FOLLOWER,
                        NotificationType.NETWORK_COMPANY_FOLLOWER,
                        NotificationType.GENERAL
                ))
                .build());
    }

    private void registerFeature(NotificationFeatureDefinition definition) {
        featureMap.put(definition.getFeatureId(), definition);
        featureKeyMap.put(definition.getFeatureKey().toUpperCase(), definition);
        for (NotificationType type : definition.getAssociatedNotificationTypes()) {
            typeToFeatureMap.putIfAbsent(type, definition);
        }
    }

    private void validateCatalogIntegrity() {
        for (NotificationFeatureDefinition feature : featureMap.values()) {
            if (feature.getSupportedChannels().isEmpty()) {
                throw new IllegalStateException("Feature " + feature.getFeatureId() + " must support at least one channel");
            }
            if (!feature.getSupportedChannels().contains(feature.getDefaultChannel())) {
                throw new IllegalStateException("Feature " + feature.getFeatureId() + " default channel must be supported");
            }
            if (feature.getRequiredTemplateId() == null || feature.getRequiredTemplateId().isBlank()) {
                throw new IllegalStateException("Feature " + feature.getFeatureId() + " must have a required template ID");
            }
            if (feature.hasEntitlementDependency() && !feature.getRequiredEntitlementId().startsWith("ENT_")) {
                throw new IllegalStateException("Feature " + feature.getFeatureId() + " entitlement ID must start with ENT_");
            }
        }
    }

    @Override
    public List<NotificationFeatureDefinition> getAllFeatures() {
        return List.copyOf(featureMap.values());
    }

    @Override
    public Optional<NotificationFeatureDefinition> getFeature(NotificationFeatureId featureId) {
        return Optional.ofNullable(featureMap.get(featureId));
    }

    @Override
    public Optional<NotificationFeatureDefinition> getFeatureByKey(String featureKey) {
        if (featureKey == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(featureKeyMap.get(featureKey.trim().toUpperCase()));
    }

    @Override
    public List<NotificationFeatureDefinition> getFeaturesByCategory(String category) {
        if (category == null) {
            return Collections.emptyList();
        }
        return featureMap.values().stream()
                .filter(f -> category.equalsIgnoreCase(f.getCategory()))
                .toList();
    }

    @Override
    public List<NotificationFeatureDefinition> getFeaturesByChannel(NotificationChannel channel) {
        if (channel == null) {
            return Collections.emptyList();
        }
        return featureMap.values().stream()
                .filter(f -> f.supportsChannel(channel))
                .toList();
    }

    @Override
    public List<NotificationChannelDefinition> getAllChannels() {
        return List.copyOf(channelMap.values());
    }

    @Override
    public Optional<NotificationChannelDefinition> getChannel(NotificationChannel channel) {
        return Optional.ofNullable(channelMap.get(channel));
    }

    @Override
    public Optional<NotificationFeatureDefinition> findFeatureForNotificationType(NotificationType type) {
        if (type == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(typeToFeatureMap.get(type));
    }

    @Override
    public int getFeatureCount() {
        return featureMap.size();
    }

    @Override
    public int getChannelCount() {
        return channelMap.size();
    }
}

