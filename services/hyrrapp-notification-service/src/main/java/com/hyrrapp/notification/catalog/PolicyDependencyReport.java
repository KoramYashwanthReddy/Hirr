package com.hyrrapp.notification.catalog;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.List;

/**
 * Module 27: Policy Dependency Validation Report.
 * Contains the policy dependency status, configured prerequisites, and any integrity violations.
 */
@Getter
@Builder
public class PolicyDependencyReport {

    private final boolean valid;
    private final NotificationFeatureId featureId;
    private final String featureKey;
    private final String category;
    private final String requiredTemplateId;
    private final String communicationPurpose;
    private final boolean mandatorySecurity;
    private final boolean quietHoursApplicable;
    private final String requiredEntitlementId;
    private final String rateLimitPolicyKey;
    private final List<String> supportedChannels;
    private final String defaultChannel;
    private final List<String> validationErrors;
    private final List<String> warnings;
    private final Instant evaluatedAt;
}

