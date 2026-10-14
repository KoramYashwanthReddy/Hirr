package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.regex.Pattern;

/** Evaluates only the applicability conditions currently supported by published workflows. */
@Component
public class WorkflowApplicabilityEvaluator {

    private static final Pattern GSTIN = Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$");

    public boolean supportsRule(String rule) {
        String normalized = StringUtils.hasText(rule) ? rule.trim().toUpperCase(Locale.ROOT) : "ALL";
        return SetValues.SUPPORTED_RULES.contains(normalized);
    }

    public Evaluation evaluate(String rule, String jurisdiction, String taxIdentifier, String registrationType) {
        String normalizedRule = StringUtils.hasText(rule) ? rule.trim().toUpperCase(Locale.ROOT) : "ALL";
        String country = normalize(jurisdiction);
        String declaredRegistration = normalize(registrationType);

        return switch (normalizedRule) {
            case "ALL" -> new Evaluation(true, "This stage applies to all companies in the published workflow.");
            case "INDIA_ENTITY" -> {
                requireJurisdiction(normalizedRule, country);
                boolean india = "INDIA".equals(country) || "IN".equals(country);
                yield new Evaluation(india, india
                        ? "This stage applies to entities in India under the published workflow rule."
                        : "This stage does not apply because the company is outside the configured India jurisdiction.");
            }
            case "GST_REGISTERED" -> {
                if (StringUtils.hasText(registrationType)
                        && !SetValues.GST_REGISTERED.contains(declaredRegistration)
                        && !SetValues.NON_GST.contains(declaredRegistration)) {
                    throw new BadRequestException("Unsupported registration type for GST applicability evaluation.");
                }
                boolean explicitlyRegistered = SetValues.GST_REGISTERED.contains(declaredRegistration)
                        || (StringUtils.hasText(taxIdentifier) && GSTIN.matcher(taxIdentifier.trim().toUpperCase(Locale.ROOT)).matches());
                if (!StringUtils.hasText(country)) {
                    if (explicitlyRegistered) requireJurisdiction(normalizedRule, country);
                    yield new Evaluation(false, "This stage is not applicable unless the company is in the configured jurisdiction and GST registration is explicitly indicated.");
                }
                boolean india = "INDIA".equals(country) || "IN".equals(country);
                boolean applicable = india && explicitlyRegistered;
                yield new Evaluation(applicable, applicable
                        ? "This stage applies because GST registration is explicitly indicated by the supplied registration type or tax identifier."
                        : "This stage applies only to an India-based company with GST registration explicitly indicated.");
            }
            default -> throw new BadRequestException("Unsupported workflow applicability rule: " + normalizedRule);
        };
    }

    private static void requireJurisdiction(String rule, String jurisdiction) {
        if (!StringUtils.hasText(jurisdiction)) {
            throw new BadRequestException("Company jurisdiction is required to evaluate workflow rule " + rule + ".");
        }
    }

    private static String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : "";
    }

    public record Evaluation(boolean applicable, String reason) {}

    private static final class SetValues {
        private static final java.util.Set<String> SUPPORTED_RULES = java.util.Set.of("ALL", "GST_REGISTERED", "INDIA_ENTITY");
        private static final java.util.Set<String> GST_REGISTERED = java.util.Set.of("GST", "GST_REGISTERED", "REGISTERED");
        private static final java.util.Set<String> NON_GST = java.util.Set.of("NON_GST", "NOT_REGISTERED", "NONE");
    }
}
