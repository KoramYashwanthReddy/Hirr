package com.hyrrapp.modules.integration.versioning.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.service.IntegrationEnvironmentService;
import com.hyrrapp.modules.integration.logs.util.IntegrationLogSanitizer;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.versioning.dto.FieldDifferenceDto;
import com.hyrrapp.modules.integration.versioning.dto.VersionComparisonResultDto;
import com.hyrrapp.modules.integration.versioning.model.CompatibilityAssessmentStatus;
import com.hyrrapp.modules.integration.versioning.model.DiffChangeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationVersionComparisonService {

    private final IntegrationEnvironmentService environmentService;
    private final IntegrationEnvironmentConfigRepository configRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationRiskAssessmentService riskAssessmentService;
    private final ObjectMapper objectMapper;

    private static final Set<String> SENSITIVE_KEY_NAMES = Set.of(
            "client_secret", "secret", "password", "token", "api_key", "apikey",
            "access_key", "private_key", "auth_token", "signing_secret"
    );

    @Transactional(readOnly = true)
    public VersionComparisonResultDto compareVersions(
            UserPrincipal principal,
            Long sourceConfigId,
            Long targetConfigId
    ) {
        IntegrationEnvironmentConfig source = configRepository.findById(sourceConfigId)
                .orElseThrow(() -> new ResourceNotFoundException("Source configuration not found: " + sourceConfigId));
        IntegrationEnvironmentConfig target = configRepository.findById(targetConfigId)
                .orElseThrow(() -> new ResourceNotFoundException("Target configuration not found: " + targetConfigId));

        IntegrationEnvironment sourceEnv = environmentService.findAndAuthorize(principal, source.getEnvironmentId());
        IntegrationEnvironment targetEnv = environmentService.findAndAuthorize(principal, target.getEnvironmentId());

        IntegrationInstance inst = instanceRepository.findById(source.getInstanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Integration instance not found: " + source.getInstanceId()));

        Map<String, Object> sourceMap = parseMap(source.getConfigData());
        Map<String, Object> targetMap = parseMap(target.getConfigData());

        Map<String, Object> sanitizedSource = sanitizeMap(sourceMap);
        Map<String, Object> sanitizedTarget = sanitizeMap(targetMap);

        List<FieldDifferenceDto> differences = computeFieldDifferences(sourceMap, targetMap);

        // Include credential reference difference if applicable
        if (!Objects.equals(source.getCredentialReference(), target.getCredentialReference())) {
            differences.add(FieldDifferenceDto.builder()
                    .fieldPath("credentialReference")
                    .changeType(source.getCredentialReference() == null ? DiffChangeType.ADDED :
                            target.getCredentialReference() == null ? DiffChangeType.REMOVED : DiffChangeType.MODIFIED)
                    .oldValue(source.getCredentialReference())
                    .newValue(target.getCredentialReference())
                    .sensitive(true)
                    .compatibilityImpact("Vault credential binding changed.")
                    .build());
        }

        var assessment = riskAssessmentService.assessRisk(
                source.getCredentialReference(),
                target.getCredentialReference(),
                sourceMap,
                targetMap,
                differences,
                targetEnv.isProduction()
        );

        CompatibilityAssessmentStatus compatibilityStatus = determineCompatibility(differences, assessment);

        return VersionComparisonResultDto.builder()
                .sourceConfigId(source.getId())
                .sourceVersion(source.getConfigVersion())
                .sourceEnvironmentKey(sourceEnv.getEnvKey())
                .targetConfigId(target.getId())
                .targetVersion(target.getConfigVersion())
                .targetEnvironmentKey(targetEnv.getEnvKey())
                .instanceId(inst.getId())
                .instanceName(inst.getName())
                .overallClassification(assessment.classification())
                .overallRiskLevel(assessment.riskLevel())
                .riskReasons(assessment.reasons())
                .compatibilityStatus(compatibilityStatus)
                .differences(differences)
                .requiresApproval(assessment.requiresApproval())
                .sanitizedSourceData(sanitizedSource)
                .sanitizedTargetData(sanitizedTarget)
                .build();
    }

    public List<FieldDifferenceDto> computeFieldDifferences(Map<String, Object> oldMap, Map<String, Object> newMap) {
        List<FieldDifferenceDto> diffs = new ArrayList<>();
        Set<String> allKeys = new TreeSet<>();
        if (oldMap != null) allKeys.addAll(oldMap.keySet());
        if (newMap != null) allKeys.addAll(newMap.keySet());

        for (String key : allKeys) {
            boolean inOld = oldMap != null && oldMap.containsKey(key);
            boolean inNew = newMap != null && newMap.containsKey(key);

            if (!inOld && inNew) {
                diffs.add(FieldDifferenceDto.builder()
                        .fieldPath(key)
                        .changeType(DiffChangeType.ADDED)
                        .oldValue(null)
                        .newValue(sanitizeValue(key, newMap.get(key)))
                        .sensitive(isSensitiveKey(key))
                        .build());
            } else if (inOld && !inNew) {
                diffs.add(FieldDifferenceDto.builder()
                        .fieldPath(key)
                        .changeType(DiffChangeType.REMOVED)
                        .oldValue(sanitizeValue(key, oldMap.get(key)))
                        .newValue(null)
                        .sensitive(isSensitiveKey(key))
                        .build());
            } else if (inOld && inNew) {
                Object oldVal = oldMap.get(key);
                Object newVal = newMap.get(key);
                if (!Objects.equals(oldVal, newVal)) {
                    diffs.add(FieldDifferenceDto.builder()
                            .fieldPath(key)
                            .changeType(DiffChangeType.MODIFIED)
                            .oldValue(sanitizeValue(key, oldVal))
                            .newValue(sanitizeValue(key, newVal))
                            .sensitive(isSensitiveKey(key))
                            .build());
                }
            }
        }
        return diffs;
    }

    private CompatibilityAssessmentStatus determineCompatibility(
            List<FieldDifferenceDto> differences,
            IntegrationRiskAssessmentService.AssessmentResult assessment
    ) {
        if (assessment.reasons().stream().anyMatch(r -> r.contains("Insecure protocol downgrade"))) {
            return CompatibilityAssessmentStatus.BLOCKED;
        }
        boolean hasRemovals = differences.stream().anyMatch(d -> d.getChangeType() == DiffChangeType.REMOVED);
        if (hasRemovals) {
            return CompatibilityAssessmentStatus.WARNING;
        }
        if (differences.isEmpty()) {
            return CompatibilityAssessmentStatus.VALIDATED;
        }
        return CompatibilityAssessmentStatus.VALIDATED;
    }

    public Map<String, Object> sanitizeMap(Map<String, Object> input) {
        if (input == null) return new HashMap<>();
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : input.entrySet()) {
            result.put(entry.getKey(), sanitizeValue(entry.getKey(), entry.getValue()));
        }
        return result;
    }

    public Object sanitizeValue(String key, Object value) {
        if (value == null) return null;
        if (isSensitiveKey(key)) {
            return "********";
        }
        if (value instanceof String strVal) {
            return IntegrationLogSanitizer.sanitize(strVal);
        }
        return value;
    }

    public boolean isSensitiveKey(String key) {
        if (key == null) return false;
        String lower = key.toLowerCase();
        return SENSITIVE_KEY_NAMES.stream().anyMatch(lower::contains);
    }

    public Map<String, Object> parseMap(String json) {
        if (json == null || json.isBlank()) return new HashMap<>();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ex) {
            log.warn("Failed to parse config json: {}", ex.getMessage());
            return new HashMap<>();
        }
    }
}
