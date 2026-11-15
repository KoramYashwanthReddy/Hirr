package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagStatus;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.service.FeatureFlagService;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.featureflag.service.FeatureAuditService;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeatureFlagServiceImpl implements FeatureFlagService {

    private final FeatureFlagRepository featureFlagRepository;
    private final SuperAdminAuditLogService auditLogService;
    private final SuperAdminAuditLogRepository auditLogRepository;

    @Autowired(required = false)
    private FeatureAuditService featureAuditService;

    @Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine> evaluationEngineProvider;

    private void evictEvaluationCache() {
        if (evaluationEngineProvider != null) {
            var engine = evaluationEngineProvider.getIfAvailable();
            if (engine != null) {
                engine.clearCache();
            }
        }
    }

    @PostConstruct
    public void init() {
        try {
            seedDefaultFlagsIfEmpty();
        } catch (Exception e) {
            log.warn("Could not seed default feature flags: {}", e.getMessage());
        }
    }

    @Override
    @Transactional
    public FeatureFlagResponse createFeatureFlag(CreateFeatureFlagRequest request, String actorEmail, Long actorId) {
        String normalizedKey = request.getFlagKey().trim().toUpperCase();

        if (featureFlagRepository.existsByFlagKey(normalizedKey)) {
            throw new DuplicateResourceException("FeatureFlag", "flagKey", normalizedKey);
        }

        boolean isEnabled = Boolean.TRUE.equals(request.getEnabled());
        FeatureFlagStatus initialStatus = isEnabled ? FeatureFlagStatus.ACTIVE : FeatureFlagStatus.DISABLED;

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";

        FeatureFlag flag = FeatureFlag.builder()
                .name(request.getName().trim())
                .flagKey(normalizedKey)
                .description(request.getDescription())
                .category(request.getCategory().trim())
                .owner(request.getOwner() != null && !request.getOwner().isBlank() ? request.getOwner().trim() : actor)
                .enabled(isEnabled)
                .status(initialStatus)
                .environment(request.getEnvironment() != null && !request.getEnvironment().isBlank() ? request.getEnvironment().trim() : "Production")
                .targetingScope(request.getTargetingScope() != null && !request.getTargetingScope().isBlank() ? request.getTargetingScope().trim() : "All Tenants")
                .rolloutPercentage(request.getRolloutPercentage() != null ? request.getRolloutPercentage() : (isEnabled ? 100 : 0))
                .tags(request.getTags())
                .moduleName(request.getModuleName())
                .createdBy(actor)
                .updatedBy(actor)
                .version(0L)
                .build();

        FeatureFlag saved = featureFlagRepository.save(flag);

        auditLogService.logAction(
                actorId,
                actor,
                saved.getId(),
                saved.getFlagKey(),
                "FEATURE_FLAG_CREATED",
                String.format("Created feature flag '%s' [%s] with initial status %s", saved.getName(), saved.getFlagKey(), saved.getStatus())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "FEATURE_FLAG_CREATED",
                    AuditResourceType.FEATURE_FLAG,
                    saved.getId().toString(),
                    saved.getFlagKey(),
                    saved.getEnvironment(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "INITIAL_CREATION",
                    String.format("Created feature flag '%s' [%s] with initial status %s", saved.getName(), saved.getFlagKey(), saved.getStatus()),
                    null,
                    saved
            );
        }

        evictEvaluationCache();
        log.info("Feature flag created: {} [{}] by {}", saved.getName(), saved.getFlagKey(), actor);
        return FeatureFlagResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FeatureFlagResponse> getFeatureFlags(
            int page,
            int size,
            String search,
            String category,
            String status,
            Boolean enabled,
            String owner,
            String sortBy,
            String sortDirection
    ) {
        if (page < 0) page = 0;
        if (size <= 0) size = 10;
        if (size > 100) size = 100;

        String sortField = mapSortField(sortBy);
        Sort.Direction direction = "ASC".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortField));

        Specification<FeatureFlag> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.trim().isEmpty()) {
                String searchPattern = "%" + search.trim().toLowerCase() + "%";
                Predicate nameLike = cb.like(cb.lower(root.get("name")), searchPattern);
                Predicate keyLike = cb.like(cb.lower(root.get("flagKey")), searchPattern);
                Predicate descLike = cb.like(cb.lower(root.get("description")), searchPattern);
                predicates.add(cb.or(nameLike, keyLike, descLike));
            }

            if (category != null && !category.trim().isEmpty() && !"ALL".equalsIgnoreCase(category)) {
                predicates.add(cb.equal(cb.lower(root.get("category")), category.trim().toLowerCase()));
            }

            if (status != null && !status.trim().isEmpty() && !"ALL".equalsIgnoreCase(status)) {
                try {
                    FeatureFlagStatus statusEnum = FeatureFlagStatus.fromString(status);
                    predicates.add(cb.equal(root.get("status"), statusEnum));
                } catch (IllegalArgumentException ignored) {
                }
            }

            if (enabled != null) {
                predicates.add(cb.equal(root.get("enabled"), enabled));
            }

            if (owner != null && !owner.trim().isEmpty()) {
                predicates.add(cb.like(cb.lower(root.get("owner")), "%" + owner.trim().toLowerCase() + "%"));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<FeatureFlag> pageResult = featureFlagRepository.findAll(spec, pageable);
        return PageResponse.of(pageResult, FeatureFlagResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureFlagResponse getFeatureFlagById(Long id) {
        FeatureFlag flag = featureFlagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", id));
        return FeatureFlagResponse.fromEntity(flag);
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureFlagResponse getFeatureFlagByKey(String flagKey) {
        String normalizedKey = flagKey.trim().toUpperCase();
        FeatureFlag flag = featureFlagRepository.findByFlagKey(normalizedKey)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "flagKey", normalizedKey));
        return FeatureFlagResponse.fromEntity(flag);
    }

    @Override
    @Transactional
    public FeatureFlagResponse updateFeatureFlag(Long id, UpdateFeatureFlagRequest request, String actorEmail, Long actorId) {
        FeatureFlag flag = featureFlagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", id));

        if (flag.getStatus() == FeatureFlagStatus.ARCHIVED) {
            throw new BadRequestException("Cannot edit an archived feature flag. Please restore it first.");
        }

        if (request.getVersion() != null && !request.getVersion().equals(flag.getVersion())) {
            throw new OptimisticLockException("Feature flag was modified by another administrator (version mismatch).");
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";

        String oldName = flag.getName();
        String oldCategory = flag.getCategory();

        Map<String, Object> beforeState = Map.of(
                "name", flag.getName(),
                "description", flag.getDescription() != null ? flag.getDescription() : "",
                "category", flag.getCategory(),
                "owner", flag.getOwner() != null ? flag.getOwner() : "",
                "environment", flag.getEnvironment() != null ? flag.getEnvironment() : "",
                "targetingScope", flag.getTargetingScope() != null ? flag.getTargetingScope() : "",
                "rolloutPercentage", flag.getRolloutPercentage() != null ? flag.getRolloutPercentage() : 0,
                "version", flag.getVersion() != null ? flag.getVersion() : 0L
        );

        flag.setName(request.getName().trim());
        flag.setDescription(request.getDescription());
        flag.setCategory(request.getCategory().trim());
        if (request.getOwner() != null && !request.getOwner().isBlank()) {
            flag.setOwner(request.getOwner().trim());
        }
        if (request.getEnvironment() != null) {
            flag.setEnvironment(request.getEnvironment().trim());
        }
        if (request.getTargetingScope() != null) {
            flag.setTargetingScope(request.getTargetingScope().trim());
        }
        if (request.getRolloutPercentage() != null) {
            flag.setRolloutPercentage(request.getRolloutPercentage());
        }
        if (request.getTags() != null) {
            flag.setTags(request.getTags());
        }
        if (request.getModuleName() != null) {
            flag.setModuleName(request.getModuleName());
        }
        flag.setUpdatedBy(actor);

        FeatureFlag updated = featureFlagRepository.save(flag);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getFlagKey(),
                "FEATURE_FLAG_UPDATED",
                String.format("Updated metadata: name='%s'->'%s', category='%s'->'%s'", oldName, updated.getName(), oldCategory, updated.getCategory())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "FEATURE_FLAG_UPDATED",
                    AuditResourceType.FEATURE_FLAG,
                    updated.getId().toString(),
                    updated.getFlagKey(),
                    updated.getEnvironment(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "METADATA_UPDATE",
                    String.format("Updated feature flag '%s' [%s] configuration", updated.getName(), updated.getFlagKey()),
                    beforeState,
                    updated
            );
        }

        evictEvaluationCache();
        log.info("Feature flag updated: {} [{}] by {}", updated.getName(), updated.getFlagKey(), actor);
        return FeatureFlagResponse.fromEntity(updated);
    }

    @Override
    @Transactional
    public FeatureFlagResponse updateFeatureFlagStatus(Long id, UpdateFeatureFlagStatusRequest request, String actorEmail, Long actorId) {
        FeatureFlag flag = featureFlagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", id));

        if (request.getVersion() != null && !request.getVersion().equals(flag.getVersion())) {
            throw new OptimisticLockException("Feature flag was modified by another administrator.");
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";

        boolean targetEnabled;
        if (request.getEnabled() != null) {
            targetEnabled = request.getEnabled();
        } else if (request.getStatus() != null) {
            FeatureFlagStatus requestedStatus = FeatureFlagStatus.fromString(request.getStatus());
            if (requestedStatus == FeatureFlagStatus.ARCHIVED) {
                return archiveFeatureFlag(id, request.getReason(), actorEmail, actorId);
            }
            targetEnabled = (requestedStatus == FeatureFlagStatus.ACTIVE);
        } else {
            throw new BadRequestException("Either enabled or status must be provided");
        }

        if (flag.getStatus() == FeatureFlagStatus.ARCHIVED && targetEnabled) {
            throw new BadRequestException("Cannot enable an archived feature flag. It must be un-archived first.");
        }

        FeatureFlagStatus oldStatus = flag.getStatus();
        boolean oldEnabled = flag.isEnabled();

        Map<String, Object> beforeState = Map.of(
                "enabled", oldEnabled,
                "status", oldStatus.name(),
                "rolloutPercentage", flag.getRolloutPercentage() != null ? flag.getRolloutPercentage() : 0,
                "version", flag.getVersion() != null ? flag.getVersion() : 0L
        );

        flag.setEnabled(targetEnabled);
        flag.setStatus(targetEnabled ? FeatureFlagStatus.ACTIVE : FeatureFlagStatus.DISABLED);
        flag.setUpdatedBy(actor);

        if (flag.getRolloutPercentage() == null || (targetEnabled && flag.getRolloutPercentage() == 0)) {
            flag.setRolloutPercentage(targetEnabled ? 100 : 0);
        }

        FeatureFlag saved = featureFlagRepository.save(flag);

        String action = targetEnabled ? "FEATURE_FLAG_ENABLED" : "FEATURE_FLAG_DISABLED";
        String details = String.format("Status transition: enabled=%s->%s, status=%s->%s. Reason: %s",
                oldEnabled, targetEnabled, oldStatus, saved.getStatus(),
                (request.getReason() != null ? request.getReason() : "None provided"));

        auditLogService.logAction(actorId, actor, saved.getId(), saved.getFlagKey(), action, details);

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    action,
                    AuditResourceType.FEATURE_FLAG,
                    saved.getId().toString(),
                    saved.getFlagKey(),
                    saved.getEnvironment(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    request.getReason() != null ? request.getReason() : "STATUS_TRANSITION",
                    details,
                    beforeState,
                    saved
            );
        }

        evictEvaluationCache();
        log.info("Feature flag status updated: {} [{}] -> enabled={} by {}", saved.getName(), saved.getFlagKey(), targetEnabled, actor);
        return FeatureFlagResponse.fromEntity(saved);
    }

    @Override
    @Transactional
    public FeatureFlagResponse toggleFeatureFlag(Long id, String requestedStatus, String actorEmail, Long actorId) {
        FeatureFlag flag = featureFlagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", id));

        boolean nextEnabled;
        if (requestedStatus != null && !requestedStatus.isBlank()) {
            FeatureFlagStatus st = FeatureFlagStatus.fromString(requestedStatus);
            nextEnabled = (st == FeatureFlagStatus.ACTIVE);
        } else {
            nextEnabled = !flag.isEnabled();
        }

        UpdateFeatureFlagStatusRequest req = UpdateFeatureFlagStatusRequest.builder()
                .enabled(nextEnabled)
                .build();

        return updateFeatureFlagStatus(id, req, actorEmail, actorId);
    }

    @Override
    @Transactional
    public FeatureFlagResponse archiveFeatureFlag(Long id, String reason, String actorEmail, Long actorId) {
        FeatureFlag flag = featureFlagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", id));

        if (flag.getStatus() == FeatureFlagStatus.ARCHIVED) {
            return FeatureFlagResponse.fromEntity(flag);
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "System Admin";

        FeatureFlagStatus oldStatus = flag.getStatus();

        Map<String, Object> beforeState = Map.of(
                "enabled", flag.isEnabled(),
                "status", oldStatus.name(),
                "version", flag.getVersion() != null ? flag.getVersion() : 0L
        );

        flag.setStatus(FeatureFlagStatus.ARCHIVED);
        flag.setEnabled(false);
        flag.setArchivedAt(LocalDateTime.now());
        flag.setUpdatedBy(actor);

        FeatureFlag saved = featureFlagRepository.save(flag);

        auditLogService.logAction(
                actorId,
                actor,
                saved.getId(),
                saved.getFlagKey(),
                "FEATURE_FLAG_ARCHIVED",
                String.format("Archived feature flag from status %s. Reason: %s", oldStatus, (reason != null ? reason : "Administrative archival"))
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "FEATURE_FLAG_ARCHIVED",
                    AuditResourceType.FEATURE_FLAG,
                    saved.getId().toString(),
                    saved.getFlagKey(),
                    saved.getEnvironment(),
                    null,
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    reason != null ? reason : "ADMINISTRATIVE_ARCHIVE",
                    String.format("Archived feature flag '%s' [%s] from status %s", saved.getName(), saved.getFlagKey(), oldStatus),
                    beforeState,
                    saved
            );
        }

        evictEvaluationCache();
        log.info("Feature flag archived: {} [{}] by {}", saved.getName(), saved.getFlagKey(), actor);
        return FeatureFlagResponse.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureFlagStatsResponse getFeatureFlagStats() {
        long total = featureFlagRepository.count();
        long enabled = featureFlagRepository.countByEnabled(true);
        long disabled = featureFlagRepository.countByStatus(FeatureFlagStatus.DISABLED);
        long archived = featureFlagRepository.countByStatus(FeatureFlagStatus.ARCHIVED);

        return FeatureFlagStatsResponse.builder()
                .totalFlags(total)
                .enabledFlags(enabled)
                .disabledFlags(disabled)
                .archivedFlags(archived)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeatureFlagHistoryResponse> getFeatureFlagHistory(Long id) {
        FeatureFlag flag = featureFlagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", id));

        List<SuperAdminAuditLog> logs = auditLogRepository.findByTargetIdOrderByTimestampDesc(flag.getId());

        return logs.stream()
                .filter(l -> l.getAction() != null && l.getAction().startsWith("FEATURE_FLAG_"))
                .map(l -> FeatureFlagHistoryResponse.builder()
                        .id(l.getId())
                        .action(l.getAction())
                        .actorEmail(l.getActorEmail())
                        .actorId(l.getActorId())
                        .details(l.getDetails())
                        .ipAddress(l.getIpAddress())
                        .timestamp(l.getTimestamp())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void seedDefaultFlagsIfEmpty() {
        if (featureFlagRepository.count() > 0) {
            return;
        }

        log.info("Seeding foundational feature flags into database...");
        List<FeatureFlag> defaults = List.of(
                FeatureFlag.builder()
                        .name("AI Resume Parser")
                        .flagKey("AI_RESUME_PARSER")
                        .description("Enable AI-powered resume parsing, skills extraction, and candidate profile enrichment.")
                        .category("AI & Automation")
                        .owner("Platform Team")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .environment("Production")
                        .targetingScope("All Tenants")
                        .rolloutPercentage(100)
                        .createdBy("System Admin")
                        .updatedBy("System Admin")
                        .build(),
                FeatureFlag.builder()
                        .name("Google Meet Auto-Scheduling")
                        .flagKey("GOOGLE_MEET_INTEGRATION")
                        .description("Automatic scheduling for interview calendar invites.")
                        .category("Integrations")
                        .owner("Platform Team")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .environment("Production")
                        .targetingScope("All Tenants")
                        .rolloutPercentage(100)
                        .createdBy("System Admin")
                        .updatedBy("System Admin")
                        .build(),
                FeatureFlag.builder()
                        .name("Advanced Platform Analytics V2")
                        .flagKey("ADVANCED_ANALYTICS_V2")
                        .description("Next-gen analytics and custom dashboard widgets.")
                        .category("Analytics & Reporting")
                        .owner("Analytics Team")
                        .enabled(false)
                        .status(FeatureFlagStatus.DISABLED)
                        .environment("Staging")
                        .targetingScope("Enterprise")
                        .rolloutPercentage(0)
                        .createdBy("System Admin")
                        .updatedBy("System Admin")
                        .build(),
                FeatureFlag.builder()
                        .name("Smart Job Matching")
                        .flagKey("SMART_JOB_MATCHING")
                        .description("AI-based job matching algorithm for candidate recommendations.")
                        .category("AI & Automation")
                        .owner("Product Team")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .environment("Production")
                        .targetingScope("All Tenants")
                        .rolloutPercentage(75)
                        .createdBy("System Admin")
                        .updatedBy("Product Team")
                        .build(),
                FeatureFlag.builder()
                        .name("Resume Builder V2")
                        .flagKey("RESUME_BUILDER_V2")
                        .description("Enhanced resume builder tool with template export.")
                        .category("Candidate Tools")
                        .owner("Product Team")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .environment("Production")
                        .targetingScope("All Tenants")
                        .rolloutPercentage(50)
                        .createdBy("System Admin")
                        .updatedBy("System Admin")
                        .build(),
                FeatureFlag.builder()
                        .name("Interview Auto-Reminders")
                        .flagKey("INTERVIEW_REMINDERS")
                        .description("Automated email & SMS reminders for interview schedules.")
                        .category("Communications")
                        .owner("Platform Team")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .environment("Production")
                        .targetingScope("All Tenants")
                        .rolloutPercentage(100)
                        .createdBy("System Admin")
                        .updatedBy("System Admin")
                        .build(),
                FeatureFlag.builder()
                        .name("Company Verification V2")
                        .flagKey("COMPANY_VERIFICATION_V2")
                        .description("Enhanced company verification workflow with automated document OCR.")
                        .category("Security & Verification")
                        .owner("Compliance")
                        .enabled(false)
                        .status(FeatureFlagStatus.DISABLED)
                        .environment("Staging")
                        .targetingScope("Selective")
                        .rolloutPercentage(25)
                        .createdBy("System Admin")
                        .updatedBy("Compliance")
                        .build(),
                FeatureFlag.builder()
                        .name("AI Job Recommendations")
                        .flagKey("AI_JOB_RECOMMENDATIONS")
                        .description("Personalized job recommendations for active job seekers.")
                        .category("AI & Automation")
                        .owner("Product Team")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .environment("Production")
                        .targetingScope("All Tenants")
                        .rolloutPercentage(60)
                        .createdBy("System Admin")
                        .updatedBy("Product Team")
                        .build(),
                FeatureFlag.builder()
                        .name("Trusted Job Search Verification Badge")
                        .flagKey(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_VERIFICATION_BADGE)
                        .description("Authoritative employer verification evidence and trust credential badges on job details.")
                        .category("Security & Verification")
                        .owner("Trust & Safety")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .environment("Production")
                        .targetingScope("All Tenants")
                        .rolloutPercentage(100)
                        .createdBy("System Admin")
                        .updatedBy("Trust & Safety")
                        .build(),
                FeatureFlag.builder()
                        .name("Explainable Match Scoring")
                        .flagKey(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_EXPLAINABLE_MATCH)
                        .description("Deterministic candidate-job compatibility scoring, match tier explainability, and skills gap analysis.")
                        .category("AI & Automation")
                        .owner("Recommendation Team")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .environment("Production")
                        .targetingScope("All Tenants")
                        .rolloutPercentage(100)
                        .createdBy("System Admin")
                        .updatedBy("Recommendation Team")
                        .build(),
                FeatureFlag.builder()
                        .name("Application Response Commitments")
                        .flagKey(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_RESPONSE_COMMITMENTS)
                        .description("Employer response commitments, response deadlines, and candidate application timeline transparency.")
                        .category("Application Lifecycle")
                        .owner("Candidate Experience")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .environment("Production")
                        .targetingScope("All Tenants")
                        .rolloutPercentage(100)
                        .createdBy("System Admin")
                        .updatedBy("Candidate Experience")
                        .build(),
                FeatureFlag.builder()
                        .name("Enhanced Job Search Filters")
                        .flagKey(com.hyrrapp.modules.jobs.features.TrustedJobSearchFeatureFlags.FLAG_ENHANCED_FILTERS)
                        .description("Multi-facet salary disclosure, workplace flexibility, and department filtering in job discovery.")
                        .category("Candidate Tools")
                        .owner("Search Team")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .environment("Production")
                        .targetingScope("All Tenants")
                        .rolloutPercentage(100)
                        .createdBy("System Admin")
                        .updatedBy("Search Team")
                        .build()
        );

        featureFlagRepository.saveAll(defaults);
        log.info("Successfully seeded 12 foundational feature flags.");
    }

    private String mapSortField(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) return "updatedAt";
        return switch (sortBy.toLowerCase()) {
            case "name" -> "name";
            case "flagkey", "key" -> "flagKey";
            case "status" -> "status";
            case "category" -> "category";
            case "createdat", "created" -> "createdAt";
            case "rollout", "rolloutpercentage" -> "rolloutPercentage";
            default -> "updatedAt";
        };
    }
}
