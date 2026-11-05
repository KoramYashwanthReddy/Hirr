package com.hyrrapp.notification.catalog;

import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationType;

import java.util.List;
import java.util.Optional;

/**
 * Module 27: Centralized Notification Feature Catalog Interface.
 * Provides read-only query and lookup capabilities for all registered notification features and channels.
 */
public interface NotificationFeatureCatalog {

    List<NotificationFeatureDefinition> getAllFeatures();

    Optional<NotificationFeatureDefinition> getFeature(NotificationFeatureId featureId);

    Optional<NotificationFeatureDefinition> getFeatureByKey(String featureKey);

    List<NotificationFeatureDefinition> getFeaturesByCategory(String category);

    List<NotificationFeatureDefinition> getFeaturesByChannel(NotificationChannel channel);

    List<NotificationChannelDefinition> getAllChannels();

    Optional<NotificationChannelDefinition> getChannel(NotificationChannel channel);

    Optional<NotificationFeatureDefinition> findFeatureForNotificationType(NotificationType type);

    int getFeatureCount();

    int getChannelCount();
}

