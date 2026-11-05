package com.hyrrapp.notification.dto;

import com.hyrrapp.notification.catalog.NotificationFeatureDefinition;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Module 27: Notification Feature Catalog Response DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationFeatureDto {

    private String featureId;
    private String featureKey;
    private String displayName;
    private String description;
    private String category;
    private String communicationPurpose;
    private List<String> supportedChannels;
    private String defaultChannel;
    private boolean mandatorySecurity;
    private boolean quietHoursApplicable;
    private String requiredTemplateId;
    private String requiredEntitlementId;
    private String rateLimitPolicyKey;
    private List<String> associatedNotificationTypes;

    public static NotificationFeatureDto fromDefinition(NotificationFeatureDefinition def) {
        if (def == null) {
            return null;
        }
        return NotificationFeatureDto.builder()
                .featureId(def.getFeatureId() != null ? def.getFeatureId().name() : null)
                .featureKey(def.getFeatureKey())
                .displayName(def.getDisplayName())
                .description(def.getDescription())
                .category(def.getCategory())
                .communicationPurpose(def.getCommunicationPurpose() != null ? def.getCommunicationPurpose().name() : null)
                .supportedChannels(def.getSupportedChannels().stream().map(Enum::name).toList())
                .defaultChannel(def.getDefaultChannel() != null ? def.getDefaultChannel().name() : null)
                .mandatorySecurity(def.isMandatorySecurity())
                .quietHoursApplicable(def.isQuietHoursApplicable())
                .requiredTemplateId(def.getRequiredTemplateId())
                .requiredEntitlementId(def.getRequiredEntitlementId())
                .rateLimitPolicyKey(def.getRateLimitPolicyKey())
                .associatedNotificationTypes(def.getAssociatedNotificationTypes().stream().map(Enum::name).toList())
                .build();
    }
}

