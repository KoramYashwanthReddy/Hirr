package com.hyrrapp.modules.billing.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Enterprise Audit Diff Helper for Before-and-After change tracking.
 * Automatically masks sensitive secrets, normalizes monetary values and numerics,
 * and serializes field-level deltas to structured JSON.
 */
@Slf4j
public class AuditDiffHelper {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final Set<String> SENSITIVE_FIELD_NAMES = Set.of(
            "password", "secret", "key_secret", "webhook_secret", "cvv",
            "access_token", "token", "card_number", "pan", "authorization",
            "apikey", "privatekey", "client_secret"
    );

    private final Map<String, FieldChange> changes = new LinkedHashMap<>();

    public static AuditDiffHelper builder() {
        return new AuditDiffHelper();
    }

    public AuditDiffHelper compare(String fieldName, Object oldValue, Object newValue) {
        if (fieldName == null || fieldName.isBlank()) {
            return this;
        }

        if (isSensitive(fieldName)) {
            changes.put(fieldName, new FieldChange("••••••••", "••••••••"));
            return this;
        }

        Object normOld = normalizeValue(oldValue);
        Object normNew = normalizeValue(newValue);

        if (!Objects.equals(normOld, normNew)) {
            changes.put(fieldName, new FieldChange(normOld, normNew));
        }
        return this;
    }

    public boolean hasChanges() {
        return !changes.isEmpty();
    }

    public Map<String, FieldChange> getChanges() {
        return Collections.unmodifiableMap(changes);
    }

    public String buildJson() {
        if (changes.isEmpty()) {
            return "{}";
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(changes);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize audit diff to JSON", e);
            return "{}";
        }
    }

    private boolean isSensitive(String fieldName) {
        String lower = fieldName.toLowerCase().replace("-", "_");
        for (String sensitive : SENSITIVE_FIELD_NAMES) {
            if (lower.contains(sensitive)) {
                return true;
            }
        }
        return false;
    }

    private Object normalizeValue(Object val) {
        if (val == null) {
            return null;
        }
        if (val instanceof BigDecimal bd) {
            return bd.setScale(2, RoundingMode.HALF_UP).toPlainString();
        }
        if (val instanceof Number) {
            return String.valueOf(val);
        }
        if (val instanceof Enum<?> e) {
            return e.name();
        }
        return String.valueOf(val);
    }

    public record FieldChange(Object oldVal, Object newVal) {}
}
