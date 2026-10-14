package com.hyrrapp.modules.featureflag.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

@Slf4j
@Component
public class AuditSanitizer {

    private final ObjectMapper objectMapper;

    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "passwd", "secret", "token", "accesstoken", "refreshtoken",
            "jwt", "apikey", "api_key", "authorization", "credentials", "cardnumber",
            "cvv", "securitycode", "privatekey"
    );

    public AuditSanitizer() {
        this(new ObjectMapper());
    }

    public AuditSanitizer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.configure(com.fasterxml.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
    }

    /**
     * Alias for sanitizeToJson to support map and object serialization.
     */
    public String sanitizeAndSerialize(Object obj) {
        return sanitizeToJson(obj);
    }

    /**
     * Serializes any entity or DTO to sanitized JSON, redacting sensitive fields.
     */
    public String sanitizeToJson(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof String str) {
            if (str.trim().startsWith("{") || str.trim().startsWith("[")) {
                try {
                    JsonNode node = objectMapper.readTree(str);
                    redactSensitiveNodes(node);
                    return objectMapper.writeValueAsString(node);
                } catch (Exception e) {
                    return sanitizeString(str);
                }
            }
            return sanitizeString(str);
        }

        try {
            JsonNode tree = objectMapper.valueToTree(obj);
            redactSensitiveNodes(tree);
            return objectMapper.writeValueAsString(tree);
        } catch (Exception e) {
            log.warn("Failed to serialize object to JSON for audit logging: {}", e.getMessage());
            return "{\"value\":\"" + sanitizeString(String.valueOf(obj)) + "\"}";
        }
    }

    /**
     * Recursively redacts sensitive keys from a JSON tree.
     */
    public void redactSensitiveNodes(JsonNode node) {
        if (node == null) return;

        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            List<String> fieldNames = new ArrayList<>();
            objectNode.fieldNames().forEachRemaining(fieldNames::add);

            for (String fieldName : fieldNames) {
                if (isSensitiveField(fieldName)) {
                    objectNode.put(fieldName, "[REDACTED]");
                } else {
                    redactSensitiveNodes(objectNode.get(fieldName));
                }
            }
        } else if (node.isArray()) {
            ArrayNode arrayNode = (ArrayNode) node;
            for (JsonNode child : arrayNode) {
                redactSensitiveNodes(child);
            }
        }
    }

    /**
     * Generates a concise human-readable summary of differences between before and after JSON.
     */
    public String generateChangeSummary(String beforeJson, String afterJson) {
        if (beforeJson == null && afterJson != null) {
            return "Resource created";
        }
        if (beforeJson != null && afterJson == null) {
            return "Resource removed / deactivated";
        }
        if (beforeJson == null && afterJson == null) {
            return "Action executed without state mutation";
        }

        try {
            JsonNode beforeNode = objectMapper.readTree(beforeJson);
            JsonNode afterNode = objectMapper.readTree(afterJson);

            List<String> changes = new ArrayList<>();
            if (beforeNode.isObject() && afterNode.isObject()) {
                Set<String> allKeys = new LinkedHashSet<>();
                beforeNode.fieldNames().forEachRemaining(allKeys::add);
                afterNode.fieldNames().forEachRemaining(allKeys::add);

                for (String key : allKeys) {
                    if ("updatedAt".equalsIgnoreCase(key) || "version".equalsIgnoreCase(key)) {
                        continue;
                    }
                    JsonNode beforeVal = beforeNode.get(key);
                    JsonNode afterVal = afterNode.get(key);

                    if (beforeVal == null && afterVal != null) {
                        changes.add(String.format("Added '%s' = %s", key, formatValue(afterVal)));
                    } else if (beforeVal != null && afterVal == null) {
                        changes.add(String.format("Removed '%s'", key));
                    } else if (beforeVal != null && !beforeVal.equals(afterVal)) {
                        changes.add(String.format("%s: %s -> %s", key, formatValue(beforeVal), formatValue(afterVal)));
                    }
                }
            }

            if (changes.isEmpty()) {
                return "Updated configuration with no detectable property diff";
            }
            return String.join("; ", changes);
        } catch (Exception e) {
            return "Configuration updated";
        }
    }

    private String formatValue(JsonNode node) {
        if (node == null || node.isNull()) return "null";
        return "'" + node.asText() + "'";
    }

    private boolean isSensitiveField(String fieldName) {
        if (fieldName == null) return false;
        String normalized = fieldName.toLowerCase().replaceAll("[^a-z]", "");
        for (String sensitive : SENSITIVE_KEYS) {
            if (normalized.contains(sensitive)) {
                return true;
            }
        }
        return false;
    }

    private String sanitizeString(String input) {
        if (input == null) return null;
        // Strip out control chars that could lead to log or command injection
        return input.replace("\r", " ").replace("\n", " ");
    }
}
