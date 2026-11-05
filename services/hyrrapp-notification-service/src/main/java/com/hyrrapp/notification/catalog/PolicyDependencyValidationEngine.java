package com.hyrrapp.notification.catalog;

import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Module 27: Policy Dependency Validation Engine.
 * Verifies that each notification feature has coherent policy dependencies:
 * templates, consent purpose, mandatory security rules, quiet hours policy,
 * rate limit policies, and subscription entitlement contracts.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PolicyDependencyValidationEngine {

    private final NotificationFeatureCatalog featureCatalog;

    public PolicyDependencyReport validateFeatureDependencies(NotificationFeatureDefinition feature) {
        if (feature == null) {
            return PolicyDependencyReport.builder()
                    .valid(false)
                    .validationErrors(List.of("Feature definition is null"))
                    .warnings(List.of())
                    .evaluatedAt(Instant.now())
                    .build();
        }

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        // 1. Template Dependency Validation
        if (feature.getRequiredTemplateId() == null || feature.getRequiredTemplateId().isBlank()) {
            errors.add("Required template ID is missing for feature: " + feature.getFeatureId());
        } else if (!feature.getRequiredTemplateId().startsWith("tpl-")) {
            warnings.add("Template ID '" + feature.getRequiredTemplateId() + "' does not follow standard 'tpl-*' convention");
        }

        // 2. Mandatory Security & Purpose Coherence
        if (feature.isMandatorySecurity()) {
            if (feature.getCommunicationPurpose() != CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE) {
                errors.add("Mandatory security feature " + feature.getFeatureId() +
                        " must have purpose ESSENTIAL_SECURITY_AND_COMPLIANCE, found: " + feature.getCommunicationPurpose());
            }
            if (feature.isQuietHoursApplicable()) {
                errors.add("Mandatory security feature " + feature.getFeatureId() +
                        " cannot have quietHoursApplicable set to true");
            }
        }

        // 3. Supported & Default Channel Coherence
        if (feature.getSupportedChannels().isEmpty()) {
            errors.add("Feature " + feature.getFeatureId() + " does not define any supported channels");
        }
        if (feature.getDefaultChannel() == null) {
            errors.add("Feature " + feature.getFeatureId() + " does not define a default channel");
        } else if (!feature.getSupportedChannels().contains(feature.getDefaultChannel())) {
            errors.add("Default channel " + feature.getDefaultChannel() + " is not in supported channels: " + feature.getSupportedChannels());
        }

        // Check for non-operational channels
        for (NotificationChannel ch : feature.getSupportedChannels()) {
            if (!ch.isOperational()) {
                warnings.add("Feature " + feature.getFeatureId() + " includes non-operational channel " + ch + " (planned for future roadmap)");
            }
        }

        // 4. Entitlement Dependency Syntax
        if (feature.hasEntitlementDependency()) {
            if (!feature.getRequiredEntitlementId().startsWith("ENT_")) {
                errors.add("Entitlement ID '" + feature.getRequiredEntitlementId() + "' must start with prefix 'ENT_'");
            }
        }

        // 5. Rate Limit Policy Key
        if (feature.getRateLimitPolicyKey() == null || feature.getRateLimitPolicyKey().isBlank()) {
            warnings.add("Feature " + feature.getFeatureId() + " does not declare a rateLimitPolicyKey; falling back to global standard");
        }

        // 6. Associated Notification Types
        if (feature.getAssociatedNotificationTypes().isEmpty()) {
            errors.add("Feature " + feature.getFeatureId() + " must be associated with at least one NotificationType");
        }

        boolean valid = errors.isEmpty();

        return PolicyDependencyReport.builder()
                .valid(valid)
                .featureId(feature.getFeatureId())
                .featureKey(feature.getFeatureKey())
                .category(feature.getCategory())
                .requiredTemplateId(feature.getRequiredTemplateId())
                .communicationPurpose(feature.getCommunicationPurpose() != null ? feature.getCommunicationPurpose().name() : null)
                .mandatorySecurity(feature.isMandatorySecurity())
                .quietHoursApplicable(feature.isQuietHoursApplicable())
                .requiredEntitlementId(feature.getRequiredEntitlementId())
                .rateLimitPolicyKey(feature.getRateLimitPolicyKey())
                .supportedChannels(feature.getSupportedChannels().stream().map(Enum::name).toList())
                .defaultChannel(feature.getDefaultChannel() != null ? feature.getDefaultChannel().name() : null)
                .validationErrors(errors)
                .warnings(warnings)
                .evaluatedAt(Instant.now())
                .build();
    }

    public List<PolicyDependencyReport> validateAllFeatures() {
        return featureCatalog.getAllFeatures().stream()
                .map(this::validateFeatureDependencies)
                .toList();
    }
}

