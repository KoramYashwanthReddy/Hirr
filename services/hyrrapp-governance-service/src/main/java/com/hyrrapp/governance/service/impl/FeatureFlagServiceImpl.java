package com.hyrrapp.governance.service.impl;

import com.hyrrapp.governance.dto.*;
import com.hyrrapp.governance.model.GovernanceFeatureFlag;
import com.hyrrapp.governance.repository.GovernanceFeatureFlagRepository;
import com.hyrrapp.governance.service.AuditLogService;
import com.hyrrapp.governance.service.FeatureFlagService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeatureFlagServiceImpl implements FeatureFlagService {

    private final GovernanceFeatureFlagRepository featureFlagRepository;
    private final AuditLogService auditLogService;

    @Override
    @Transactional(readOnly = true)
    public Page<FeatureFlagDto> listFeatureFlags(String category, String status, String environment, Pageable pageable) {
        Specification<GovernanceFeatureFlag> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (category != null && !category.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("category")), category.toLowerCase()));
            }
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), status.toUpperCase()));
            }
            if (environment != null && !environment.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("environment")), environment.toLowerCase()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return featureFlagRepository.findAll(spec, pageable).map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeatureFlagDto> getAllActiveFlags(String environment) {
        String env = (environment != null && !environment.isBlank()) ? environment : "Production";
        return featureFlagRepository.findAllByEnvironment(env).stream()
                .filter(GovernanceFeatureFlag::isEnabled)
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureFlagDto getFeatureFlagByKey(String flagKey) {
        return featureFlagRepository.findByFlagKey(flagKey)
                .map(this::mapToDto)
                .orElseThrow(() -> new IllegalArgumentException("Feature flag not found with key: " + flagKey));
    }

    @Override
    @Transactional
    public FeatureFlagDto createFeatureFlag(CreateFeatureFlagRequest request, String actor) {
        if (featureFlagRepository.existsByFlagKey(request.getFlagKey())) {
            throw new IllegalArgumentException("Feature flag key already exists: " + request.getFlagKey());
        }

        LocalDateTime now = LocalDateTime.now();
        GovernanceFeatureFlag entity = GovernanceFeatureFlag.builder()
                .name(request.getName())
                .flagKey(request.getFlagKey().trim().toLowerCase())
                .description(request.getDescription())
                .category(request.getCategory() != null ? request.getCategory() : "General")
                .owner(request.getOwner() != null ? request.getOwner() : actor)
                .enabled(request.isEnabled())
                .status(request.getStatus() != null ? request.getStatus().toUpperCase() : (request.isEnabled() ? "ACTIVE" : "DISABLED"))
                .environment(request.getEnvironment() != null ? request.getEnvironment() : "Production")
                .targetingScope(request.getTargetingScope() != null ? request.getTargetingScope() : "All Tenants")
                .rolloutPercentage(request.getRolloutPercentage() != null ? request.getRolloutPercentage() : 0)
                .tags(request.getTags())
                .createdBy(actor != null ? actor : "system")
                .updatedBy(actor != null ? actor : "system")
                .createdAt(now)
                .updatedAt(now)
                .build();

        GovernanceFeatureFlag saved = featureFlagRepository.save(entity);

        auditLogService.recordAuditLog(CreateAuditLogRequest.builder()
                .actorEmail(actor != null ? actor : "system@hyrrapp.com")
                .actorRole("ADMIN")
                .action("FEATURE_FLAG_CREATE")
                .resourceType("FEATURE_FLAG")
                .resourceId(saved.getFlagKey())
                .outcome("SUCCESS")
                .severity("INFO")
                .details("Created feature flag " + saved.getFlagKey() + " with enabled=" + saved.isEnabled())
                .build());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public FeatureFlagDto updateFeatureFlag(String flagKey, UpdateFeatureFlagRequest request, String actor) {
        GovernanceFeatureFlag flag = featureFlagRepository.findByFlagKey(flagKey)
                .orElseThrow(() -> new IllegalArgumentException("Feature flag not found with key: " + flagKey));

        if (request.getName() != null) flag.setName(request.getName());
        if (request.getDescription() != null) flag.setDescription(request.getDescription());
        if (request.getCategory() != null) flag.setCategory(request.getCategory());
        if (request.getOwner() != null) flag.setOwner(request.getOwner());
        if (request.getEnabled() != null) {
            flag.setEnabled(request.getEnabled());
            flag.setStatus(request.getEnabled() ? "ACTIVE" : "DISABLED");
        }
        if (request.getStatus() != null) flag.setStatus(request.getStatus().toUpperCase());
        if (request.getEnvironment() != null) flag.setEnvironment(request.getEnvironment());
        if (request.getTargetingScope() != null) flag.setTargetingScope(request.getTargetingScope());
        if (request.getRolloutPercentage() != null) flag.setRolloutPercentage(request.getRolloutPercentage());
        if (request.getTags() != null) flag.setTags(request.getTags());

        flag.setUpdatedBy(actor != null ? actor : "system");
        flag.setUpdatedAt(LocalDateTime.now());

        GovernanceFeatureFlag saved = featureFlagRepository.save(flag);

        auditLogService.recordAuditLog(CreateAuditLogRequest.builder()
                .actorEmail(actor != null ? actor : "system@hyrrapp.com")
                .actorRole("ADMIN")
                .action("FEATURE_FLAG_UPDATE")
                .resourceType("FEATURE_FLAG")
                .resourceId(flagKey)
                .outcome("SUCCESS")
                .severity("INFO")
                .details("Updated feature flag metadata for " + flagKey)
                .build());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public FeatureFlagDto toggleFeatureFlag(String flagKey, boolean enabled, String actor) {
        GovernanceFeatureFlag flag = featureFlagRepository.findByFlagKey(flagKey)
                .orElseThrow(() -> new IllegalArgumentException("Feature flag not found with key: " + flagKey));

        flag.setEnabled(enabled);
        flag.setStatus(enabled ? "ACTIVE" : "DISABLED");
        flag.setUpdatedBy(actor != null ? actor : "system");
        flag.setUpdatedAt(LocalDateTime.now());

        GovernanceFeatureFlag saved = featureFlagRepository.save(flag);

        auditLogService.recordAuditLog(CreateAuditLogRequest.builder()
                .actorEmail(actor != null ? actor : "system@hyrrapp.com")
                .actorRole("ADMIN")
                .action("FEATURE_FLAG_TOGGLE")
                .resourceType("FEATURE_FLAG")
                .resourceId(flagKey)
                .outcome("SUCCESS")
                .severity(enabled ? "INFO" : "WARNING")
                .details("Toggled feature flag " + flagKey + " to " + (enabled ? "ENABLED" : "DISABLED"))
                .build());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public FeatureFlagDto updateRolloutPercentage(String flagKey, int percentage, String actor) {
        if (percentage < 0 || percentage > 100) {
            throw new IllegalArgumentException("Rollout percentage must be between 0 and 100, received: " + percentage);
        }

        GovernanceFeatureFlag flag = featureFlagRepository.findByFlagKey(flagKey)
                .orElseThrow(() -> new IllegalArgumentException("Feature flag not found with key: " + flagKey));

        flag.setRolloutPercentage(percentage);
        if (percentage > 0 && percentage < 100) {
            flag.setStatus("PILOT");
        } else if (percentage == 100) {
            flag.setStatus("ACTIVE");
            flag.setEnabled(true);
        }
        flag.setUpdatedBy(actor != null ? actor : "system");
        flag.setUpdatedAt(LocalDateTime.now());

        GovernanceFeatureFlag saved = featureFlagRepository.save(flag);

        auditLogService.recordAuditLog(CreateAuditLogRequest.builder()
                .actorEmail(actor != null ? actor : "system@hyrrapp.com")
                .actorRole("ADMIN")
                .action("FEATURE_FLAG_ROLLOUT_CHANGE")
                .resourceType("FEATURE_FLAG")
                .resourceId(flagKey)
                .outcome("SUCCESS")
                .severity("INFO")
                .details("Updated rollout percentage for " + flagKey + " to " + percentage + "%")
                .build());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public FeatureFlagDto archiveFeatureFlag(String flagKey, String actor) {
        GovernanceFeatureFlag flag = featureFlagRepository.findByFlagKey(flagKey)
                .orElseThrow(() -> new IllegalArgumentException("Feature flag not found with key: " + flagKey));

        flag.setEnabled(false);
        flag.setStatus("ARCHIVED");
        flag.setArchivedAt(LocalDateTime.now());
        flag.setUpdatedBy(actor != null ? actor : "system");
        flag.setUpdatedAt(LocalDateTime.now());

        GovernanceFeatureFlag saved = featureFlagRepository.save(flag);

        auditLogService.recordAuditLog(CreateAuditLogRequest.builder()
                .actorEmail(actor != null ? actor : "system@hyrrapp.com")
                .actorRole("ADMIN")
                .action("FEATURE_FLAG_ARCHIVE")
                .resourceType("FEATURE_FLAG")
                .resourceId(flagKey)
                .outcome("SUCCESS")
                .severity("WARNING")
                .details("Archived feature flag " + flagKey)
                .build());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureEvaluationResponse evaluateFeature(FeatureEvaluationRequest request) {
        return featureFlagRepository.findByFlagKey(request.getFlagKey())
                .map(flag -> {
                    if ("ARCHIVED".equalsIgnoreCase(flag.getStatus())) {
                        return FeatureEvaluationResponse.builder()
                                .flagKey(flag.getFlagKey())
                                .enabled(false)
                                .reason("FLAG_ARCHIVED")
                                .version(flag.getVersion())
                                .build();
                    }

                    if (!flag.isEnabled()) {
                        return FeatureEvaluationResponse.builder()
                                .flagKey(flag.getFlagKey())
                                .enabled(false)
                                .reason("FLAG_DISABLED")
                                .version(flag.getVersion())
                                .build();
                    }

                    Integer rollout = flag.getRolloutPercentage();
                    if (rollout != null && rollout > 0 && rollout < 100) {
                        String seed = (request.getUserId() != null && !request.getUserId().isBlank())
                                ? request.getUserId()
                                : (request.getTenantId() != null ? request.getTenantId() : "ANONYMOUS");

                        int bucket = Math.abs((seed + ":" + flag.getFlagKey()).hashCode()) % 100;
                        boolean inRollout = bucket < rollout;
                        return FeatureEvaluationResponse.builder()
                                .flagKey(flag.getFlagKey())
                                .enabled(inRollout)
                                .reason(inRollout ? "ROLLOUT_MATCH" : "ROLLOUT_MISMATCH")
                                .version(flag.getVersion())
                                .build();
                    }

                    return FeatureEvaluationResponse.builder()
                            .flagKey(flag.getFlagKey())
                            .enabled(true)
                            .reason("GLOBAL_ENABLED")
                            .version(flag.getVersion())
                            .build();
                })
                .orElse(FeatureEvaluationResponse.builder()
                        .flagKey(request.getFlagKey())
                        .enabled(false)
                        .reason("FLAG_NOT_FOUND")
                        .version(0L)
                        .build());
    }

    private FeatureFlagDto mapToDto(GovernanceFeatureFlag flag) {
        return FeatureFlagDto.builder()
                .id(flag.getId())
                .name(flag.getName())
                .flagKey(flag.getFlagKey())
                .description(flag.getDescription())
                .category(flag.getCategory())
                .owner(flag.getOwner())
                .enabled(flag.isEnabled())
                .status(flag.getStatus())
                .version(flag.getVersion())
                .environment(flag.getEnvironment())
                .targetingScope(flag.getTargetingScope())
                .rolloutPercentage(flag.getRolloutPercentage())
                .tags(flag.getTags())
                .createdBy(flag.getCreatedBy())
                .updatedBy(flag.getUpdatedBy())
                .createdAt(flag.getCreatedAt())
                .updatedAt(flag.getUpdatedAt())
                .archivedAt(flag.getArchivedAt())
                .build();
    }
}
