package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.CompanyOverrideCacheService;
import com.hyrrapp.modules.featureflag.service.CompanyOverrideService;
import com.hyrrapp.modules.featureflag.service.FeatureAuditService;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CompanyOverrideServiceImpl implements CompanyOverrideService {

    private final FeatureFlagCompanyOverrideRepository overrideRepository;
    private final FeatureFlagCompanyOverrideHistoryRepository historyRepository;
    private final CompanyRepository companyRepository;
    private final FeatureFlagRepository featureFlagRepository;
    private final EnvironmentRepository environmentRepository;
    private final CompanyOverrideCacheService cacheService;
    private final SuperAdminAuditLogService auditLogService;

    @Lazy
    private final FeatureEvaluationEngine evaluationEngine;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private FeatureAuditService featureAuditService;

    private Clock clock = Clock.systemUTC();

    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    @Override
    @Transactional
    public CompanyOverrideResponse createOverride(CreateCompanyOverrideRequest request, Long actorId, String actorEmail) {
        if (request == null) {
            throw new BadRequestException("Request body cannot be null.");
        }

        // Validate Company
        Company company = companyRepository.findById(request.getCompanyId())
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", request.getCompanyId()));

        if (Boolean.TRUE.equals(company.getDeleted())) {
            throw new BadRequestException("Cannot create an override for a deleted company.");
        }

        // Validate Feature Flag
        FeatureFlag flag = featureFlagRepository.findById(request.getFeatureFlagId())
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlag", "id", request.getFeatureFlagId()));

        if (flag.getStatus() == FeatureFlagStatus.ARCHIVED) {
            throw new BadRequestException("Cannot create an override for an archived feature flag.");
        }

        // Validate Environment if specified
        Environment env = null;
        if (request.getEnvironmentId() != null) {
            env = environmentRepository.findById(request.getEnvironmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Environment", "id", request.getEnvironmentId()));
            if (env.getStatus() != EnvironmentStatus.ACTIVE) {
                throw new BadRequestException("Cannot create an override for an inactive environment.");
            }
        }

        // Validate Rollout Percentage
        if (request.getOverrideType() == CompanyOverrideType.ROLLOUT_PERCENTAGE) {
            if (request.getRolloutPercentage() == null || request.getRolloutPercentage() < 0 || request.getRolloutPercentage() > 100) {
                throw new BadRequestException("Rollout percentage must be between 0 and 100 inclusive for ROLLOUT_PERCENTAGE override.");
            }
        }

        Instant now = clock.instant();
        Instant startsAt = request.getStartsAt() != null ? request.getStartsAt() : now;
        Instant expiresAt = request.getExpiresAt();

        if (expiresAt != null && !expiresAt.isAfter(startsAt)) {
            throw new BadRequestException("Expiration time must be after the effective start time.");
        }

        // Check for existing active/scheduled duplicate override
        Long envId = (env != null) ? env.getId() : null;
        Optional<FeatureFlagCompanyOverride> existing = overrideRepository.findExactOverride(
                company.getId(),
                flag.getId(),
                envId,
                List.of(CompanyOverrideStatus.ACTIVE, CompanyOverrideStatus.SCHEDULED)
        );

        if (existing.isPresent()) {
            throw new BadRequestException(String.format(
                    "An active or scheduled override already exists for Company '%s' and Feature '%s' in %s scope.",
                    company.getName(), flag.getFlagKey(), (env != null ? "environment '" + env.getKey() + "'" : "global")
            ));
        }

        CompanyOverrideStatus status = request.getInitialStatus();
        if (status == null) {
            status = startsAt.isAfter(now) ? CompanyOverrideStatus.SCHEDULED : CompanyOverrideStatus.ACTIVE;
        }

        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SUPER_ADMIN";

        FeatureFlagCompanyOverride override = FeatureFlagCompanyOverride.builder()
                .company(company)
                .featureFlag(flag)
                .environment(env)
                .overrideType(request.getOverrideType())
                .rolloutPercentage(request.getRolloutPercentage())
                .status(status)
                .startsAt(startsAt)
                .expiresAt(expiresAt)
                .reason(request.getReason())
                .createdBy(actor)
                .createdById(actorId)
                .updatedBy(actor)
                .build();

        FeatureFlagCompanyOverride saved = overrideRepository.save(override);

        recordHistory(saved, "CREATED", null, status.name(), null, saved.getOverrideType().name(),
                "Override created with status " + status, actor, actorId);

        auditLogService.logAction(
                actorId,
                actor,
                saved.getId(),
                flag.getFlagKey(),
                "COMPANY_OVERRIDE_CREATED",
                String.format("Created %s override (%s) for company '%s' on feature '%s'",
                        status, saved.getOverrideType(), company.getName(), flag.getFlagKey())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "COMPANY_OVERRIDE_CREATED",
                    AuditResourceType.COMPANY_OVERRIDE,
                    saved.getId().toString(),
                    flag.getFlagKey(),
                    saved.getEnvironment() != null ? saved.getEnvironment().getKey() : null,
                    company.getId(),
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "OVERRIDE_CREATE",
                    String.format("Created %s override (%s) for company '%s' on feature '%s'",
                            status, saved.getOverrideType(), company.getName(), flag.getFlagKey()),
                    null,
                    saved
            );
        }

        cacheService.evict(company.getId(), flag.getId(), envId);
        log.info("Created company override ID {} for company {} on flag {}", saved.getId(), company.getId(), flag.getFlagKey());
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public CompanyOverrideResponse updateOverride(Long overrideId, UpdateCompanyOverrideRequest request, Long actorId, String actorEmail) {
        FeatureFlagCompanyOverride override = overrideRepository.findById(overrideId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagCompanyOverride", "id", overrideId));

        if (override.getStatus() == CompanyOverrideStatus.REVOKED) {
            throw new BadRequestException("Cannot update a revoked company override.");
        }

        String prevStatus = override.getStatus().name();
        String prevType = override.getOverrideType().name();
        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SUPER_ADMIN";

        if (request.getOverrideType() != null) {
            override.setOverrideType(request.getOverrideType());
        }

        if (override.getOverrideType() == CompanyOverrideType.ROLLOUT_PERCENTAGE) {
            if (request.getRolloutPercentage() != null) {
                if (request.getRolloutPercentage() < 0 || request.getRolloutPercentage() > 100) {
                    throw new BadRequestException("Rollout percentage must be between 0 and 100 inclusive.");
                }
                override.setRolloutPercentage(request.getRolloutPercentage());
            }
        } else {
            override.setRolloutPercentage(null);
        }

        if (request.getStartsAt() != null) {
            override.setStartsAt(request.getStartsAt());
        }

        if (request.getExpiresAt() != null) {
            if (!request.getExpiresAt().isAfter(override.getStartsAt())) {
                throw new BadRequestException("Expiration time must be after the effective start time.");
            }
            override.setExpiresAt(request.getExpiresAt());
        }

        if (request.getReason() != null) {
            override.setReason(request.getReason());
        }

        if (request.getStatus() != null) {
            validateStatusTransition(override.getStatus(), request.getStatus());
            override.setStatus(request.getStatus());
        }

        override.setUpdatedBy(actor);
        FeatureFlagCompanyOverride updated = overrideRepository.save(override);

        recordHistory(updated, "UPDATED", prevStatus, updated.getStatus().name(), prevType,
                updated.getOverrideType().name(), "Override updated", actor, actorId);

        auditLogService.logAction(
                actorId,
                actor,
                updated.getId(),
                updated.getFeatureFlag().getFlagKey(),
                "COMPANY_OVERRIDE_UPDATED",
                String.format("Updated override ID %d for company '%s'", updated.getId(), updated.getCompany().getName())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "COMPANY_OVERRIDE_UPDATED",
                    AuditResourceType.COMPANY_OVERRIDE,
                    updated.getId().toString(),
                    updated.getFeatureFlag().getFlagKey(),
                    updated.getEnvironment() != null ? updated.getEnvironment().getKey() : null,
                    updated.getCompany().getId(),
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "OVERRIDE_UPDATE",
                    String.format("Updated override ID %d for company '%s'", updated.getId(), updated.getCompany().getName()),
                    null,
                    updated
            );
        }

        Long envId = updated.getEnvironment() != null ? updated.getEnvironment().getId() : null;
        cacheService.evict(updated.getCompany().getId(), updated.getFeatureFlag().getId(), envId);

        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public CompanyOverrideResponse revokeOverride(Long overrideId, Long actorId, String actorEmail) {
        FeatureFlagCompanyOverride override = overrideRepository.findById(overrideId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagCompanyOverride", "id", overrideId));

        if (override.getStatus() == CompanyOverrideStatus.REVOKED) {
            return mapToResponse(override);
        }

        String prevStatus = override.getStatus().name();
        String actor = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "SUPER_ADMIN";

        override.setStatus(CompanyOverrideStatus.REVOKED);
        override.setRevokedAt(clock.instant());
        override.setRevokedBy(actor);
        override.setUpdatedBy(actor);

        FeatureFlagCompanyOverride revoked = overrideRepository.save(override);

        recordHistory(revoked, "REVOKED", prevStatus, CompanyOverrideStatus.REVOKED.name(),
                revoked.getOverrideType().name(), revoked.getOverrideType().name(),
                "Override revoked by " + actor, actor, actorId);

        auditLogService.logAction(
                actorId,
                actor,
                revoked.getId(),
                revoked.getFeatureFlag().getFlagKey(),
                "COMPANY_OVERRIDE_REVOKED",
                String.format("Revoked override ID %d for company '%s'", revoked.getId(), revoked.getCompany().getName())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "COMPANY_OVERRIDE_REVOKED",
                    AuditResourceType.COMPANY_OVERRIDE,
                    revoked.getId().toString(),
                    revoked.getFeatureFlag().getFlagKey(),
                    revoked.getEnvironment() != null ? revoked.getEnvironment().getKey() : null,
                    revoked.getCompany().getId(),
                    actorId,
                    actor,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "OVERRIDE_REVOKE",
                    String.format("Revoked override ID %d for company '%s'", revoked.getId(), revoked.getCompany().getName()),
                    null,
                    revoked
            );
        }

        Long envId = revoked.getEnvironment() != null ? revoked.getEnvironment().getId() : null;
        cacheService.evict(revoked.getCompany().getId(), revoked.getFeatureFlag().getId(), envId);

        return mapToResponse(revoked);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyOverrideResponse getOverrideById(Long overrideId) {
        FeatureFlagCompanyOverride override = overrideRepository.findById(overrideId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagCompanyOverride", "id", overrideId));
        return mapToResponse(override);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CompanyOverrideResponse> getOverrides(
            Long companyId,
            Long featureFlagId,
            Long environmentId,
            CompanyOverrideType overrideType,
            CompanyOverrideStatus status,
            String search,
            Pageable pageable
    ) {
        Specification<FeatureFlagCompanyOverride> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (companyId != null) {
                predicates.add(cb.equal(root.get("company").get("id"), companyId));
            }
            if (featureFlagId != null) {
                predicates.add(cb.equal(root.get("featureFlag").get("id"), featureFlagId));
            }
            if (environmentId != null) {
                predicates.add(cb.equal(root.get("environment").get("id"), environmentId));
            }
            if (overrideType != null) {
                predicates.add(cb.equal(root.get("overrideType"), overrideType));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                Predicate compMatch = cb.like(cb.lower(root.get("company").get("name")), pattern);
                Predicate flagMatch = cb.like(cb.lower(root.get("featureFlag").get("flagKey")), pattern);
                Predicate reasonMatch = cb.like(cb.lower(root.get("reason")), pattern);
                predicates.add(cb.or(compMatch, flagMatch, reasonMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<FeatureFlagCompanyOverride> page = overrideRepository.findAll(spec, pageable);
        return PageResponse.of(page, this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyOverrideResponse> getOverridesForCompany(Long companyId) {
        companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));

        return overrideRepository.findByCompanyId(companyId).stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyOverrideStatsResponse getOverrideStats() {
        return CompanyOverrideStatsResponse.builder()
                .totalOverrides(overrideRepository.count())
                .activeOverrides(overrideRepository.countByStatus(CompanyOverrideStatus.ACTIVE))
                .scheduledOverrides(overrideRepository.countByStatus(CompanyOverrideStatus.SCHEDULED))
                .expiredOverrides(overrideRepository.countByStatus(CompanyOverrideStatus.EXPIRED))
                .revokedOverrides(overrideRepository.countByStatus(CompanyOverrideStatus.REVOKED))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyOverrideHistoryResponse> getOverrideHistory(Long overrideId) {
        overrideRepository.findById(overrideId)
                .orElseThrow(() -> new ResourceNotFoundException("FeatureFlagCompanyOverride", "id", overrideId));

        return historyRepository.findByOverrideIdOrderByCreatedAtDesc(overrideId).stream()
                .map(h -> CompanyOverrideHistoryResponse.builder()
                        .id(h.getId())
                        .overrideId(h.getOverride().getId())
                        .companyId(h.getCompanyId())
                        .featureFlagId(h.getFeatureFlagId())
                        .action(h.getAction())
                        .previousStatus(h.getPreviousStatus())
                        .newStatus(h.getNewStatus())
                        .previousType(h.getPreviousType())
                        .newType(h.getNewType())
                        .details(h.getDetails())
                        .actor(h.getActor())
                        .actorId(h.getActorId())
                        .createdAt(h.getCreatedAt())
                        .build())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FeatureFlagCompanyOverride> getApplicableActiveOverride(Long companyId, Long featureFlagId, Long environmentId) {
        if (companyId == null || featureFlagId == null) {
            return Optional.empty();
        }

        // Check cache first
        Optional<FeatureFlagCompanyOverride> cached = cacheService.get(companyId, featureFlagId, environmentId);
        if (cached != null) {
            return cached;
        }

        // Query database: order by environment.id desc nulls last (env-specific takes precedence over global)
        List<FeatureFlagCompanyOverride> list = overrideRepository.findApplicableOverrides(companyId, featureFlagId, environmentId);
        Instant now = clock.instant();

        Optional<FeatureFlagCompanyOverride> activeOverride = list.stream()
                .filter(o -> o.isCurrentlyEffective(now))
                .findFirst();

        // Store in cache
        cacheService.put(companyId, featureFlagId, environmentId, activeOverride);
        return activeOverride;
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyEffectiveFeatureResponse getEffectiveEvaluationForCompany(Long companyId, String featureKey) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));

        DiagnosticEvaluationRequest diagReq = DiagnosticEvaluationRequest.builder()
                .featureKey(featureKey)
                .companyId(companyId)
                .build();

        FeatureEvaluationResult eval = evaluationEngine.evaluateDiagnostic(diagReq);

        Optional<FeatureFlag> flagOpt = featureFlagRepository.findByFlagKey(featureKey);
        Long flagId = flagOpt.map(FeatureFlag::getId).orElse(null);
        Optional<FeatureFlagCompanyOverride> overrideOpt = (flagId != null)
                ? getApplicableActiveOverride(companyId, flagId, null)
                : Optional.empty();

        return CompanyEffectiveFeatureResponse.builder()
                .companyId(companyId)
                .companyName(company.getName())
                .featureKey(featureKey)
                .environmentKey(eval.getEnvironmentKey())
                .eligible(eval.isEnabled())
                .reasonCode(eval.getReasonCode())
                .reason(eval.getReason())
                .activeOverride(overrideOpt.map(this::mapToResponse).orElse(null))
                .evaluatedAt(eval.getEvaluatedAt() != null ? eval.getEvaluatedAt().atZone(java.time.ZoneOffset.UTC).toInstant() : Instant.now())
                .build();
    }

    @Override
    @Transactional
    public int processStatusTransitions() {
        Instant now = clock.instant();
        int transitioned = 0;

        // Auto-expire active overrides past expiration
        List<FeatureFlagCompanyOverride> expired = overrideRepository.findExpiredActiveOverrides(now);
        for (FeatureFlagCompanyOverride o : expired) {
            o.setStatus(CompanyOverrideStatus.EXPIRED);
            o.setUpdatedBy("SYSTEM_EXPIRATION");
            overrideRepository.save(o);
            recordHistory(o, "EXPIRED", CompanyOverrideStatus.ACTIVE.name(), CompanyOverrideStatus.EXPIRED.name(),
                    o.getOverrideType().name(), o.getOverrideType().name(), "Auto-expired at " + now, "SYSTEM_EXPIRATION", null);
            Long envId = o.getEnvironment() != null ? o.getEnvironment().getId() : null;
            cacheService.evict(o.getCompany().getId(), o.getFeatureFlag().getId(), envId);
            transitioned++;
        }

        // Auto-activate scheduled overrides reached startsAt
        List<FeatureFlagCompanyOverride> due = overrideRepository.findDueScheduledOverrides(now);
        for (FeatureFlagCompanyOverride o : due) {
            o.setStatus(CompanyOverrideStatus.ACTIVE);
            o.setUpdatedBy("SYSTEM_SCHEDULER");
            overrideRepository.save(o);
            recordHistory(o, "ACTIVATED", CompanyOverrideStatus.SCHEDULED.name(), CompanyOverrideStatus.ACTIVE.name(),
                    o.getOverrideType().name(), o.getOverrideType().name(), "Auto-activated at " + now, "SYSTEM_SCHEDULER", null);
            Long envId = o.getEnvironment() != null ? o.getEnvironment().getId() : null;
            cacheService.evict(o.getCompany().getId(), o.getFeatureFlag().getId(), envId);
            transitioned++;
        }

        return transitioned;
    }

    private void recordHistory(
            FeatureFlagCompanyOverride override,
            String action,
            String previousStatus,
            String newStatus,
            String previousType,
            String newType,
            String details,
            String actor,
            Long actorId
    ) {
        FeatureFlagCompanyOverrideHistory hist = FeatureFlagCompanyOverrideHistory.builder()
                .override(override)
                .companyId(override.getCompany().getId())
                .featureFlagId(override.getFeatureFlag().getId())
                .action(action)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .previousType(previousType)
                .newType(newType)
                .details(details)
                .actor(actor)
                .actorId(actorId)
                .build();
        historyRepository.save(hist);
    }

    private void validateStatusTransition(CompanyOverrideStatus current, CompanyOverrideStatus target) {
        if (current == target) {
            return;
        }
        if (current == CompanyOverrideStatus.DRAFT && (target == CompanyOverrideStatus.ACTIVE || target == CompanyOverrideStatus.SCHEDULED || target == CompanyOverrideStatus.REVOKED)) {
            return;
        }
        if (current == CompanyOverrideStatus.SCHEDULED && (target == CompanyOverrideStatus.ACTIVE || target == CompanyOverrideStatus.REVOKED)) {
            return;
        }
        if (current == CompanyOverrideStatus.ACTIVE && (target == CompanyOverrideStatus.EXPIRED || target == CompanyOverrideStatus.REVOKED)) {
            return;
        }
        throw new BadRequestException(String.format("Invalid status transition from '%s' to '%s'.", current, target));
    }

    private CompanyOverrideResponse mapToResponse(FeatureFlagCompanyOverride o) {
        Instant now = clock.instant();
        boolean effective = o.isCurrentlyEffective(now);

        return CompanyOverrideResponse.builder()
                .id(o.getId())
                .companyId(o.getCompany().getId())
                .companyName(o.getCompany().getName())
                .companyDomain(o.getCompany().getDomain())
                .featureFlagId(o.getFeatureFlag().getId())
                .featureFlagKey(o.getFeatureFlag().getFlagKey())
                .featureFlagName(o.getFeatureFlag().getName())
                .environmentId(o.getEnvironment() != null ? o.getEnvironment().getId() : null)
                .environmentKey(o.getEnvironment() != null ? o.getEnvironment().getKey() : null)
                .environmentName(o.getEnvironment() != null ? o.getEnvironment().getName() : null)
                .overrideType(o.getOverrideType())
                .rolloutPercentage(o.getRolloutPercentage())
                .status(o.getStatus())
                .startsAt(o.getStartsAt())
                .expiresAt(o.getExpiresAt())
                .reason(o.getReason())
                .version(o.getVersion())
                .createdBy(o.getCreatedBy())
                .updatedBy(o.getUpdatedBy())
                .createdAt(o.getCreatedAt())
                .updatedAt(o.getUpdatedAt())
                .revokedAt(o.getRevokedAt())
                .revokedBy(o.getRevokedBy())
                .active(effective)
                .build();
    }
}
