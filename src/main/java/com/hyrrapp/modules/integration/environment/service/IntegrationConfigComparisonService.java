package com.hyrrapp.modules.integration.environment.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.dto.ConfigPreviewDiffDto;
import com.hyrrapp.modules.integration.environment.dto.EnvironmentComparisonDto;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationConfigComparisonService {

    private final IntegrationEnvironmentService environmentService;
    private final IntegrationEnvironmentConfigService configService;
    private final IntegrationEnvironmentConfigRepository configRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationAuthorizationService authorizationService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public EnvironmentComparisonDto compareEnvironments(UserPrincipal principal, Long sourceEnvId, Long targetEnvId, Long singleInstanceId) {
        IntegrationEnvironment sourceEnv = environmentService.findAndAuthorize(principal, sourceEnvId);
        IntegrationEnvironment targetEnv = environmentService.findAndAuthorize(principal, targetEnvId);

        Long companyId = authorizationService.resolvePrimaryCompanyId(principal);
        List<IntegrationInstance> instances;
        if (singleInstanceId != null) {
            instances = instanceRepository.findById(singleInstanceId).map(List::of).orElse(Collections.emptyList());
        } else {
            if (companyId != null) {
                instances = instanceRepository.findByCompanyId(companyId);
            } else {
                instances = instanceRepository.findByUserId(principal.getId());
            }
        }

        List<EnvironmentComparisonDto.InstanceComparisonItemDto> comparisonItems = new ArrayList<>();

        for (IntegrationInstance inst : instances) {
            Optional<IntegrationEnvironmentConfig> sourceOpt = configRepository
                    .findByEnvironmentIdAndInstanceIdAndIsActiveTrue(sourceEnv.getId(), inst.getId());
            Optional<IntegrationEnvironmentConfig> targetOpt = configRepository
                    .findByEnvironmentIdAndInstanceIdAndIsActiveTrue(targetEnv.getId(), inst.getId());

            Map<String, Object> sourceMap = sourceOpt
                    .map(c -> configService.sanitizeMap(parseMap(c.getConfigData())))
                    .orElse(new HashMap<>());
            Map<String, Object> targetMap = targetOpt
                    .map(c -> configService.sanitizeMap(parseMap(c.getConfigData())))
                    .orElse(new HashMap<>());

            List<ConfigPreviewDiffDto.FieldDiffDto> diffs = configService.computeDiff(sourceMap, targetMap);

            List<String> missingInTarget = new ArrayList<>();
            for (String key : sourceMap.keySet()) {
                if (!targetMap.containsKey(key)) {
                    missingInTarget.add(key);
                }
            }

            List<String> warnings = new ArrayList<>();
            if (sourceOpt.isPresent() && targetOpt.isEmpty()) {
                warnings.add("Active configuration present in " + sourceEnv.getName() + " but missing in " + targetEnv.getName() + ".");
            }
            if (sourceOpt.isPresent() && targetOpt.isPresent()) {
                if (!Objects.equals(sourceOpt.get().getValidationStatus(), targetOpt.get().getValidationStatus())) {
                    warnings.add("Validation status discrepancy: " + sourceEnv.getName() + " is " +
                            sourceOpt.get().getValidationStatus() + " while " + targetEnv.getName() + " is " + targetOpt.get().getValidationStatus());
                }
            }

            comparisonItems.add(EnvironmentComparisonDto.InstanceComparisonItemDto.builder()
                    .instanceId(inst.getId())
                    .instanceName(inst.getName())
                    .providerId(inst.getProviderId())
                    .sourceConfigured(sourceOpt.isPresent())
                    .targetConfigured(targetOpt.isPresent())
                    .sourceVersion(sourceOpt.map(IntegrationEnvironmentConfig::getConfigVersion).orElse(null))
                    .targetVersion(targetOpt.map(IntegrationEnvironmentConfig::getConfigVersion).orElse(null))
                    .sourceValidationStatus(sourceOpt.map(c -> c.getValidationStatus().name()).orElse("NOT_CONFIGURED"))
                    .targetValidationStatus(targetOpt.map(c -> c.getValidationStatus().name()).orElse("NOT_CONFIGURED"))
                    .differences(diffs)
                    .missingSettingsInTarget(missingInTarget)
                    .warnings(warnings)
                    .build());
        }

        return EnvironmentComparisonDto.builder()
                .sourceEnvId(sourceEnv.getId())
                .sourceEnvKey(sourceEnv.getEnvKey())
                .sourceEnvName(sourceEnv.getName())
                .targetEnvId(targetEnv.getId())
                .targetEnvKey(targetEnv.getEnvKey())
                .targetEnvName(targetEnv.getName())
                .instanceComparisons(comparisonItems)
                .build();
    }

    private Map<String, Object> parseMap(String json) {
        if (json == null || json.isBlank()) return new HashMap<>();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ex) {
            return new HashMap<>();
        }
    }
}
