package com.hyrrapp.notification.decision;

import com.hyrrapp.notification.catalog.NotificationFeatureId;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPriority;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Module 31: Structured output contract representing an authoritative notification decision.
 * Contains relevance outcome, effective priority, selected channels, excluded channels,
 * deferred channels, reason codes, and diagnostic explanation.
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class NotificationDecisionResult {

    private String decisionId;
    private NotificationDecisionOutcome outcome;
    private NotificationPriority effectivePriority;

    @Builder.Default
    private Set<NotificationChannel> selectedChannels = new LinkedHashSet<>();

    @Builder.Default
    private Map<NotificationChannel, String> suppressedChannels = new LinkedHashMap<>();

    @Builder.Default
    private Map<NotificationChannel, String> deferredChannels = new LinkedHashMap<>();

    @Builder.Default
    private List<NotificationDecisionReasonCode> reasonCodes = new ArrayList<>();

    private String explanation;
    private String matchedPolicyKey;
    private Integer matchedPolicyVersion;
    private NotificationFeatureId featureId;

    @Builder.Default
    private LocalDateTime decisionTimestamp = LocalDateTime.now();

    private String correlationId;
    private String idempotencyKey;

    @Builder.Default
    private boolean fallbackApplied = false;

    @Builder.Default
    private boolean dryRun = false;

    public boolean isDispatchPermitted() {
        return outcome == NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE ||
                outcome == NotificationDecisionOutcome.PARTIALLY_ELIGIBLE;
    }

    public boolean isDeferred() {
        return outcome == NotificationDecisionOutcome.ELIGIBLE_DEFERRED;
    }

    public boolean isChannelSelected(NotificationChannel channel) {
        return selectedChannels != null && selectedChannels.contains(channel);
    }
}

