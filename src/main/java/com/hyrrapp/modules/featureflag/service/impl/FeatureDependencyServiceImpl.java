package com.hyrrapp.modules.featureflag.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.FeatureAuditService;
import com.hyrrapp.modules.featureflag.service.FeatureDependencyService;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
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

import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class FeatureDependencyServiceImpl implements FeatureDependencyService {

    private final FeatureFlagDependencyRepository dependencyRepository;
    private final FeatureFlagDependencyHistoryRepository historyRepository;
    private final FeatureFlagRepository featureFlagRepository;
    private final SuperAdminAuditLogService auditLogService;

    @Lazy
    private final FeatureEvaluationEngine evaluationEngine;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private FeatureAuditService featureAuditService;

    @Override
    @Transactional
    public FeatureDependencyResponse createDependency(CreateFeatureDependencyRequest request, Long actorId, String actorEmail) {
        if (request == null) {
            throw new BadRequestException("Request body must not be null");
        }

        Long depId = request.getDependentFlagId();
        Long reqId = request.getRequiredFlagId();

        if (depId == null || reqId == null) {
            throw new BadRequestException("Both dependentFlagId and requiredFlagId are required");
        }

        // RULE 2: No self-dependencies
        if (depId.equals(reqId)) {
            throw new BadRequestException("A feature cannot depend on itself");
        }

        // RULE 1: Valid feature references
        FeatureFlag dependent = featureFlagRepository.findById(depId)
                .orElseThrow(() -> new ResourceNotFoundException("Dependent feature flag not found with ID: " + depId));
        FeatureFlag required = featureFlagRepository.findById(reqId)
                .orElseThrow(() -> new ResourceNotFoundException("Required feature flag not found with ID: " + reqId));

        // RULE 5: Feature lifecycle
        if (dependent.getStatus() == FeatureFlagStatus.ARCHIVED) {
            throw new BadRequestException("Cannot create dependency for archived dependent feature: " + dependent.getFlagKey());
        }
        if (required.getStatus() == FeatureFlagStatus.ARCHIVED) {
            throw new BadRequestException("Cannot create dependency on archived required feature: " + required.getFlagKey());
        }

        // RULE 4: Prevent duplicates
        Optional<FeatureFlagDependency> existingOpt = dependencyRepository.findByDependentFlagIdAndRequiredFlagId(depId, reqId);
        if (existingOpt.isPresent()) {
            FeatureFlagDependency existing = existingOpt.get();
            if (existing.getStatus() == DependencyStatus.ACTIVE) {
                throw new BadRequestException(String.format("Active dependency already exists: %s requires %s",
                        dependent.getFlagKey(), required.getFlagKey()));
            } else {
                // Reactivate
                existing.setStatus(DependencyStatus.ACTIVE);
                existing.setDescription(request.getDescription());
                existing.setUpdatedBy(actorEmail);
                FeatureFlagDependency reactivated = dependencyRepository.save(existing);
                recordHistory(reactivated, "REACTIVATED", DependencyStatus.INACTIVE, DependencyStatus.ACTIVE, "Reactivated dependency", actorEmail, actorId);
                auditLogService.logAction(
                        actorId,
                        actorEmail,
                        reactivated.getId(),
                        dependent.getFlagKey(),
                        "FEATURE_DEPENDENCY_REACTIVATED",
                        String.format("Reactivated dependency: %s requires %s", dependent.getFlagKey(), required.getFlagKey())
                );
                return mapToResponse(reactivated);
            }
        }

        // RULE 3: Detect circular dependencies before saving
        DependencyValidationResult cycleCheck = detectCycle(depId, reqId);
        if (!cycleCheck.isValid()) {
            throw new BadRequestException("Circular dependency detected: " + cycleCheck.getMessage());
        }

        FeatureFlagDependency dependency = FeatureFlagDependency.builder()
                .dependentFlag(dependent)
                .requiredFlag(required)
                .status(DependencyStatus.ACTIVE)
                .description(request.getDescription())
                .createdBy(actorEmail)
                .createdById(actorId)
                .updatedBy(actorEmail)
                .build();

        FeatureFlagDependency saved = dependencyRepository.save(dependency);

        recordHistory(saved, "CREATED", null, DependencyStatus.ACTIVE, request.getDescription(), actorEmail, actorId);
        auditLogService.logAction(
                actorId,
                actorEmail,
                saved.getId(),
                dependent.getFlagKey(),
                "FEATURE_DEPENDENCY_CREATED",
                String.format("Created dependency: %s requires %s", dependent.getFlagKey(), required.getFlagKey())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "DEPENDENCY_CREATED",
                    AuditResourceType.DEPENDENCY,
                    saved.getId().toString(),
                    dependent.getFlagKey(),
                    null,
                    null,
                    actorId,
                    actorEmail,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "DEPENDENCY_CREATE",
                    String.format("Created dependency: %s requires %s", dependent.getFlagKey(), required.getFlagKey()),
                    null,
                    saved
            );
        }

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public FeatureDependencyResponse updateDependency(Long dependencyId, UpdateFeatureDependencyRequest request, Long actorId, String actorEmail) {
        FeatureFlagDependency dependency = dependencyRepository.findById(dependencyId)
                .orElseThrow(() -> new ResourceNotFoundException("Feature dependency not found with ID: " + dependencyId));

        DependencyStatus oldStatus = dependency.getStatus();
        DependencyStatus newStatus = (request.getStatus() != null) ? request.getStatus() : oldStatus;

        // If reactivating, verify no cycle
        if (oldStatus == DependencyStatus.INACTIVE && newStatus == DependencyStatus.ACTIVE) {
            DependencyValidationResult cycleCheck = detectCycle(dependency.getDependentFlag().getId(), dependency.getRequiredFlag().getId());
            if (!cycleCheck.isValid()) {
                throw new BadRequestException("Cannot reactivate dependency due to circular reference: " + cycleCheck.getMessage());
            }
        }

        dependency.setStatus(newStatus);
        if (request.getDescription() != null) {
            dependency.setDescription(request.getDescription());
        }
        dependency.setUpdatedBy(actorEmail);

        FeatureFlagDependency saved = dependencyRepository.save(dependency);

        recordHistory(saved, "UPDATED", oldStatus, newStatus, request.getDescription(), actorEmail, actorId);
        auditLogService.logAction(
                actorId,
                actorEmail,
                saved.getId(),
                saved.getDependentFlag().getFlagKey(),
                "FEATURE_DEPENDENCY_UPDATED",
                String.format("Updated dependency: %s requires %s (Status: %s)",
                        saved.getDependentFlag().getFlagKey(), saved.getRequiredFlag().getFlagKey(), newStatus)
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.CONFIGURATION,
                    "DEPENDENCY_UPDATED",
                    AuditResourceType.DEPENDENCY,
                    saved.getId().toString(),
                    saved.getDependentFlag().getFlagKey(),
                    null,
                    null,
                    actorId,
                    actorEmail,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "DEPENDENCY_UPDATE",
                    String.format("Updated dependency: %s requires %s (Status: %s)",
                            saved.getDependentFlag().getFlagKey(), saved.getRequiredFlag().getFlagKey(), newStatus),
                    null,
                    saved
            );
        }

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public FeatureDependencyResponse deactivateDependency(Long dependencyId, Long actorId, String actorEmail) {
        FeatureFlagDependency dependency = dependencyRepository.findById(dependencyId)
                .orElseThrow(() -> new ResourceNotFoundException("Feature dependency not found with ID: " + dependencyId));

        DependencyStatus oldStatus = dependency.getStatus();
        dependency.setStatus(DependencyStatus.INACTIVE);
        dependency.setUpdatedBy(actorEmail);

        FeatureFlagDependency saved = dependencyRepository.save(dependency);

        recordHistory(saved, "DEACTIVATED", oldStatus, DependencyStatus.INACTIVE, "Deactivated by administrator", actorEmail, actorId);
        auditLogService.logAction(
                actorId,
                actorEmail,
                saved.getId(),
                saved.getDependentFlag().getFlagKey(),
                "FEATURE_DEPENDENCY_DEACTIVATED",
                String.format("Deactivated dependency: %s requires %s",
                        saved.getDependentFlag().getFlagKey(), saved.getRequiredFlag().getFlagKey())
        );

        if (featureAuditService != null) {
            featureAuditService.recordEvent(
                    AuditCategory.LIFECYCLE,
                    "DEPENDENCY_DEACTIVATED",
                    AuditResourceType.DEPENDENCY,
                    saved.getId().toString(),
                    saved.getDependentFlag().getFlagKey(),
                    null,
                    null,
                    actorId,
                    actorEmail,
                    "SUPER_ADMIN",
                    AuditOutcome.SUCCESS,
                    "DEPENDENCY_DEACTIVATE",
                    String.format("Deactivated dependency: %s requires %s",
                            saved.getDependentFlag().getFlagKey(), saved.getRequiredFlag().getFlagKey()),
                    null,
                    saved
            );
        }

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public void deleteDependency(Long dependencyId, Long actorId, String actorEmail) {
        FeatureFlagDependency dependency = dependencyRepository.findById(dependencyId)
                .orElseThrow(() -> new ResourceNotFoundException("Feature dependency not found with ID: " + dependencyId));

        recordHistory(dependency, "DELETED", dependency.getStatus(), null, "Hard-deleted by administrator", actorEmail, actorId);
        auditLogService.logAction(
                actorId,
                actorEmail,
                dependencyId,
                dependency.getDependentFlag().getFlagKey(),
                "FEATURE_DEPENDENCY_DELETED",
                String.format("Deleted dependency ID %d: %s requires %s",
                        dependencyId, dependency.getDependentFlag().getFlagKey(), dependency.getRequiredFlag().getFlagKey())
        );

        dependencyRepository.delete(dependency);
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureDependencyResponse getDependencyById(Long dependencyId) {
        return dependencyRepository.findById(dependencyId)
                .map(this::mapToResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Feature dependency not found with ID: " + dependencyId));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FeatureDependencyResponse> getDependencies(
            Long dependentFlagId,
            Long requiredFlagId,
            DependencyStatus status,
            String search,
            Pageable pageable
    ) {
        Specification<FeatureFlagDependency> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (dependentFlagId != null) {
                predicates.add(cb.equal(root.get("dependentFlag").get("id"), dependentFlagId));
            }
            if (requiredFlagId != null) {
                predicates.add(cb.equal(root.get("requiredFlag").get("id"), requiredFlagId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (search != null && !search.isBlank()) {
                String term = "%" + search.trim().toLowerCase() + "%";
                Predicate depKey = cb.like(cb.lower(root.get("dependentFlag").get("flagKey")), term);
                Predicate depName = cb.like(cb.lower(root.get("dependentFlag").get("name")), term);
                Predicate reqKey = cb.like(cb.lower(root.get("requiredFlag").get("flagKey")), term);
                Predicate reqName = cb.like(cb.lower(root.get("requiredFlag").get("name")), term);
                Predicate desc = cb.like(cb.lower(root.get("description")), term);
                predicates.add(cb.or(depKey, depName, reqKey, reqName, desc));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<FeatureFlagDependency> page = dependencyRepository.findAll(spec, pageable);
        List<FeatureDependencyResponse> dtos = page.getContent().stream().map(this::mapToResponse).toList();

        return PageResponse.<FeatureDependencyResponse>builder()
                .content(dtos)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeatureDependencyResponse> getDependenciesForFeature(Long featureFlagId) {
        return dependencyRepository.findByDependentFlagId(featureFlagId).stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeatureDependencyResponse> getDependentsForFeature(Long featureFlagId) {
        return dependencyRepository.findByRequiredFlagId(featureFlagId).stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DependencyValidationResult validateDependency(Long dependentFlagId, Long requiredFlagId) {
        if (dependentFlagId == null || requiredFlagId == null) {
            return DependencyValidationResult.builder()
                    .valid(false)
                    .message("Both dependent and required feature flag IDs are required")
                    .build();
        }

        if (dependentFlagId.equals(requiredFlagId)) {
            return DependencyValidationResult.builder()
                    .valid(false)
                    .message("Self-dependencies are forbidden: a feature cannot depend on itself")
                    .build();
        }

        Optional<FeatureFlag> depOpt = featureFlagRepository.findById(dependentFlagId);
        Optional<FeatureFlag> reqOpt = featureFlagRepository.findById(requiredFlagId);

        if (depOpt.isEmpty()) {
            return DependencyValidationResult.builder()
                    .valid(false)
                    .message("Dependent feature flag not found with ID: " + dependentFlagId)
                    .build();
        }
        if (reqOpt.isEmpty()) {
            return DependencyValidationResult.builder()
                    .valid(false)
                    .message("Required feature flag not found with ID: " + requiredFlagId)
                    .build();
        }

        FeatureFlag dep = depOpt.get();
        FeatureFlag req = reqOpt.get();

        if (dep.getStatus() == FeatureFlagStatus.ARCHIVED) {
            return DependencyValidationResult.builder()
                    .valid(false)
                    .message("Dependent feature '" + dep.getFlagKey() + "' is archived")
                    .build();
        }
        if (req.getStatus() == FeatureFlagStatus.ARCHIVED) {
            return DependencyValidationResult.builder()
                    .valid(false)
                    .message("Required feature '" + req.getFlagKey() + "' is archived")
                    .build();
        }

        // Check duplicates
        Optional<FeatureFlagDependency> existing = dependencyRepository.findByDependentFlagIdAndRequiredFlagId(dependentFlagId, requiredFlagId);
        if (existing.isPresent() && existing.get().getStatus() == DependencyStatus.ACTIVE) {
            return DependencyValidationResult.builder()
                    .valid(false)
                    .message(String.format("Active dependency already exists: %s -> %s", dep.getFlagKey(), req.getFlagKey()))
                    .build();
        }

        // Detect cycle
        return detectCycle(dependentFlagId, requiredFlagId);
    }

    @Override
    @Transactional(readOnly = true)
    public FeatureDependencyStatsResponse getDependencyStats() {
        long total = dependencyRepository.count();
        long active = dependencyRepository.countByStatus(DependencyStatus.ACTIVE);
        long inactive = dependencyRepository.countByStatus(DependencyStatus.INACTIVE);
        long distinct = dependencyRepository.countDistinctFeaturesWithDependencies();

        return FeatureDependencyStatsResponse.builder()
                .totalDependencies(total)
                .activeDependencies(active)
                .inactiveDependencies(inactive)
                .featuresWithDependencies(distinct)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeatureDependencyHistoryResponse> getDependencyHistory(Long dependencyId) {
        return historyRepository.findByDependencyIdOrderByCreatedAtDesc(dependencyId).stream()
                .map(this::mapHistoryToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DependencyEvaluationPreviewResponse previewDependencyEvaluation(Long featureFlagId) {
        FeatureFlag flag = featureFlagRepository.findById(featureFlagId)
                .orElseThrow(() -> new ResourceNotFoundException("Feature flag not found with ID: " + featureFlagId));

        FeatureEvaluationResult eval = evaluationEngine.evaluate(flag.getFlagKey(), null);

        List<FeatureFlagDependency> activeDeps = dependencyRepository.findByDependentFlagIdAndStatus(featureFlagId, DependencyStatus.ACTIVE);
        List<DependencyEvaluationPreviewResponse.RequiredDependencyStatus> reqStatuses = new ArrayList<>();

        for (FeatureFlagDependency dep : activeDeps) {
            FeatureFlag req = dep.getRequiredFlag();
            FeatureEvaluationResult reqEval = evaluationEngine.evaluate(req.getFlagKey(), null);
            reqStatuses.add(DependencyEvaluationPreviewResponse.RequiredDependencyStatus.builder()
                    .featureId(req.getId())
                    .featureKey(req.getFlagKey())
                    .featureName(req.getName())
                    .eligible(reqEval.isEnabled())
                    .reasonCode(reqEval.getReasonCode())
                    .reason(reqEval.getReason())
                    .build());
        }

        return DependencyEvaluationPreviewResponse.builder()
                .featureKey(flag.getFlagKey())
                .featureName(flag.getName())
                .eligible(eval.isEnabled())
                .reasonCode(eval.getReasonCode())
                .reason(eval.getReason())
                .requiredDependencies(reqStatuses)
                .evaluatedAt(Instant.now())
                .build();
    }

    /**
     * Cycle detection via BFS/DFS on directed dependency graph.
     * Checks if adding an edge (depId -> reqId) would create a cycle.
     * A cycle exists if reqId can reach depId through existing active dependencies.
     */
    private DependencyValidationResult detectCycle(Long depId, Long reqId) {
        // Find if reqId reaches depId via existing dependencies (i.e. reqId -> ... -> depId)
        // If reqId depends on depId directly or indirectly, adding depId -> reqId creates a cycle.
        Queue<Long> queue = new LinkedList<>();
        Set<Long> visited = new HashSet<>();
        Map<Long, Long> parentMap = new HashMap<>();

        queue.add(reqId);
        visited.add(reqId);

        boolean cycleFound = false;

        while (!queue.isEmpty()) {
            Long current = queue.poll();
            if (current.equals(depId)) {
                cycleFound = true;
                break;
            }

            List<FeatureFlagDependency> outgoing = dependencyRepository.findByDependentFlagIdAndStatus(current, DependencyStatus.ACTIVE);
            for (FeatureFlagDependency edge : outgoing) {
                Long next = edge.getRequiredFlag().getId();
                if (!visited.contains(next)) {
                    visited.add(next);
                    parentMap.put(next, current);
                    queue.add(next);
                }
            }
        }

        if (cycleFound) {
            List<Long> pathIds = new ArrayList<>();
            Set<Long> visitedInPath = new HashSet<>();
            Long curr = depId;
            int maxHops = 50;
            while (curr != null && visitedInPath.add(curr) && maxHops-- > 0) {
                pathIds.add(0, curr);
                curr = parentMap.get(curr);
            }
            pathIds.add(depId);

            Map<Long, String> flagKeyMap = featureFlagRepository.findAllById(new HashSet<>(pathIds))
                    .stream()
                    .collect(java.util.stream.Collectors.toMap(FeatureFlag::getId, FeatureFlag::getFlagKey, (a, b) -> a));

            List<String> cyclePath = pathIds.stream()
                    .map(id -> flagKeyMap.getOrDefault(id, "ID:" + id))
                    .toList();

            String cycleStr = String.join(" -> ", cyclePath);
            return DependencyValidationResult.builder()
                    .valid(false)
                    .message(String.format("Adding this dependency would cause a cycle: %s", cycleStr))
                    .detectedCycle(cyclePath)
                    .build();
        }

        return DependencyValidationResult.builder()
                .valid(true)
                .message("Dependency configuration is valid and free of cycles.")
                .build();
    }

    private void recordHistory(FeatureFlagDependency dep, String action, DependencyStatus prevStatus, DependencyStatus newStatus, String details, String actor, Long actorId) {
        try {
            FeatureFlagDependencyHistory history = FeatureFlagDependencyHistory.builder()
                    .dependencyId(dep.getId())
                    .dependentFlagId(dep.getDependentFlag().getId())
                    .requiredFlagId(dep.getRequiredFlag().getId())
                    .action(action)
                    .previousStatus(prevStatus)
                    .newStatus(newStatus)
                    .details(details)
                    .actor(actor != null ? actor : "SYSTEM")
                    .actorId(actorId)
                    .build();
            historyRepository.save(history);
        } catch (Exception e) {
            log.error("Failed to record dependency history: {}", e.getMessage(), e);
        }
    }

    private FeatureDependencyResponse mapToResponse(FeatureFlagDependency d) {
        return FeatureDependencyResponse.builder()
                .id(d.getId())
                .dependentFlagId(d.getDependentFlag().getId())
                .dependentFlagKey(d.getDependentFlag().getFlagKey())
                .dependentFlagName(d.getDependentFlag().getName())
                .requiredFlagId(d.getRequiredFlag().getId())
                .requiredFlagKey(d.getRequiredFlag().getFlagKey())
                .requiredFlagName(d.getRequiredFlag().getName())
                .status(d.getStatus())
                .description(d.getDescription())
                .version(d.getVersion())
                .createdBy(d.getCreatedBy())
                .updatedBy(d.getUpdatedBy())
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .build();
    }

    private FeatureDependencyHistoryResponse mapHistoryToResponse(FeatureFlagDependencyHistory h) {
        return FeatureDependencyHistoryResponse.builder()
                .id(h.getId())
                .dependencyId(h.getDependencyId())
                .dependentFlagId(h.getDependentFlagId())
                .requiredFlagId(h.getRequiredFlagId())
                .action(h.getAction())
                .previousStatus(h.getPreviousStatus())
                .newStatus(h.getNewStatus())
                .details(h.getDetails())
                .actor(h.getActor())
                .actorId(h.getActorId())
                .createdAt(h.getCreatedAt())
                .build();
    }
}
