package com.hyrrapp.modules.integration.versioning.service;

import com.hyrrapp.modules.integration.versioning.dto.FieldDifferenceDto;
import com.hyrrapp.modules.integration.versioning.model.ChangeClassification;
import com.hyrrapp.modules.integration.versioning.model.ChangeRiskLevel;
import com.hyrrapp.modules.integration.versioning.model.DiffChangeType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

@Slf4j
@Service
public class IntegrationRiskAssessmentService {

    private static final Set<String> SECURITY_KEYS = Set.of(
            "client_secret", "secret", "password", "token", "api_key", "apikey",
            "access_key", "private_key", "auth", "scope", "scopes", "certificate"
    );

    private static final Set<String> ENDPOINT_KEYS = Set.of(
            "url", "uri", "endpoint", "host", "base_url", "api_url", "webhook_url"
    );

    private static final Set<String> DOC_KEYS = Set.of(
            "description", "notes", "comment", "comments", "documentation", "displayName"
    );

    public record AssessmentResult(
            ChangeClassification classification,
            ChangeRiskLevel riskLevel,
            List<String> reasons,
            boolean requiresApproval
    ) {}

    public AssessmentResult assessRisk(
            String oldCredentialRef,
            String newCredentialRef,
            Map<String, Object> oldConfig,
            Map<String, Object> newConfig,
            List<FieldDifferenceDto> differences,
            boolean isProduction
    ) {
        List<String> reasons = new ArrayList<>();
        boolean isSecuritySensitive = false;
        boolean isBreaking = false;
        boolean isPotentiallyBreaking = false;
        boolean isConfigChange = false;
        boolean isDocOnly = true;

        // 1. Credential Reference Assessment
        if (!Objects.equals(oldCredentialRef, newCredentialRef)) {
            isSecuritySensitive = true;
            isDocOnly = false;
            reasons.add(String.format("Vault credential reference changed from '%s' to '%s'",
                    oldCredentialRef != null ? oldCredentialRef : "(none)",
                    newCredentialRef != null ? newCredentialRef : "(none)"));
        }

        // 2. Field differences assessment
        for (FieldDifferenceDto diff : differences) {
            String path = diff.getFieldPath().toLowerCase();
            DiffChangeType changeType = diff.getChangeType();

            if (!DOC_KEYS.contains(path)) {
                isDocOnly = false;
            }

            // Insecure HTTP downgrade check
            if (isEndpointField(path) && changeType == DiffChangeType.MODIFIED) {
                String oldStr = String.valueOf(diff.getOldValue()).toLowerCase();
                String newStr = String.valueOf(diff.getNewValue()).toLowerCase();
                if (oldStr.startsWith("https://") && newStr.startsWith("http://")) {
                    isBreaking = true;
                    isSecuritySensitive = true;
                    diff.setRiskLevel(ChangeRiskLevel.CRITICAL);
                    diff.setCompatibilityImpact("CRITICAL: Plaintext HTTP downgrade detected. Insecure communication channel.");
                    reasons.add("Insecure protocol downgrade: HTTPS replaced with unencrypted HTTP for '" + diff.getFieldPath() + "'");
                    continue;
                }
                if (!oldStr.equals(newStr)) {
                    isSecuritySensitive = true;
                    diff.setRiskLevel(ChangeRiskLevel.HIGH);
                    diff.setCompatibilityImpact("Outbound traffic target destination modified.");
                    reasons.add("Endpoint host destination changed for '" + diff.getFieldPath() + "'");
                }
            }

            // Security key checks
            if (isSecurityField(path)) {
                isSecuritySensitive = true;
                diff.setSensitive(true);
                diff.setRiskLevel(ChangeRiskLevel.HIGH);
                diff.setCompatibilityImpact("Authentication or authorization credential/scope altered.");
                reasons.add("Security-sensitive configuration attribute modified: '" + diff.getFieldPath() + "'");
                continue;
            }

            // Field removals (Breaking)
            if (changeType == DiffChangeType.REMOVED) {
                isBreaking = true;
                diff.setRiskLevel(ChangeRiskLevel.HIGH);
                diff.setCompatibilityImpact("Field removal may violate adapter schema or break consumers.");
                reasons.add("Configuration attribute removed: '" + diff.getFieldPath() + "'");
                continue;
            }

            // Field additions
            if (changeType == DiffChangeType.ADDED) {
                isConfigChange = true;
                diff.setRiskLevel(ChangeRiskLevel.LOW);
                diff.setCompatibilityImpact("New parameter added.");
                reasons.add("New parameter added: '" + diff.getFieldPath() + "'");
                continue;
            }

            // Field modifications
            if (changeType == DiffChangeType.MODIFIED) {
                isConfigChange = true;
                if (diff.getRiskLevel() == null) {
                    diff.setRiskLevel(ChangeRiskLevel.MEDIUM);
                }
                reasons.add("Configuration parameter '" + diff.getFieldPath() + "' value modified");
            }
        }

        // Determine overall classification
        ChangeClassification classification;
        if (differences.isEmpty() && Objects.equals(oldCredentialRef, newCredentialRef)) {
            classification = ChangeClassification.NON_BREAKING;
            reasons.add("No differences detected between configurations");
        } else if (isBreaking) {
            classification = ChangeClassification.BREAKING;
        } else if (isSecuritySensitive) {
            classification = ChangeClassification.SECURITY_SENSITIVE;
        } else if (isPotentiallyBreaking) {
            classification = ChangeClassification.POTENTIALLY_BREAKING;
        } else if (isDocOnly && !differences.isEmpty()) {
            classification = ChangeClassification.DOCUMENTATION_ONLY;
        } else if (isConfigChange) {
            classification = ChangeClassification.CONFIGURATION_CHANGE;
        } else {
            classification = ChangeClassification.NON_BREAKING;
        }

        // Determine overall risk level
        ChangeRiskLevel riskLevel;
        if (reasons.stream().anyMatch(r -> r.contains("Insecure protocol downgrade") || r.contains("Plaintext HTTP"))) {
            riskLevel = ChangeRiskLevel.CRITICAL;
        } else if (isBreaking || isSecuritySensitive) {
            riskLevel = isProduction ? ChangeRiskLevel.CRITICAL : ChangeRiskLevel.HIGH;
        } else if (isDocOnly && !differences.isEmpty()) {
            riskLevel = ChangeRiskLevel.LOW;
        } else if (differences.stream().allMatch(d -> d.getChangeType() == DiffChangeType.ADDED) && !isProduction) {
            riskLevel = ChangeRiskLevel.LOW;
        } else if (isPotentiallyBreaking || isConfigChange) {
            riskLevel = isProduction ? ChangeRiskLevel.HIGH : ChangeRiskLevel.MEDIUM;
        } else {
            riskLevel = ChangeRiskLevel.LOW;
        }

        // Policy: Production changes or HIGH/CRITICAL changes always require approval
        boolean requiresApproval = isProduction || riskLevel == ChangeRiskLevel.HIGH || riskLevel == ChangeRiskLevel.CRITICAL;

        return new AssessmentResult(classification, riskLevel, reasons, requiresApproval);
    }

    private boolean isSecurityField(String path) {
        return SECURITY_KEYS.stream().anyMatch(path::contains);
    }

    private boolean isEndpointField(String path) {
        return ENDPOINT_KEYS.stream().anyMatch(path::contains);
    }
}
