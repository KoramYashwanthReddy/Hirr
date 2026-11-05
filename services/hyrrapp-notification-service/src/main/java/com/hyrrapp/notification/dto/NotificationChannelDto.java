package com.hyrrapp.notification.dto;

import com.hyrrapp.notification.catalog.NotificationChannelDefinition;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Module 27: Notification Channel Catalog Response DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationChannelDto {

    private String channel;
    private String displayName;
    private String description;
    private boolean operational;
    private String technicalPrerequisite;
    private boolean recipientEndpointRequired;
    private boolean supportsQuietHours;
    private boolean supportsRealtime;
    private String targetEndpointField;

    public static NotificationChannelDto fromDefinition(NotificationChannelDefinition def) {
        if (def == null) {
            return null;
        }
        return NotificationChannelDto.builder()
                .channel(def.getChannel() != null ? def.getChannel().name() : null)
                .displayName(def.getDisplayName())
                .description(def.getDescription())
                .operational(def.isOperational())
                .technicalPrerequisite(def.getTechnicalPrerequisite())
                .recipientEndpointRequired(def.isRecipientEndpointRequired())
                .supportsQuietHours(def.isSupportsQuietHours())
                .supportsRealtime(def.isSupportsRealtime())
                .targetEndpointField(def.getTargetEndpointField())
                .build();
    }
}

