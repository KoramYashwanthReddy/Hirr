package com.hyrrapp.notification.catalog;

import com.hyrrapp.notification.entity.NotificationChannel;
import lombok.Builder;
import lombok.Getter;

/**
 * Module 27: Notification Channel Catalog Entry.
 * Defines transport metadata, operational availability, technical prerequisites,
 * and delivery characteristics for each notification channel.
 */
@Getter
@Builder
public class NotificationChannelDefinition {

    private final NotificationChannel channel;
    private final String displayName;
    private final String description;
    private final boolean operational;
    private final String technicalPrerequisite;
    private final boolean recipientEndpointRequired;
    private final boolean supportsQuietHours;
    private final boolean supportsRealtime;
    private final String targetEndpointField;

    public static NotificationChannelDefinition of(
            NotificationChannel channel,
            String displayName,
            String description,
            String technicalPrerequisite,
            boolean recipientEndpointRequired,
            boolean supportsQuietHours,
            boolean supportsRealtime,
            String targetEndpointField
    ) {
        return NotificationChannelDefinition.builder()
                .channel(channel)
                .displayName(displayName)
                .description(description)
                .operational(channel.isOperational())
                .technicalPrerequisite(technicalPrerequisite)
                .recipientEndpointRequired(recipientEndpointRequired)
                .supportsQuietHours(supportsQuietHours)
                .supportsRealtime(supportsRealtime)
                .targetEndpointField(targetEndpointField)
                .build();
    }
}

