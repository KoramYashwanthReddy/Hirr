package com.hyrrapp.modules.referral.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Server-side Configuration Validation Engine for Module 08:
 * Referral Configuration Management & Feature Flag Framework.
 *
 * Enforces catalogue membership, mutability locks, scope compatibility,
 * type & range bounds, enum membership, secret prohibition, and cross-setting invariants.
 */
@Component
public class ReferralConfigurationValidator {

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Resolves a canonical ReferralConfigKey or throws ReferralValidationException (400).
     */
    public ReferralConfigKey resolveKeyOrThrow(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new ReferralValidationException(
                    "Configuration key is required.",
                    Map.of("configKey", "Configuration key must not be blank.")
            );
        }
        return ReferralConfigKey.fromKeyString(rawKey)
                .orElseThrow(() -> new ReferralValidationException(
                        "Unrecognized referral configuration key: " + rawKey.trim(),
                        Map.of("configKey", "Arbitrary or unknown configuration keys are not permitted.")
                ));
    }

    /**
     * Validates that a configuration setting is editable and not locked by an immutable security policy.
     */
    public void validateMutability(ReferralConfigKey key) {
        if (!key.isEditable()) {
            throw new ReferralAccessDeniedException(
                    "REF-CFG-IMMUTABLE",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION.name(),
                    "Configuration setting '" + key.getKey() + "' is immutable and locked by platform security policy."
            );
        }
    }

    /**
     * Validates that the target update scope (PLATFORM or COMPANY) is supported by the configuration definition
     * and matches the presence/absence of companyId.
     */
    public ReferralConfigScope validateAndNormalizeScope(ReferralConfigKey key, String requestedScope, Long companyId) {
        ReferralConfigScope targetScope;
        if (requestedScope == null || requestedScope.isBlank()) {
            targetScope = (companyId != null) ? ReferralConfigScope.COMPANY : ReferralConfigScope.PLATFORM;
        } else {
            try {
                targetScope = ReferralConfigScope.valueOf(requestedScope.trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new ReferralValidationException(
                        "Unsupported configuration scope: " + requestedScope,
                        Map.of("scope", "Allowed update scopes are PLATFORM or COMPANY.")
                );
            }
        }

        if (targetScope == ReferralConfigScope.BOTH) {
            throw new ReferralValidationException(
                    "Update requests must specify a concrete scope (PLATFORM or COMPANY), not BOTH.",
                    Map.of("scope", "Specify PLATFORM or COMPANY.")
            );
        }

        if (targetScope == ReferralConfigScope.PLATFORM) {
            if (!key.supportsPlatformScope()) {
                throw new ReferralValidationException(
                        "Configuration '" + key.getKey() + "' does not support PLATFORM scope.",
                        Map.of("scope", "This setting is COMPANY-scoped only.")
                );
            }
            if (companyId != null) {
                throw new ReferralValidationException(
                        "companyId must be null when updating a PLATFORM-scoped configuration.",
                        Map.of("companyId", "Omit companyId for PLATFORM scope updates.")
                );
            }
        } else if (targetScope == ReferralConfigScope.COMPANY) {
            if (!key.supportsCompanyScope()) {
                throw new ReferralValidationException(
                        "Configuration '" + key.getKey() + "' is PLATFORM-only and cannot be overridden at the company level.",
                        Map.of("scope", "Company overrides are not permitted for global platform setting '" + key.getKey() + "'.")
                );
            }
            if (companyId == null || companyId <= 0) {
                throw new ReferralValidationException(
                        "A valid positive companyId is required for COMPANY-scoped configuration updates.",
                        Map.of("companyId", "Must be a positive company identifier.")
                );
            }
        }

        return targetScope;
    }

    /**
     * Validates and normalizes the raw string value according to the definition's type, bounds, and enum constraints.
     */
    public String validateAndNormalizeValue(ReferralConfigKey key, String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            throw new ReferralValidationException(
                    "Configuration value for '" + key.getKey() + "' is required.",
                    Map.of("value", "Value must not be blank.")
            );
        }

        String trimmed = rawValue.trim();

        // Prohibit storing secrets, JWTs, or private keys in configuration values
        if (looksLikeCredentialOrSecret(trimmed)) {
            throw new ReferralValidationException(
                    "Credentials, tokens, or secrets must never be stored in referral configuration.",
                    Map.of("value", "Detected prohibited secret or token pattern in configuration value.")
            );
        }

        return switch (key.getValueType()) {
            case BOOLEAN -> validateBoolean(key, trimmed);
            case INTEGER -> validateInteger(key, trimmed);
            case DECIMAL -> validateDecimal(key, trimmed);
            case ENUM -> validateEnum(key, trimmed);
            case STRING -> validateString(key, trimmed);
            case JSON -> validateJson(key, trimmed);
        };
    }

    /**
     * Validates cross-setting dependencies (e.g., min_campaign_duration_days <= max_campaign_duration_days).
     */
    public void validateCrossSettingConstraints(int effectiveMinCampaignDurationDays, int effectiveMaxCampaignDurationDays) {
        if (effectiveMinCampaignDurationDays > effectiveMaxCampaignDurationDays) {
            Map<String, String> errors = new LinkedHashMap<>();
            errors.put(ReferralConfigKey.MIN_CAMPAIGN_DURATION_DAYS.getKey(),
                    "Minimum campaign duration (" + effectiveMinCampaignDurationDays + " days) cannot exceed maximum campaign duration (" + effectiveMaxCampaignDurationDays + " days).");
            errors.put(ReferralConfigKey.MAX_CAMPAIGN_DURATION_DAYS.getKey(),
                    "Maximum campaign duration (" + effectiveMaxCampaignDurationDays + " days) must be greater than or equal to minimum campaign duration (" + effectiveMinCampaignDurationDays + " days).");
            throw new ReferralValidationException(
                    "Cross-setting validation failed: minimum campaign duration (" + effectiveMinCampaignDurationDays
                            + " days) exceeds maximum campaign duration (" + effectiveMaxCampaignDurationDays + " days).",
                    errors
            );
        }
    }

    private String validateBoolean(ReferralConfigKey key, String value) {
        if ("true".equalsIgnoreCase(value)) {
            return "true";
        }
        if ("false".equalsIgnoreCase(value)) {
            return "false";
        }
        throw new ReferralValidationException(
                "Invalid BOOLEAN value for '" + key.getKey() + "': expected 'true' or 'false'.",
                Map.of("value", "Must be 'true' or 'false'.")
        );
    }

    private String validateInteger(ReferralConfigKey key, String value) {
        long parsed;
        try {
            parsed = Long.parseLong(value);
        } catch (NumberFormatException ex) {
            throw new ReferralValidationException(
                    "Invalid INTEGER value for '" + key.getKey() + "': must be a whole number.",
                    Map.of("value", "Expected a valid integer value.")
            );
        }

        BigDecimal bd = BigDecimal.valueOf(parsed);
        if (key.getMinValue() != null && bd.compareTo(key.getMinValue()) < 0) {
            throw new ReferralValidationException(
                    "Value for '" + key.getKey() + "' is below minimum allowed (" + key.getMinValue().toPlainString() + ").",
                    Map.of("value", "Must be >= " + key.getMinValue().toPlainString())
            );
        }
        if (key.getMaxValue() != null && bd.compareTo(key.getMaxValue()) > 0) {
            throw new ReferralValidationException(
                    "Value for '" + key.getKey() + "' exceeds maximum allowed (" + key.getMaxValue().toPlainString() + ").",
                    Map.of("value", "Must be <= " + key.getMaxValue().toPlainString())
            );
        }
        return String.valueOf(parsed);
    }

    private String validateDecimal(ReferralConfigKey key, String value) {
        BigDecimal bd;
        try {
            bd = new BigDecimal(value);
        } catch (NumberFormatException ex) {
            throw new ReferralValidationException(
                    "Invalid DECIMAL value for '" + key.getKey() + "'.",
                    Map.of("value", "Expected a valid numeric decimal value.")
            );
        }
        if (key.getMinValue() != null && bd.compareTo(key.getMinValue()) < 0) {
            throw new ReferralValidationException(
                    "Value for '" + key.getKey() + "' is below minimum allowed (" + key.getMinValue().toPlainString() + ").",
                    Map.of("value", "Must be >= " + key.getMinValue().toPlainString())
            );
        }
        if (key.getMaxValue() != null && bd.compareTo(key.getMaxValue()) > 0) {
            throw new ReferralValidationException(
                    "Value for '" + key.getKey() + "' exceeds maximum allowed (" + key.getMaxValue().toPlainString() + ").",
                    Map.of("value", "Must be <= " + key.getMaxValue().toPlainString())
            );
        }
        return bd.stripTrailingZeros().toPlainString();
    }

    private String validateEnum(ReferralConfigKey key, String value) {
        String normalized = value.toUpperCase();
        if (key.getAllowedValues() != null && !key.getAllowedValues().isEmpty()
                && !key.getAllowedValues().contains(normalized)) {
            throw new ReferralValidationException(
                    "Invalid ENUM value '" + value + "' for '" + key.getKey() + "'. Allowed values: " + key.getAllowedValues(),
                    Map.of("value", "Allowed values: " + String.join(", ", key.getAllowedValues()))
            );
        }
        return normalized;
    }

    private String validateString(ReferralConfigKey key, String value) {
        if (value.length() > 500) {
            throw new ReferralValidationException(
                    "String value for '" + key.getKey() + "' exceeds maximum length of 500 characters.",
                    Map.of("value", "Must not exceed 500 characters.")
            );
        }
        return value;
    }

    private String validateJson(ReferralConfigKey key, String value) {
        try {
            JsonNode node = objectMapper.readTree(value);
            if (!node.isObject() && !node.isArray()) {
                throw new ReferralValidationException(
                        "Structured JSON value for '" + key.getKey() + "' must be a JSON object or array.",
                        Map.of("value", "Must be a valid JSON object or array.")
                );
            }
            return objectMapper.writeValueAsString(node);
        } catch (ReferralValidationException rve) {
            throw rve;
        } catch (Exception ex) {
            throw new ReferralValidationException(
                    "Malformed JSON value for '" + key.getKey() + "'.",
                    Map.of("value", "Must be valid JSON syntax.")
            );
        }
    }

    private boolean looksLikeCredentialOrSecret(String value) {
        String lower = value.toLowerCase();
        if (value.startsWith("eyJ") && value.chars().filter(ch -> ch == '.').count() == 2) {
            return true;
        }
        return lower.startsWith("bearer ")
                || lower.startsWith("sk_live_")
                || lower.startsWith("rk_live_")
                || lower.contains("-----begin " + "private key-----")
                || lower.contains("password=");
    }
}

