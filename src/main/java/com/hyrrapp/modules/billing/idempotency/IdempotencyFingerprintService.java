package com.hyrrapp.modules.billing.idempotency;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * Calculates a deterministic, collision-resistant SHA-256 request fingerprint
 * from canonical business-relevant fields, ignoring non-deterministic headers,
 * volatile timestamps, and nonces.
 */
@Slf4j
@Service
public class IdempotencyFingerprintService {

    private static final Set<String> IGNORED_FIELDS = Set.of(
            "idempotencykey",
            "idempotency_key",
            "timestamp",
            "createdat",
            "created_at",
            "updatedat",
            "updated_at",
            "requestid",
            "request_id",
            "traceid",
            "trace_id",
            "correlationid",
            "correlation_id",
            "nonce",
            "_csrf"
    );

    private final ObjectMapper objectMapper;

    public IdempotencyFingerprintService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    /**
     * Computes the deterministic SHA-256 hex fingerprint for a given request object.
     */
    public String calculateFingerprint(Object requestPayload) {
        if (requestPayload == null) {
            return hashString("EMPTY_PAYLOAD");
        }

        try {
            JsonNode root;
            if (requestPayload instanceof String str) {
                if (str.isBlank()) {
                    return hashString("EMPTY_PAYLOAD");
                }
                root = objectMapper.readTree(str);
            } else if (requestPayload instanceof JsonNode node) {
                root = node;
            } else {
                root = objectMapper.valueToTree(requestPayload);
            }

            String canonicalJson = canonicalize(root);
            return hashString(canonicalJson);
        } catch (Exception ex) {
            log.warn("Failed to canonicalize payload as JSON, falling back to string representation: {}", ex.getMessage());
            return hashString(String.valueOf(requestPayload));
        }
    }

    private String canonicalize(JsonNode node) {
        if (node == null || node.isNull()) {
            return "null";
        }

        if (node.isObject()) {
            ObjectNode obj = (ObjectNode) node;
            Map<String, String> sortedMap = new TreeMap<>();
            Iterator<Map.Entry<String, JsonNode>> fields = obj.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                String key = field.getKey();
                if (isIgnoredField(key)) {
                    continue;
                }
                sortedMap.put(key, canonicalize(field.getValue()));
            }

            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<String, String> entry : sortedMap.entrySet()) {
                if (!first) {
                    sb.append(",");
                }
                sb.append("\"").append(entry.getKey()).append("\":").append(entry.getValue());
                first = false;
            }
            sb.append("}");
            return sb.toString();
        }

        if (node.isArray()) {
            ArrayNode arr = (ArrayNode) node;
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < arr.size(); i++) {
                if (i > 0) {
                    sb.append(",");
                }
                sb.append(canonicalize(arr.get(i)));
            }
            sb.append("]");
            return sb.toString();
        }

        if (node.isNumber()) {
            // Normalize numbers (e.g. 10.0 vs 10.00)
            return node.decimalValue().stripTrailingZeros().toPlainString();
        }

        if (node.isBoolean()) {
            return String.valueOf(node.booleanValue());
        }

        // Textual node
        return "\"" + node.asText() + "\"";
    }

    private boolean isIgnoredField(String fieldName) {
        if (fieldName == null) return false;
        return IGNORED_FIELDS.contains(fieldName.toLowerCase().replaceAll("[^a-z0-9]", ""));
    }

    private String hashString(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }
}
