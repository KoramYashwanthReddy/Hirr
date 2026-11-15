package com.hyrrapp.modules.support.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.workflow.dto.FieldDifferenceDto;
import com.hyrrapp.modules.support.workflow.dto.ValidationErrorDetailDto;
import com.hyrrapp.modules.support.workflow.dto.VersionComparisonResultDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowConfigurationValidationService {

    private final ObjectMapper objectMapper;

    private static final Set<String> KNOWN_TYPES = Set.of(
            "TICKET_LIFECYCLE_WORKFLOW",
            "SPECIALIST_ROUTING_WORKFLOW",
            "SLA_GOVERNANCE_WORKFLOW",
            "SUPPORT_TEAM_GOVERNANCE",
            "ESCALATION_ROUTING_WORKFLOW",
            "CAPACITY_PLANNING_WORKFLOW"
    );

    private static final Set<String> SENSITIVE_KEY_SUBSTRINGS = Set.of(
            "password", "secret", "token", "apikey", "key", "credential", "private"
    );

    public List<ValidationErrorDetailDto> validatePayload(String configType, String payload) {
        List<ValidationErrorDetailDto> issues = new ArrayList<>();

        if (payload == null || payload.isBlank()) {
            issues.add(ValidationErrorDetailDto.builder()
                    .fieldPath("payload")
                    .errorCode("PAYLOAD_EMPTY")
                    .message("Configuration payload cannot be null or empty")
                    .severity("ERROR")
                    .blocksPublication(true)
                    .build());
            return issues;
        }

        JsonNode root;
        try {
            root = objectMapper.readTree(payload);
        } catch (Exception ex) {
            issues.add(ValidationErrorDetailDto.builder()
                    .fieldPath("payload")
                    .errorCode("MALFORMED_JSON")
                    .message("Payload contains malformed JSON: " + ex.getMessage())
                    .severity("ERROR")
                    .blocksPublication(true)
                    .build());
            return issues;
        }

        if (!root.isObject()) {
            issues.add(ValidationErrorDetailDto.builder()
                    .fieldPath("payload")
                    .errorCode("ROOT_NOT_OBJECT")
                    .message("Root of configuration payload must be a JSON object")
                    .severity("ERROR")
                    .blocksPublication(true)
                    .build());
            return issues;
        }

        if (!KNOWN_TYPES.contains(configType)) {
            issues.add(ValidationErrorDetailDto.builder()
                    .fieldPath("configType")
                    .errorCode("UNKNOWN_CONFIG_TYPE")
                    .message("Configuration type '" + configType + "' is not recognized by governance engine")
                    .severity("WARNING")
                    .blocksPublication(false)
                    .build());
        }

        // Semantic validation by config type
        if ("TICKET_LIFECYCLE_WORKFLOW".equals(configType)) {
            validateTicketLifecycleWorkflow(root, issues);
        } else if ("SPECIALIST_ROUTING_WORKFLOW".equals(configType)) {
            validateSpecialistRoutingWorkflow(root, issues);
        } else if ("SLA_GOVERNANCE_WORKFLOW".equals(configType)) {
            validateSlaGovernanceWorkflow(root, issues);
        } else if ("SUPPORT_TEAM_GOVERNANCE".equals(configType)) {
            validateSupportTeamGovernance(root, issues);
        }

        return issues;
    }

    private void validateTicketLifecycleWorkflow(JsonNode root, List<ValidationErrorDetailDto> issues) {
        JsonNode transitions = root.get("allowedTransitions");
        if (transitions == null || !transitions.isObject()) {
            issues.add(ValidationErrorDetailDto.builder()
                    .fieldPath("allowedTransitions")
                    .errorCode("MISSING_TRANSITIONS")
                    .message("allowedTransitions map is required for TICKET_LIFECYCLE_WORKFLOW")
                    .severity("ERROR")
                    .blocksPublication(true)
                    .build());
        }

        JsonNode autoCloseDays = root.get("autoClosePendingCustomerDays");
        if (autoCloseDays != null && (autoCloseDays.asInt() <= 0 || autoCloseDays.asInt() > 90)) {
            issues.add(ValidationErrorDetailDto.builder()
                    .fieldPath("autoClosePendingCustomerDays")
                    .errorCode("INVALID_AUTO_CLOSE_DAYS")
                    .message("autoClosePendingCustomerDays must be between 1 and 90 days")
                    .severity("ERROR")
                    .blocksPublication(true)
                    .build());
        }
    }

    private void validateSpecialistRoutingWorkflow(JsonNode root, List<ValidationErrorDetailDto> issues) {
        JsonNode maxUtil = root.get("maxUtilizationThreshold");
        if (maxUtil != null) {
            int val = maxUtil.asInt();
            if (val < 50 || val > 100) {
                issues.add(ValidationErrorDetailDto.builder()
                        .fieldPath("maxUtilizationThreshold")
                        .errorCode("INVALID_UTILIZATION_THRESHOLD")
                        .message("maxUtilizationThreshold must be between 50% and 100%")
                        .severity("ERROR")
                        .blocksPublication(true)
                        .build());
            }
        }

        JsonNode defaultCap = root.get("defaultAgentCapacity");
        if (defaultCap != null && (defaultCap.asInt() <= 0 || defaultCap.asInt() > 50)) {
            issues.add(ValidationErrorDetailDto.builder()
                    .fieldPath("defaultAgentCapacity")
                    .errorCode("INVALID_DEFAULT_CAPACITY")
                    .message("defaultAgentCapacity must be between 1 and 50 tickets")
                    .severity("ERROR")
                    .blocksPublication(true)
                    .build());
        }
    }

    private void validateSlaGovernanceWorkflow(JsonNode root, List<ValidationErrorDetailDto> issues) {
        JsonNode warnPct = root.get("warningThresholdPercentage");
        if (warnPct != null && (warnPct.asInt() < 50 || warnPct.asInt() > 95)) {
            issues.add(ValidationErrorDetailDto.builder()
                    .fieldPath("warningThresholdPercentage")
                    .errorCode("INVALID_SLA_WARNING_PERCENT")
                    .message("warningThresholdPercentage must be between 50% and 95%")
                    .severity("ERROR")
                    .blocksPublication(true)
                    .build());
        }

        JsonNode critRes = root.get("criticalResolutionMinutes");
        if (critRes != null && critRes.asInt() <= 0) {
            issues.add(ValidationErrorDetailDto.builder()
                    .fieldPath("criticalResolutionMinutes")
                    .errorCode("INVALID_CRITICAL_MINUTES")
                    .message("criticalResolutionMinutes must be greater than 0")
                    .severity("ERROR")
                    .blocksPublication(true)
                    .build());
        }
    }

    private void validateSupportTeamGovernance(JsonNode root, List<ValidationErrorDetailDto> issues) {
        JsonNode maxQueues = root.get("maxQueuesPerSpecialist");
        if (maxQueues != null && (maxQueues.asInt() <= 0 || maxQueues.asInt() > 20)) {
            issues.add(ValidationErrorDetailDto.builder()
                    .fieldPath("maxQueuesPerSpecialist")
                    .errorCode("INVALID_MAX_QUEUES")
                    .message("maxQueuesPerSpecialist must be between 1 and 20")
                    .severity("ERROR")
                    .blocksPublication(true)
                    .build());
        }
    }

    public String computeValidationHash(String payload) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((payload != null ? payload : "").getBytes());
            StringBuilder sb = new StringBuilder("HASH-");
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.substring(0, 16);
        } catch (Exception ex) {
            return "HASH-" + UUID.randomUUID().toString().substring(0, 8);
        }
    }

    public VersionComparisonResultDto comparePayloads(String configId, int sourceVersion, String sourceDesc,
                                                       String targetDesc, String sourcePayload, String targetPayload) {
        Map<String, Object> sourceMap = parseToFlatMap(sourcePayload);
        Map<String, Object> targetMap = parseToFlatMap(targetPayload);

        List<FieldDifferenceDto> differences = new ArrayList<>();
        int additions = 0;
        int deletions = 0;
        int modifications = 0;

        Set<String> allKeys = new TreeSet<>();
        allKeys.addAll(sourceMap.keySet());
        allKeys.addAll(targetMap.keySet());

        for (String key : allKeys) {
            boolean inSource = sourceMap.containsKey(key);
            boolean inTarget = targetMap.containsKey(key);
            boolean isSensitive = isSensitiveKey(key);

            if (!inSource && inTarget) {
                additions++;
                differences.add(FieldDifferenceDto.builder()
                        .fieldPath(key)
                        .differenceType("ADDED")
                        .oldValue(null)
                        .newValue(isSensitive ? "********" : targetMap.get(key))
                        .sensitive(isSensitive)
                        .build());
            } else if (inSource && !inTarget) {
                deletions++;
                differences.add(FieldDifferenceDto.builder()
                        .fieldPath(key)
                        .differenceType("REMOVED")
                        .oldValue(isSensitive ? "********" : sourceMap.get(key))
                        .newValue(null)
                        .sensitive(isSensitive)
                        .build());
            } else {
                Object valSource = sourceMap.get(key);
                Object valTarget = targetMap.get(key);
                if (!Objects.equals(valSource, valTarget)) {
                    modifications++;
                    differences.add(FieldDifferenceDto.builder()
                            .fieldPath(key)
                            .differenceType("MODIFIED")
                            .oldValue(isSensitive ? "********" : valSource)
                            .newValue(isSensitive ? "********" : valTarget)
                            .sensitive(isSensitive)
                            .build());
                }
            }
        }

        return VersionComparisonResultDto.builder()
                .configId(configId)
                .sourceVersion(sourceVersion)
                .sourceDescriptor(sourceDesc)
                .targetDescriptor(targetDesc)
                .additionsCount(additions)
                .deletionsCount(deletions)
                .modificationsCount(modifications)
                .differences(differences)
                .comparedAt(Instant.now())
                .build();
    }

    private boolean isSensitiveKey(String key) {
        if (key == null) return false;
        String lower = key.toLowerCase();
        for (String s : SENSITIVE_KEY_SUBSTRINGS) {
            if (lower.contains(s)) return true;
        }
        return false;
    }

    private Map<String, Object> parseToFlatMap(String json) {
        Map<String, Object> map = new TreeMap<>();
        if (json == null || json.isBlank()) return map;
        try {
            JsonNode root = objectMapper.readTree(json);
            flattenJson("", root, map);
        } catch (Exception ex) {
            log.debug("Could not parse JSON for diff: {}", ex.getMessage());
        }
        return map;
    }

    private void flattenJson(String prefix, JsonNode node, Map<String, Object> map) {
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = node.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> entry = fields.next();
                String path = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
                flattenJson(path, entry.getValue(), map);
            }
        } else if (node.isArray()) {
            for (int i = 0; i < node.size(); i++) {
                String path = prefix + "[" + i + "]";
                flattenJson(path, node.get(i), map);
            }
        } else if (node.isTextual()) {
            map.put(prefix, node.asText());
        } else if (node.isNumber()) {
            map.put(prefix, node.numberValue());
        } else if (node.isBoolean()) {
            map.put(prefix, node.asBoolean());
        } else if (node.isNull()) {
            map.put(prefix, null);
        }
    }
}

