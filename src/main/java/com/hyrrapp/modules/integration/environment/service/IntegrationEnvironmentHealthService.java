package com.hyrrapp.modules.integration.environment.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.environment.dto.EnvironmentHealthSummaryDto;
import com.hyrrapp.modules.integration.environment.dto.IntegrationEnvironmentDto;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigValidationStatus;
import com.hyrrapp.modules.integration.environment.repository.IntegrationConfigPromotionRecordRepository;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentConfigRepository;
import com.hyrrapp.modules.integration.environment.repository.IntegrationEnvironmentRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationEnvironmentHealthService {

    private final IntegrationEnvironmentService environmentService;
    private final IntegrationEnvironmentConfigRepository configRepository;
    private final IntegrationEnvironmentRepository environmentRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationConfigPromotionRecordRepository promotionRecordRepository;
    private final IntegrationAuthorizationService authorizationService;

    @Transactional(readOnly = true)
    public EnvironmentHealthSummaryDto getHealthSummary(UserPrincipal principal) {
        List<IntegrationEnvironmentDto> envDtos = environmentService.listEnvironments(principal);

        Long companyId = authorizationService.resolvePrimaryCompanyId(principal);
        List<IntegrationInstance> instances;
        if (companyId != null) {
            instances = instanceRepository.findByCompanyId(companyId);
        } else {
            instances = instanceRepository.findByUserId(principal.getId());
        }

        int totalConfigs = 0;
        int activeConfigs = 0;
        int validConfigs = 0;
        int warningConfigs = 0;
        int invalidConfigs = 0;

        List<EnvironmentHealthSummaryDto.EnvironmentHealthItemDto> healthItems = new ArrayList<>();

        for (IntegrationEnvironmentDto envDto : envDtos) {
            List<IntegrationEnvironmentConfig> envConfigs = configRepository.findByEnvironmentId(envDto.getId());
            totalConfigs += envConfigs.size();

            int envActive = 0;
            int envValid = 0;
            int envError = 0;

            for (IntegrationEnvironmentConfig c : envConfigs) {
                if (c.isActive()) {
                    envActive++;
                    activeConfigs++;
                }
                if (ConfigValidationStatus.VALID.equals(c.getValidationStatus())) {
                    envValid++;
                    validConfigs++;
                } else if (ConfigValidationStatus.WARNING.equals(c.getValidationStatus())) {
                    warningConfigs++;
                } else if (ConfigValidationStatus.INVALID.equals(c.getValidationStatus()) || ConfigValidationStatus.BLOCKED.equals(c.getValidationStatus())) {
                    envError++;
                    invalidConfigs++;
                }
            }

            String overallStatus;
            if (envConfigs.isEmpty()) {
                overallStatus = "UNCONFIGURED";
            } else if (envError > 0) {
                overallStatus = "DEGRADED";
            } else if (envActive < instances.size() && !instances.isEmpty()) {
                overallStatus = "WARNING";
            } else {
                overallStatus = "HEALTHY";
            }

            healthItems.add(EnvironmentHealthSummaryDto.EnvironmentHealthItemDto.builder()
                    .environmentId(envDto.getId())
                    .envKey(envDto.getEnvKey())
                    .name(envDto.getName())
                    .isProduction(envDto.isProduction())
                    .overallStatus(overallStatus)
                    .totalInstances(instances.size())
                    .configuredInstances(envConfigs.size())
                    .activeInstances(envActive)
                    .validCount(envValid)
                    .errorCount(envError)
                    .build());
        }

        long blockedPromotions = promotionRecordRepository.count();

        return EnvironmentHealthSummaryDto.builder()
                .totalEnvironments(envDtos.size())
                .activeEnvironments((int) envDtos.stream().filter(e -> "ACTIVE".equalsIgnoreCase(e.getStatus().name())).count())
                .totalConfigs(totalConfigs)
                .activeConfigs(activeConfigs)
                .validConfigs(validConfigs)
                .warningConfigs(warningConfigs)
                .invalidConfigs(invalidConfigs)
                .blockedPromotions((int) blockedPromotions)
                .environmentHealth(healthItems)
                .build();
    }
}
