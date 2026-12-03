package com.hyrrapp.common.contract.permission;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class PermissionIdentifierNormalizer {
    private static final int MAX_LENGTH = 160;

    public String normalize(String value) {
        if (value == null) return "";
        String ascii = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .replace('\u00A0', ' ').trim().toLowerCase(Locale.ROOT);
        return ascii.replaceAll("\\s+", "");
    }

    public PermissionRegistryModels.ValidationResult validate(String value) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        String normalized = normalize(value);
        if (normalized.isBlank()) errors.add("Permission key is required");
        if (normalized.length() > MAX_LENGTH) errors.add("Permission key exceeds 160 characters");
        if (!normalized.matches("[a-z][a-z0-9-]*(\\.[a-z][a-z0-9-]*){2,}")) {
            errors.add("Permission key must use namespace.resource.action lowercase segments");
        }
        if (normalized.contains("*") || normalized.contains("?")) errors.add("Wildcard permission keys are not allowed");
        if (normalized.contains("..")) errors.add("Empty permission segments are not allowed");
        if (!normalized.equals(value == null ? "" : value.trim())) warnings.add("Key will be normalized before lookup");
        return new PermissionRegistryModels.ValidationResult(errors.isEmpty(), normalized, List.copyOf(errors), List.copyOf(warnings));
    }
}
