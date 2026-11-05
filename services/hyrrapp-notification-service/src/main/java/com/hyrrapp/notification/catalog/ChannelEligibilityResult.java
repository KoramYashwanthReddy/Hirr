package com.hyrrapp.notification.catalog;

import com.hyrrapp.notification.entity.NotificationChannel;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * Module 27: Channel Eligibility Evaluation Result.
 * Captures the eligibility determination, suppression/deferral reason, and metadata.
 */
@Getter
@Builder
public class ChannelEligibilityResult {

    private final boolean eligible;
    private final boolean deferred;
    private final boolean bypassApplied;
    private final NotificationChannel channel;
    private final NotificationFeatureId featureId;
    private final String reasonCode;
    private final String message;
    private final String requiredEntitlementId;
    private final Instant evaluatedAt;

    public static ChannelEligibilityResult eligible(
            NotificationChannel channel,
            NotificationFeatureId featureId,
            String requiredEntitlementId
    ) {
        return ChannelEligibilityResult.builder()
                .eligible(true)
                .deferred(false)
                .bypassApplied(false)
                .channel(channel)
                .featureId(featureId)
                .reasonCode("ELIGIBLE")
                .message("Channel is eligible for delivery")
                .requiredEntitlementId(requiredEntitlementId)
                .evaluatedAt(Instant.now())
                .build();
    }

    public static ChannelEligibilityResult eligibleWithBypass(
            NotificationChannel channel,
            NotificationFeatureId featureId,
            String reasonCode,
            String message
    ) {
        return ChannelEligibilityResult.builder()
                .eligible(true)
                .deferred(false)
                .bypassApplied(true)
                .channel(channel)
                .featureId(featureId)
                .reasonCode(reasonCode)
                .message(message)
                .evaluatedAt(Instant.now())
                .build();
    }

    public static ChannelEligibilityResult deferred(
            NotificationChannel channel,
            NotificationFeatureId featureId,
            String reasonCode,
            String message
    ) {
        return ChannelEligibilityResult.builder()
                .eligible(false)
                .deferred(true)
                .bypassApplied(false)
                .channel(channel)
                .featureId(featureId)
                .reasonCode(reasonCode)
                .message(message)
                .evaluatedAt(Instant.now())
                .build();
    }

    public static ChannelEligibilityResult ineligible(
            NotificationChannel channel,
            NotificationFeatureId featureId,
            String reasonCode,
            String message
    ) {
        return ChannelEligibilityResult.builder()
                .eligible(false)
                .deferred(false)
                .bypassApplied(false)
                .channel(channel)
                .featureId(featureId)
                .reasonCode(reasonCode)
                .message(message)
                .evaluatedAt(Instant.now())
                .build();
    }
}

