package com.hyrrapp.common.event.catalog;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.event.EventEnvelope;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Validates domain event envelopes and payloads against the authoritative DomainEventCatalog.
 * Enforces additive backward compatibility, rejects breaking changes, and prevents sensitive data leaks.
 */
@Component
public class EventSchemaValidator {

    private final DomainEventCatalog catalog;
    private final ObjectMapper objectMapper;

    private static final Set<String> FORBIDDEN_SENSITIVE_FIELD_NAMES = Set.of(
            "password", "passwordhash", "secret", "accesstoken", "refreshtoken",
            "creditcard", "cvv", "ssn", "apikey", "privatekey"
    );

    public EventSchemaValidator(DomainEventCatalog catalog) {
        this.catalog = catalog;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    /**
     * Validates an event envelope against structural and catalog invariants.
     */
    public ValidationResult validateEnvelope(EventEnvelope<?> envelope) {
        if (envelope == null) {
            return ValidationResult.failure("Event envelope cannot be null");
        }

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (envelope.getEventId() == null || envelope.getEventId().isBlank()) {
            errors.add("Envelope eventId is required for deduplication and idempotency");
        }
        if (envelope.getEventType() == null || envelope.getEventType().isBlank()) {
            errors.add("Envelope eventType is required for routing");
        }
        if (envelope.getOccurredAt() == null) {
            errors.add("Envelope occurredAt timestamp is required");
        }
        if (envelope.getProducer() == null || envelope.getProducer().isBlank()) {
            errors.add("Envelope producer service is required");
        }
        if (envelope.getAggregateId() == null || envelope.getAggregateId().isBlank()) {
            errors.add("Envelope aggregateId is required for ordering and partitioning");
        }
        if (envelope.getPayload() == null) {
            errors.add("Envelope payload cannot be null");
        }

        if (!errors.isEmpty()) {
            return ValidationResult.failure(errors);
        }

        // Validate against registered catalog
        Optional<DomainEventDescriptor> descriptorOpt = catalog.findByEventType(envelope.getEventType());
        if (descriptorOpt.isEmpty()) {
            errors.add("EventType '" + envelope.getEventType() + "' is not registered in canonical DomainEventCatalog");
            return ValidationResult.failure(errors);
        }

        DomainEventDescriptor descriptor = descriptorOpt.get();
        if (descriptor.getStatus() == EventContractStatus.DEPRECATED) {
            warnings.add("EventType '" + envelope.getEventType() + "' is deprecated. Migration required: " + descriptor.getCompatibilityPolicy());
        }

        // Validate schema version
        int majorVersion = parseMajorVersion(descriptor.getSchemaVersion());
        if (envelope.getEventVersion() != majorVersion) {
            errors.add("Incompatible schema version: envelope version " + envelope.getEventVersion() +
                    " does not match descriptor major version " + majorVersion + " (" + descriptor.getSchemaVersion() + ")");
            return ValidationResult.failure(errors);
        }

        // Validate payload content & sensitive data leakage
        ValidationResult payloadResult = validatePayloadAgainstDescriptor(envelope.getPayload(), descriptor);
        if (!payloadResult.isValid()) {
            errors.addAll(payloadResult.getErrors());
        }
        warnings.addAll(payloadResult.getWarnings());

        if (!errors.isEmpty()) {
            return ValidationResult.failure(errors);
        }
        return ValidationResult.successWithWarnings(warnings);
    }

    /**
     * Validates that payload adheres to the target descriptor's contract and contains no raw secrets.
     */
    public ValidationResult validatePayloadAgainstDescriptor(Object payload, DomainEventDescriptor descriptor) {
        if (payload == null) {
            return ValidationResult.failure("Payload cannot be null");
        }
        if (descriptor.getPayloadClass() == null) {
            return ValidationResult.success();
        }

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        try {
            JsonNode tree = objectMapper.valueToTree(payload);
            inspectNodeForForbiddenFields(tree, "", errors);

            // Verify deserializability into typed contract
            objectMapper.treeToValue(tree, descriptor.getPayloadClass());
        } catch (Exception e) {
            errors.add("Payload failed contract deserialization into " + descriptor.getPayloadClass().getSimpleName() + ": " + e.getMessage());
        }

        if (!errors.isEmpty()) {
            return ValidationResult.failure(errors);
        }
        return ValidationResult.successWithWarnings(warnings);
    }

    /**
     * Validates consumer-side compatibility: consumer receives payload JSON, verifying additive evolution.
     */
    public <T> ValidationResult validateConsumerCompatibility(String jsonPayload, Class<T> targetContractClass) {
        if (jsonPayload == null || jsonPayload.isBlank()) {
            return ValidationResult.failure("JSON payload cannot be null or blank");
        }
        try {
            T deserialized = objectMapper.readValue(jsonPayload, targetContractClass);
            if (deserialized == null) {
                return ValidationResult.failure("Deserialization yielded null instance");
            }
            return ValidationResult.success();
        } catch (Exception e) {
            return ValidationResult.failure("Consumer deserialization failed: " + e.getMessage());
        }
    }

    private void inspectNodeForForbiddenFields(JsonNode node, String currentPath, List<String> errors) {
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String fieldName = entry.getKey().toLowerCase().replace("_", "").replace("-", "");
                if (FORBIDDEN_SENSITIVE_FIELD_NAMES.contains(fieldName)) {
                    errors.add("Forbidden sensitive field detected in payload: " + (currentPath.isEmpty() ? entry.getKey() : currentPath + "." + entry.getKey()));
                }
                inspectNodeForForbiddenFields(entry.getValue(), currentPath.isEmpty() ? entry.getKey() : currentPath + "." + entry.getKey(), errors);
            }
        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                inspectNodeForForbiddenFields(node.get(i), currentPath + "[" + i + "]", errors);
            }
        }
    }

    private int parseMajorVersion(String version) {
        if (version == null || version.isBlank()) return 1;
        try {
            String[] parts = version.split("\\.");
            return Integer.parseInt(parts[0]);
        } catch (Exception ignored) {
            return 1;
        }
    }
}
