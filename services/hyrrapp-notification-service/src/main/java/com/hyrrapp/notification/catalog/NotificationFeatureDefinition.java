package com.hyrrapp.notification.catalog;

import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import lombok.Builder;
import lombok.Getter;

import java.util.Collections;
import java.util.Set;

/**
 * Module 27: Centralized Notification Feature Definition.
 * Immutable metadata specification defining feature behavior, supported channels,
 * policy dependencies, consent classification, and subscription entitlement linkage.
 */
@Getter
@Builder
public class NotificationFeatureDefinition {

    private final NotificationFeatureId featureId;
    private final String featureKey;
    private final String displayName;
    private final String description;
    private final String category;
    private final CommunicationPurpose communicationPurpose;
    private final Set<NotificationChannel> supportedChannels;
    private final NotificationChannel defaultChannel;
    private final boolean mandatorySecurity;
    private final boolean quietHoursApplicable;
    private final String requiredTemplateId;
    private final String requiredEntitlementId;
    private final String rateLimitPolicyKey;
    private final Set<NotificationType> associatedNotificationTypes;

    public boolean supportsChannel(NotificationChannel channel) {
        return supportedChannels != null && supportedChannels.contains(channel);
    }

    public boolean hasEntitlementDependency() {
        return requiredEntitlementId != null && !requiredEntitlementId.isBlank();
    }

    public Set<NotificationChannel> getSupportedChannels() {
        return supportedChannels != null ? Collections.unmodifiableSet(supportedChannels) : Collections.emptySet();
    }

    public Set<NotificationType> getAssociatedNotificationTypes() {
        return associatedNotificationTypes != null ? Collections.unmodifiableSet(associatedNotificationTypes) : Collections.emptySet();
    }
}

