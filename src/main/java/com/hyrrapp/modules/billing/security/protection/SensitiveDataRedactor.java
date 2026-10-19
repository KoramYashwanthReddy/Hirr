package com.hyrrapp.modules.billing.security.protection;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Enterprise Centralized Sensitive-Data Redaction Engine.
 * Provides high-performance, case-insensitive redaction across text, JSON, maps, headers, and exceptions.
 */
@Slf4j
@Component
public class SensitiveDataRedactor {

    public static final String REDACTED_MARKER = "[REDACTED]";
    public static final String MASK_BULLET = "••••••••";

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    // Regex for key-value pair redaction: catches "password": "...", client_secret=xyz, token: abc
    private static final Pattern KEY_VALUE_PATTERN = Pattern.compile(
            "(?i)(\"?\\b[a-z0-9_]*(?:password|secret|key|cvv|token|credential|card_number|pan|signature)\\b\"?\\s*[:=]\\s*\"?)([^\"\\s,;\\}]+)(\"?)",
            Pattern.CASE_INSENSITIVE
    );

    // Regex for Connection String passwords (e.g. postgres://user:password@host:port/db)
    private static final Pattern DB_CONN_PATTERN = Pattern.compile(
            "([a-zA-Z0-9+.-]+://[^:/\\s]+:)([^\\s]+)(@[^@\\s]+)",
            Pattern.CASE_INSENSITIVE
    );

    // Regex for Bearer tokens
    private static final Pattern BEARER_PATTERN = Pattern.compile(
            "(?i)(Bearer\\s+)[a-zA-Z0-9._~+/-]+",
            Pattern.CASE_INSENSITIVE
    );

    /**
     * Redacts sensitive elements in unstructured text, key-value pairs, connection strings, and tokens.
     */
    public String redact(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }

        String result = text;

        // 1. Redact DB connection strings
        Matcher dbMatcher = DB_CONN_PATTERN.matcher(result);
        if (dbMatcher.find()) {
            result = dbMatcher.replaceAll("$1" + REDACTED_MARKER + "$3");
        }

        // 2. Redact Bearer tokens
        Matcher bearerMatcher = BEARER_PATTERN.matcher(result);
        if (bearerMatcher.find()) {
            result = bearerMatcher.replaceAll("$1" + REDACTED_MARKER);
        }

        // 3. Redact key-value pairs
        Matcher kvMatcher = KEY_VALUE_PATTERN.matcher(result);
        if (kvMatcher.find()) {
            result = kvMatcher.replaceAll("$1" + REDACTED_MARKER + "$3");
        }

        return result;
    }

    /**
     * Parses JSON and recursively redacts property values matching SensitiveFieldRegistry.
     * Falls back to string-based regex redaction if JSON parsing fails.
     */
    public String redactJson(String json) {
        if (json == null || json.isBlank()) {
            return json;
        }

        try {
            JsonNode root = OBJECT_MAPPER.readTree(json);
            redactJsonNode(root);
            return OBJECT_MAPPER.writeValueAsString(root);
        } catch (JsonProcessingException e) {
            // Fallback safely to regex redaction; never dump raw input
            return redact(json);
        }
    }

    private void redactJsonNode(JsonNode node) {
        if (node == null) return;

        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            Iterator<Map.Entry<String, JsonNode>> fields = objectNode.fields();
            List<String> toRedact = new ArrayList<>();

            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String fieldName = entry.getKey();
                JsonNode child = entry.getValue();

                if (SensitiveFieldRegistry.isSensitive(fieldName)) {
                    toRedact.add(fieldName);
                } else if (child.isContainerNode()) {
                    redactJsonNode(child);
                }
            }

            for (String field : toRedact) {
                objectNode.put(field, REDACTED_MARKER);
            }
        } else if (node.isArray()) {
            ArrayNode arrayNode = (ArrayNode) node;
            for (JsonNode element : arrayNode) {
                redactJsonNode(element);
            }
        }
    }

    /**
     * Deeply redacts a Map containing sensitive keys or nested structures.
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> redactMap(Map<String, ?> map) {
        if (map == null) return null;
        Map<String, Object> sanitized = new LinkedHashMap<>();

        for (Map.Entry<String, ?> entry : map.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (SensitiveFieldRegistry.isSensitive(key)) {
                sanitized.put(key, REDACTED_MARKER);
            } else if (value instanceof Map) {
                sanitized.put(key, redactMap((Map<String, ?>) value));
            } else if (value instanceof Collection) {
                sanitized.put(key, redactCollection((Collection<?>) value));
            } else if (value instanceof String) {
                sanitized.put(key, redact((String) value));
            } else {
                sanitized.put(key, value);
            }
        }

        return sanitized;
    }

    @SuppressWarnings("unchecked")
    private List<Object> redactCollection(Collection<?> collection) {
        List<Object> sanitizedList = new ArrayList<>();
        for (Object item : collection) {
            if (item instanceof Map) {
                sanitizedList.add(redactMap((Map<String, ?>) item));
            } else if (item instanceof Collection) {
                sanitizedList.add(redactCollection((Collection<?>) item));
            } else if (item instanceof String) {
                sanitizedList.add(redact((String) item));
            } else {
                sanitizedList.add(item);
            }
        }
        return sanitizedList;
    }

    /**
     * Redacts sensitive HTTP headers (Authorization, Cookie, etc.).
     */
    public Map<String, String> redactHeaders(Map<String, String> headers) {
        if (headers == null) return Collections.emptyMap();
        Map<String, String> sanitized = new LinkedHashMap<>();

        for (Map.Entry<String, String> entry : headers.entrySet()) {
            String headerName = entry.getKey();
            if (SensitiveFieldRegistry.isSensitiveHeader(headerName)) {
                sanitized.put(headerName, REDACTED_MARKER);
            } else {
                sanitized.put(headerName, entry.getValue());
            }
        }
        return sanitized;
    }

    /**
     * Partially masks a sensitive value, keeping only the suffix visible.
     * e.g., "rzp_test_12345678" -> "••••5678"
     */
    public String maskPartial(String value, int visibleSuffix) {
        if (value == null || value.isBlank()) {
            return MASK_BULLET;
        }
        int len = value.length();
        if (len <= visibleSuffix) {
            return MASK_BULLET;
        }
        String suffix = value.substring(len - visibleSuffix);
        return MASK_BULLET + suffix;
    }

    /**
     * Formats exception messages safely, removing credentials and connection strings.
     */
    public String safeExceptionMessage(Throwable ex) {
        if (ex == null) return "An internal error occurred.";
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            return ex.getClass().getSimpleName();
        }
        return redact(message);
    }
}
