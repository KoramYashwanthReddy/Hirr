package com.hyrrapp.notification.catalog;

import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPreference;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * Module 27: Channel Eligibility Evaluation Context.
 * Carries all parameters required to evaluate whether a notification can be delivered
 * over a given channel to a given recipient.
 */
@Getter
@Builder
public class ChannelEligibilityEvaluationContext {

    private final NotificationFeatureId featureId;
    private final NotificationChannel channel;
    private final Long userId;
    private final Long companyId;
    private final String recipientEmail;
    private final String recipientPhone;
    private final String webhookUrl;
    private final Instant evaluationTime;
    private final NotificationPreference preferenceOverride;

    public Instant getEffectiveEvaluationTime() {
        return evaluationTime != null ? evaluationTime : Instant.now();
    }
}

