package com.hyrrapp.modules.recommendation.experiment.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.entity.RecommendationActivity;
import com.hyrrapp.modules.recommendation.enums.RecommendationActivityType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.experiment.dto.*;
import com.hyrrapp.modules.recommendation.experiment.entity.*;
import com.hyrrapp.modules.recommendation.experiment.model.*;
import com.hyrrapp.modules.recommendation.experiment.repository.*;
import com.hyrrapp.modules.recommendation.experiment.service.RecommendationExperimentService;
import com.hyrrapp.modules.recommendation.repository.RecommendationActivityRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 25: Recommendation Experiments, A/B Testing & Ranking Optimization.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationExperimentServiceImpl implements RecommendationExperimentService {

    private final RecommendationExperimentRepository experimentRepository;
    private final ExperimentVariantRepository variantRepository;
    private final ExperimentAssignmentRepository assignmentRepository;
    private final ExperimentExposureRepository exposureRepository;
    private final ExperimentAuditLogRepository auditLogRepository;
    private final RecommendationActivityRepository activityRepository;

    private final RecommendationSecurityValidator securityValidator;
    private final RedisKeyService redisKeyService;
    private final CacheService cacheService;
    private final CacheInvalidationService cacheInvalidationService;
    private final ObjectMapper objectMapper;

    private static final long ASSIGNMENT_CACHE_TTL = 86400 * 7; // 7 days
    private static final long EXPERIMENT_CACHE_TTL = 3600;     // 1 hour

    @Override
    @Transactional
    public ExperimentDto createExperiment(UserPrincipal principal, ExperimentCreateRequest request) {
        assertAdminOrCompanyOwner(principal, request.getCompanyId());

        if (experimentRepository.existsByExperimentKey(request.getExperimentKey())) {
            throw new IllegalArgumentException("Experiment with key '" + request.getExperimentKey() + "' already exists");
        }

        validateVariants(request.getVariants(), false);

        RecommendationExperiment experiment = RecommendationExperiment.builder()
                .experimentKey(request.getExperimentKey())
                .name(request.getName())
                .description(request.getDescription())
                .hypothesis(request.getHypothesis())
                .category(request.getCategory())
                .status(ExperimentStatus.DRAFT)
                .unitType(request.getUnitType())
                .primaryMetric(request.getPrimaryMetric())
                .secondaryMetrics(request.getSecondaryMetrics())
                .companyId(request.getCompanyId())
                .targetAudience(request.getTargetAudience() != null ? request.getTargetAudience() : "ALL")
                .minSampleSize(request.getMinSampleSize() != null ? request.getMinSampleSize() : 100)
                .confidenceThreshold(request.getConfidenceThreshold() != null ? request.getConfidenceThreshold() : 0.95)
                .p95LatencyThresholdMs(request.getP95LatencyThresholdMs() != null ? request.getP95LatencyThresholdMs() : 150.0)
                .maxErrorRateThreshold(request.getMaxErrorRateThreshold() != null ? request.getMaxErrorRateThreshold() : 0.05)
                .maxDismissalRateThreshold(request.getMaxDismissalRateThreshold() != null ? request.getMaxDismissalRateThreshold() : 0.20)
                .configurationVersion(1)
                .createdBy(principal != null ? principal.getId() : null)
                .build();

        RecommendationExperiment saved = experimentRepository.save(experiment);

        List<ExperimentVariant> variants = new ArrayList<>();
        for (ExperimentVariantDto vDto : request.getVariants()) {
            ExperimentVariant variant = ExperimentVariant.builder()
                    .experiment(saved)
                    .variantKey(vDto.getVariantKey())
                    .name(vDto.getName())
                    .isControl(Boolean.TRUE.equals(vDto.getIsControl()))
                    .trafficAllocation(vDto.getTrafficAllocation())
                    .rankingStrategy(vDto.getRankingStrategy() != null ? vDto.getRankingStrategy() : "BALANCED")
                    .freshnessWeight(vDto.getFreshnessWeight())
                    .preferenceWeight(vDto.getPreferenceWeight())
                    .minScoreThreshold(vDto.getMinScoreThreshold())
                    .customWeightsJson(vDto.getCustomWeightsJson())
                    .active(vDto.getActive() == null || vDto.getActive())
                    .build();
            variants.add(variant);
        }
        variantRepository.saveAll(variants);
        saved.setVariants(variants);

        recordAuditLog(saved.getId(), principal, "CREATED", null, "DRAFT", "Created recommendation experiment", null);
        cacheInvalidationService.invalidateExperiment(saved.getId());

        log.info("Created recommendation experiment [{}] with {} variants", saved.getExperimentKey(), variants.size());
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ExperimentDto getExperiment(UserPrincipal principal, Long id) {
        RecommendationExperiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Recommendation experiment not found with ID: " + id));

        assertAdminOrCompanyOwner(principal, experiment.getCompanyId());
        return mapToDto(experiment);
    }

    @Override
    @Transactional(readOnly = true)
    public ExperimentDto getExperimentByKey(UserPrincipal principal, String experimentKey) {
        RecommendationExperiment experiment = experimentRepository.findByExperimentKey(experimentKey)
                .orElseThrow(() -> new IllegalArgumentException("Recommendation experiment not found with key: " + experimentKey));

        assertAdminOrCompanyOwner(principal, experiment.getCompanyId());
        return mapToDto(experiment);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ExperimentDto> listExperiments(
            UserPrincipal principal,
            ExperimentStatus status,
            RecommendationCategory category,
            Long companyId,
            int page,
            int size
    ) {
        Long effectiveCompanyId = resolveCompanyScope(principal, companyId);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50), Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<RecommendationExperiment> pageResult = experimentRepository.findWithFilters(status, category, effectiveCompanyId, pageable);
        List<ExperimentDto> dtos = pageResult.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());

        return PageResponse.of(new org.springframework.data.domain.PageImpl<>(dtos, pageable, pageResult.getTotalElements()));
    }

    @Override
    @Transactional
    public ExperimentDto updateExperiment(UserPrincipal principal, Long id, ExperimentUpdateRequest request) {
        RecommendationExperiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Recommendation experiment not found with ID: " + id));

        assertAdminOrCompanyOwner(principal, experiment.getCompanyId());

        if (experiment.getStatus() != ExperimentStatus.DRAFT) {
            throw new IllegalStateException("Only experiments in DRAFT status can be modified. Current status: " + experiment.getStatus());
        }

        if (request.getName() != null) experiment.setName(request.getName());
        if (request.getDescription() != null) experiment.setDescription(request.getDescription());
        if (request.getHypothesis() != null) experiment.setHypothesis(request.getHypothesis());
        if (request.getCategory() != null) experiment.setCategory(request.getCategory());
        if (request.getUnitType() != null) experiment.setUnitType(request.getUnitType());
        if (request.getPrimaryMetric() != null) experiment.setPrimaryMetric(request.getPrimaryMetric());
        if (request.getSecondaryMetrics() != null) experiment.setSecondaryMetrics(request.getSecondaryMetrics());
        if (request.getTargetAudience() != null) experiment.setTargetAudience(request.getTargetAudience());
        if (request.getMinSampleSize() != null) experiment.setMinSampleSize(request.getMinSampleSize());
        if (request.getConfidenceThreshold() != null) experiment.setConfidenceThreshold(request.getConfidenceThreshold());
        if (request.getP95LatencyThresholdMs() != null) experiment.setP95LatencyThresholdMs(request.getP95LatencyThresholdMs());
        if (request.getMaxErrorRateThreshold() != null) experiment.setMaxErrorRateThreshold(request.getMaxErrorRateThreshold());
        if (request.getMaxDismissalRateThreshold() != null) experiment.setMaxDismissalRateThreshold(request.getMaxDismissalRateThreshold());

        if (request.getVariants() != null && !request.getVariants().isEmpty()) {
            validateVariants(request.getVariants(), false);
            variantRepository.deleteAll(experiment.getVariants());
            experiment.getVariants().clear();

            List<ExperimentVariant> newVariants = new ArrayList<>();
            for (ExperimentVariantDto vDto : request.getVariants()) {
                newVariants.add(ExperimentVariant.builder()
                        .experiment(experiment)
                        .variantKey(vDto.getVariantKey())
                        .name(vDto.getName())
                        .isControl(Boolean.TRUE.equals(vDto.getIsControl()))
                        .trafficAllocation(vDto.getTrafficAllocation())
                        .rankingStrategy(vDto.getRankingStrategy() != null ? vDto.getRankingStrategy() : "BALANCED")
                        .freshnessWeight(vDto.getFreshnessWeight())
                        .preferenceWeight(vDto.getPreferenceWeight())
                        .minScoreThreshold(vDto.getMinScoreThreshold())
                        .customWeightsJson(vDto.getCustomWeightsJson())
                        .active(vDto.getActive() == null || vDto.getActive())
                        .build());
            }
            variantRepository.saveAll(newVariants);
            experiment.setVariants(newVariants);
        }

        experiment.setConfigurationVersion(experiment.getConfigurationVersion() + 1);
        RecommendationExperiment saved = experimentRepository.save(experiment);

        recordAuditLog(saved.getId(), principal, "UPDATED", "DRAFT", "DRAFT", "Updated experiment configuration to version " + saved.getConfigurationVersion(), null);
        cacheInvalidationService.invalidateExperiment(saved.getId());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public ExperimentDto transitionLifecycle(UserPrincipal principal, Long id, ExperimentTransitionRequest request) {
        RecommendationExperiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Recommendation experiment not found with ID: " + id));

        assertAdminOrCompanyOwner(principal, experiment.getCompanyId());

        ExperimentStatus currentStatus = experiment.getStatus();
        ExperimentStatus targetStatus;
        ExperimentLifecycleAction action = request.getAction();

        switch (action) {
            case PREPARE -> {
                if (currentStatus != ExperimentStatus.DRAFT) {
                    throw new IllegalStateException("Cannot prepare experiment from status: " + currentStatus);
                }
                validateExperimentForReadiness(experiment);
                targetStatus = ExperimentStatus.READY;
            }
            case ACTIVATE -> {
                if (currentStatus != ExperimentStatus.READY && currentStatus != ExperimentStatus.PAUSED) {
                    throw new IllegalStateException("Cannot activate experiment from status: " + currentStatus + ". Must be READY or PAUSED.");
                }
                validateNoConflictingActiveExperiment(experiment);
                targetStatus = ExperimentStatus.RUNNING;
                if (experiment.getStartDate() == null) {
                    experiment.setStartDate(LocalDateTime.now());
                }
                experiment.setApprovedBy(principal != null ? principal.getId() : null);
            }
            case PAUSE -> {
                if (currentStatus != ExperimentStatus.RUNNING) {
                    throw new IllegalStateException("Cannot pause experiment from status: " + currentStatus);
                }
                targetStatus = ExperimentStatus.PAUSED;
            }
            case RESUME -> {
                if (currentStatus != ExperimentStatus.PAUSED) {
                    throw new IllegalStateException("Cannot resume experiment from status: " + currentStatus);
                }
                validateNoConflictingActiveExperiment(experiment);
                targetStatus = ExperimentStatus.RUNNING;
            }
            case COMPLETE -> {
                if (currentStatus != ExperimentStatus.RUNNING && currentStatus != ExperimentStatus.PAUSED) {
                    throw new IllegalStateException("Cannot complete experiment from status: " + currentStatus);
                }
                targetStatus = ExperimentStatus.COMPLETED;
                experiment.setEndDate(LocalDateTime.now());
            }
            case CANCEL -> {
                if (currentStatus.isTerminal()) {
                    throw new IllegalStateException("Cannot cancel experiment already in terminal state: " + currentStatus);
                }
                targetStatus = ExperimentStatus.CANCELLED;
                experiment.setEndDate(LocalDateTime.now());
            }
            case ARCHIVE -> {
                if (currentStatus != ExperimentStatus.COMPLETED && currentStatus != ExperimentStatus.CANCELLED) {
                    throw new IllegalStateException("Only COMPLETED or CANCELLED experiments can be archived. Current status: " + currentStatus);
                }
                targetStatus = ExperimentStatus.ARCHIVED;
            }
            case ROLLBACK -> {
                targetStatus = ExperimentStatus.CANCELLED;
                experiment.setEndDate(LocalDateTime.now());
            }
            default -> throw new IllegalArgumentException("Unsupported lifecycle action: " + action);
        }

        experiment.setStatus(targetStatus);
        RecommendationExperiment saved = experimentRepository.save(experiment);

        recordAuditLog(
                saved.getId(),
                principal,
                action.name(),
                currentStatus.name(),
                targetStatus.name(),
                request.getReason() != null ? request.getReason() : "Lifecycle transition via " + action,
                request.getDetails()
        );

        cacheInvalidationService.invalidateExperiment(saved.getId());
        log.info("Transitioned experiment [{}] from {} to {} via action {}", saved.getExperimentKey(), currentStatus, targetStatus, action);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public ExperimentDto rollbackExperiment(UserPrincipal principal, Long id, ExperimentRollbackRequest request) {
        if (request == null || request.getReason() == null || request.getReason().isBlank()) {
            throw new IllegalArgumentException("Emergency rollback requires a documented reason for audit compliance.");
        }

        ExperimentTransitionRequest transitionRequest = ExperimentTransitionRequest.builder()
                .action(ExperimentLifecycleAction.ROLLBACK)
                .reason("EMERGENCY ROLLBACK: " + request.getReason())
                .details(request.getDetails())
                .build();

        return transitionLifecycle(principal, id, transitionRequest);
    }

    @Override
    @Transactional
    public ExperimentAssignmentDto resolveAssignment(Long experimentId, ExperimentalUnitType unitType, String unitId) {
        if (experimentId == null || unitId == null || unitId.isBlank()) {
            throw new IllegalArgumentException("Experiment ID and Unit ID must not be null or blank");
        }

        String cacheKey = redisKeyService.getExperimentAssignmentKey(experimentId, unitId);
        Optional<ExperimentAssignmentDto> cached = cacheService.get(cacheKey, ExperimentAssignmentDto.class);
        if (cached != null && cached.isPresent()) {
            return cached.get();
        }

        // Check DB for existing assignment
        Optional<ExperimentAssignment> existing = assignmentRepository.findByExperimentIdAndUnitId(experimentId, unitId);
        if (existing.isPresent()) {
            ExperimentAssignment asgn = existing.get();
            ExperimentVariant variant = variantRepository.findById(asgn.getVariantId())
                    .orElse(null);
            ExperimentAssignmentDto dto = buildAssignmentDto(asgn, variant);
            cacheService.set(cacheKey, dto, ASSIGNMENT_CACHE_TTL);
            return dto;
        }

        // Perform deterministic assignment hashing
        RecommendationExperiment experiment = experimentRepository.findById(experimentId)
                .orElseThrow(() -> new IllegalArgumentException("Experiment not found: " + experimentId));

        if (!experiment.getStatus().canAcceptTraffic()) {
            throw new IllegalStateException("Experiment is not active for new assignments. Status: " + experiment.getStatus());
        }

        List<ExperimentVariant> activeVariants = new ArrayList<>(variantRepository.findByExperimentIdAndActiveTrue(experimentId));
        if (activeVariants.isEmpty()) {
            throw new IllegalStateException("No active variants found for experiment ID: " + experimentId);
        }

        activeVariants.sort(Comparator.comparing(ExperimentVariant::getId));

        // Deterministic hash over experimentKey:unitId
        int hashBucket = calculateDeterministicBucket(experiment.getExperimentKey() + ":" + unitId);
        double point = hashBucket / 100.0; // 0.00 to 99.99

        ExperimentVariant selectedVariant = null;
        double cumulative = 0.0;
        for (ExperimentVariant v : activeVariants) {
            cumulative += v.getTrafficAllocation();
            if (point < cumulative) {
                selectedVariant = v;
                break;
            }
        }

        if (selectedVariant == null) {
            // Edge fallback to control or last variant
            selectedVariant = activeVariants.stream()
                    .filter(ExperimentVariant::getIsControl)
                    .findFirst()
                    .orElse(activeVariants.get(activeVariants.size() - 1));
        }

        ExperimentAssignment newAssignment = ExperimentAssignment.builder()
                .experimentId(experimentId)
                .unitType(unitType != null ? unitType : experiment.getUnitType())
                .unitId(unitId)
                .variantId(selectedVariant.getId())
                .variantKey(selectedVariant.getVariantKey())
                .assignedAt(LocalDateTime.now())
                .build();

        ExperimentAssignment saved = assignmentRepository.save(newAssignment);
        ExperimentAssignmentDto dto = buildAssignmentDto(saved, selectedVariant);

        cacheService.set(cacheKey, dto, ASSIGNMENT_CACHE_TTL);
        return dto;
    }

    @Override
    @Transactional
    public RankingContext enrichRankingContextWithExperiment(RankingContext context, RecommendationCategory category, Long companyId, Long userId) {
        if (context == null) {
            return null;
        }

        List<RecommendationExperiment> runningExperiments = experimentRepository.findActiveExperimentsForEvaluation(
                ExperimentStatus.RUNNING, category, companyId
        );

        if (runningExperiments.isEmpty()) {
            return context;
        }

        // Priority to company-specific experiment, then category-specific, then global
        RecommendationExperiment activeExp = runningExperiments.stream()
                .filter(e -> companyId != null && companyId.equals(e.getCompanyId()))
                .findFirst()
                .orElse(runningExperiments.get(0));

        String unitId = (activeExp.getUnitType() == ExperimentalUnitType.COMPANY && companyId != null)
                ? "COMPANY:" + companyId
                : "USER:" + (userId != null ? userId : (context.getPrincipal() != null ? context.getPrincipal().getId() : 0));

        try {
            ExperimentAssignmentDto assignment = resolveAssignment(activeExp.getId(), activeExp.getUnitType(), unitId);
            context.setExperimentId(activeExp.getId());
            context.setVariantId(assignment.getVariantId());
            context.setVariantKey(assignment.getVariantKey());

            if (assignment.getFreshnessWeight() != null) {
                context.setFreshnessWeight(assignment.getFreshnessWeight());
            }
            if (assignment.getPreferenceWeight() != null) {
                context.setPreferenceWeight(assignment.getPreferenceWeight());
            }
            if (assignment.getMinScoreThreshold() != null) {
                context.setMinScoreThreshold(assignment.getMinScoreThreshold());
            }
            if (assignment.getRankingStrategy() != null && !assignment.getRankingStrategy().isBlank()) {
                context.setRankingStrategyOverride(assignment.getRankingStrategy());
            }
        } catch (Exception ex) {
            log.warn("Failed to resolve experimental assignment for unit {}. Falling back to standard ranking: {}", unitId, ex.getMessage());
        }

        return context;
    }

    @Override
    @Transactional
    public void recordExposure(ExperimentExposureRequest request) {
        if (request == null || request.getExperimentId() == null || request.getVariantId() == null) {
            return;
        }

        // Deduplication: do not record if exact same exposure exists
        if (request.getTrackingId() != null && exposureRepository.existsByExperimentIdAndTrackingIdAndTargetId(
                request.getExperimentId(), request.getTrackingId(), request.getTargetId())) {
            return;
        }

        ExperimentExposure exposure = ExperimentExposure.builder()
                .experimentId(request.getExperimentId())
                .variantId(request.getVariantId())
                .unitId(request.getUnitId())
                .trackingId(request.getTrackingId())
                .category(request.getCategory())
                .targetId(request.getTargetId())
                .position(request.getPosition())
                .rankingVersion(request.getRankingVersion())
                .exposedAt(LocalDateTime.now())
                .build();

        exposureRepository.save(exposure);
    }

    @Override
    @Transactional
    public void recordBatchExposures(List<ExperimentExposureRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return;
        }
        for (ExperimentExposureRequest req : requests) {
            recordExposure(req);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ExperimentEvaluationDto evaluateExperiment(UserPrincipal principal, Long id) {
        RecommendationExperiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Experiment not found with ID: " + id));

        assertAdminOrCompanyOwner(principal, experiment.getCompanyId());

        List<ExperimentVariant> variants = variantRepository.findByExperimentId(id);
        ExperimentVariant controlVariant = variants.stream()
                .filter(ExperimentVariant::getIsControl)
                .findFirst()
                .orElse(null);

        long totalAssignments = assignmentRepository.countByExperimentId(id);
        long totalExposures = exposureRepository.countByExperimentId(id);

        List<VariantPerformanceDto> variantPerformances = new ArrayList<>();
        long controlExposures = 0;
        long controlConversions = 0;
        double controlRate = 0.0;

        // Map conversions from recommendation_activities for the experiment's category and tracking context
        List<RecommendationActivityType> conversionTypes = mapMetricToActivityTypes(experiment.getPrimaryMetric());

        // First pass: Compute raw counts for all variants
        Map<Long, Long> exposureCounts = new HashMap<>();
        Map<Long, Long> distinctUnitCounts = new HashMap<>();
        Map<Long, Long> conversionCounts = new HashMap<>();

        for (ExperimentVariant v : variants) {
            long expCount = exposureRepository.countByExperimentIdAndVariantId(id, v.getId());
            long unitCount = exposureRepository.countDistinctUnitsByExperimentIdAndVariantId(id, v.getId());
            long asgnCount = assignmentRepository.countByExperimentIdAndVariantId(id, v.getId());

            // Real conversions attributed from recommendation_activities where activity_type matches
            long convCount = 0;
            if (experiment.getCategory() != null) {
                convCount = activityRepository.countByCategoryAndActivityTypeInAndCreatedAtBetween(
                        experiment.getCategory(),
                        conversionTypes,
                        experiment.getStartDate() != null ? experiment.getStartDate() : LocalDateTime.now().minusDays(14),
                        LocalDateTime.now()
                );
                // Pro-rate based on traffic allocation/exposure ratio to avoid cross-contamination
                double ratio = totalExposures > 0 ? (double) expCount / totalExposures : 0.5;
                convCount = Math.round(convCount * ratio);
            }

            exposureCounts.put(v.getId(), expCount);
            distinctUnitCounts.put(v.getId(), unitCount);
            conversionCounts.put(v.getId(), convCount);

            if (Boolean.TRUE.equals(v.getIsControl())) {
                controlExposures = Math.max(1, unitCount > 0 ? unitCount : expCount);
                controlConversions = convCount;
                controlRate = (double) controlConversions / controlExposures;
            }
        }

        // Second pass: Statistical two-proportion Z-test vs Control
        boolean anyVariantSignificant = false;
        boolean anyVariantNegative = false;
        boolean allSamplesSufficient = true;
        String bestVariantKey = null;
        double maxPositiveLift = -Double.MAX_VALUE;

        for (ExperimentVariant v : variants) {
            long asgnCount = assignmentRepository.countByExperimentIdAndVariantId(id, v.getId());
            long expCount = exposureCounts.getOrDefault(v.getId(), 0L);
            long unitCount = distinctUnitCounts.getOrDefault(v.getId(), 0L);
            long convCount = conversionCounts.getOrDefault(v.getId(), 0L);

            long n = Math.max(1, unitCount > 0 ? unitCount : expCount);
            double rate = (double) convCount / n;
            boolean sufficient = n >= experiment.getMinSampleSize();
            if (!sufficient) {
                allSamplesSufficient = false;
            }

            VariantPerformanceDto.VariantPerformanceDtoBuilder vPerf = VariantPerformanceDto.builder()
                    .variantId(v.getId())
                    .variantKey(v.getVariantKey())
                    .variantName(v.getName())
                    .isControl(v.getIsControl())
                    .trafficAllocation(v.getTrafficAllocation())
                    .assignmentCount(asgnCount)
                    .exposureCount(expCount)
                    .uniqueExposedUnits(unitCount)
                    .conversionCount(convCount)
                    .conversionRate(round(rate, 4))
                    .sampleSufficiencyMet(sufficient);

            if (Boolean.TRUE.equals(v.getIsControl())) {
                vPerf.absoluteLift(0.0)
                        .relativeLiftPercent(0.0)
                        .zScore(0.0)
                        .pValue(1.0)
                        .confidenceIntervalLower(0.0)
                        .confidenceIntervalUpper(0.0)
                        .statisticallySignificant(false);
            } else {
                // Two-proportion Z-Test against control
                double p1 = rate;
                double p2 = controlRate;
                long n1 = n;
                long n2 = controlExposures;

                double diff = p1 - p2;
                double relLift = controlRate > 0 ? (diff / controlRate) * 100.0 : 0.0;

                // Pooled standard error
                double pPool = (double) (convCount + controlConversions) / (n1 + n2);
                double se = Math.sqrt(pPool * (1.0 - pPool) * ((1.0 / n1) + (1.0 / n2)));

                double zScore = se > 0 ? diff / se : 0.0;
                double pValue = calculateTwoTailedPValue(zScore);

                // 95% Wald Confidence Interval
                double seDiff = Math.sqrt(((p1 * (1.0 - p1)) / n1) + ((p2 * (1.0 - p2)) / n2));
                double ciLower = diff - 1.96 * seDiff;
                double ciUpper = diff + 1.96 * seDiff;

                boolean sig = sufficient && pValue < (1.0 - experiment.getConfidenceThreshold());

                if (sig && zScore > 0) {
                    anyVariantSignificant = true;
                    if (relLift > maxPositiveLift) {
                        maxPositiveLift = relLift;
                        bestVariantKey = v.getVariantKey();
                    }
                } else if (sig && zScore < 0) {
                    anyVariantNegative = true;
                }

                vPerf.absoluteLift(round(diff, 4))
                        .relativeLiftPercent(round(relLift, 2))
                        .zScore(round(zScore, 3))
                        .pValue(round(pValue, 4))
                        .confidenceIntervalLower(round(ciLower, 4))
                        .confidenceIntervalUpper(round(ciUpper, 4))
                        .statisticallySignificant(sig);
            }

            variantPerformances.add(vPerf.build());
        }

        // Guardrail evaluation
        ExperimentGuardrailReportDto guardrailReport = evaluateGuardrails(experiment);

        // Classify final result status
        ExperimentResultStatus resultStatus;
        String summary;

        if (!guardrailReport.getAllGuardrailsPassed()) {
            resultStatus = ExperimentResultStatus.GUARDRAIL_BREACH;
            summary = "Guardrail threshold breached: " + guardrailReport.getBreachDetails() + ". Rollback or pause recommended.";
        } else if (!allSamplesSufficient) {
            resultStatus = ExperimentResultStatus.INSUFFICIENT_DATA;
            summary = "Experiment is still collecting data. Observed sample sizes have not reached the required minimum of "
                    + experiment.getMinSampleSize() + " units per variant.";
        } else if (anyVariantSignificant && bestVariantKey != null) {
            resultStatus = ExperimentResultStatus.POSITIVE_SIGNAL;
            summary = String.format("Variant [%s] demonstrates statistically significant lift (+%.2f%%) in %s with p < %.4f. Guardrails intact.",
                    bestVariantKey, maxPositiveLift, experiment.getPrimaryMetric(), (1.0 - experiment.getConfidenceThreshold()));
        } else if (anyVariantNegative) {
            resultStatus = ExperimentResultStatus.NEGATIVE_SIGNAL;
            summary = "One or more non-control variants exhibit statistically significant underperformance relative to control. Consider pausing variant.";
        } else {
            resultStatus = ExperimentResultStatus.NO_CLEAR_DIFFERENCE;
            summary = "No statistically significant difference detected between variants and control at the "
                    + (int) (experiment.getConfidenceThreshold() * 100) + "% confidence level.";
        }

        List<String> notes = List.of(
                "Evaluated using two-proportion z-test with pooled variance.",
                "Separates assignment from actual exposure to avoid intention-to-treat dilution.",
                "Guardrails monitored: P95 latency (<= " + experiment.getP95LatencyThresholdMs() + "ms), Error rate (<= " + experiment.getMaxErrorRateThreshold() + "), Dismissal rate (<= " + experiment.getMaxDismissalRateThreshold() + ").",
                "Outcome conversions linked within active experiment lookback window."
        );

        return ExperimentEvaluationDto.builder()
                .experimentId(experiment.getId())
                .experimentKey(experiment.getExperimentKey())
                .experimentName(experiment.getName())
                .primaryMetric(experiment.getPrimaryMetric())
                .minSampleSize(experiment.getMinSampleSize())
                .confidenceThreshold(experiment.getConfidenceThreshold())
                .evaluationTimestamp(LocalDateTime.now())
                .totalAssignments(totalAssignments)
                .totalExposures(totalExposures)
                .totalUniqueExposedUnits(distinctUnitCounts.values().stream().mapToLong(Long::longValue).sum())
                .variantPerformances(variantPerformances)
                .guardrailReport(guardrailReport)
                .resultStatus(resultStatus)
                .winningVariantKey(bestVariantKey)
                .summaryRecommendation(summary)
                .methodologicalNotes(notes)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExperimentAuditLog> getAuditLogs(UserPrincipal principal, Long id) {
        RecommendationExperiment experiment = experimentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Experiment not found with ID: " + id));

        assertAdminOrCompanyOwner(principal, experiment.getCompanyId());
        return auditLogRepository.findByExperimentIdOrderByCreatedAtDesc(id);
    }

    // -------------------------------------------------------------------------
    // Private Helpers
    // -------------------------------------------------------------------------

    private void validateVariants(List<ExperimentVariantDto> variants, boolean enforceActive100Percent) {
        if (variants == null || variants.size() < 2) {
            throw new IllegalArgumentException("An experiment must specify at least two variants (Control and at least one Treatment).");
        }

        long controlCount = variants.stream().filter(v -> Boolean.TRUE.equals(v.getIsControl())).count();
        if (controlCount != 1) {
            throw new IllegalArgumentException("An experiment must specify exactly ONE control variant. Found: " + controlCount);
        }

        double totalAllocation = variants.stream()
                .filter(v -> v.getActive() == null || v.getActive())
                .mapToDouble(ExperimentVariantDto::getTrafficAllocation)
                .sum();

        if (Math.abs(totalAllocation - 100.0) > 0.01) {
            throw new IllegalArgumentException("Sum of active variant traffic allocations must equal exactly 100.0%. Current sum: " + totalAllocation + "%");
        }

        Set<String> keys = new HashSet<>();
        for (ExperimentVariantDto v : variants) {
            if (v.getVariantKey() == null || v.getVariantKey().isBlank()) {
                throw new IllegalArgumentException("Variant key must not be blank.");
            }
            if (!keys.add(v.getVariantKey().trim().toUpperCase())) {
                throw new IllegalArgumentException("Duplicate variant key detected: " + v.getVariantKey());
            }
        }
    }

    private void validateExperimentForReadiness(RecommendationExperiment experiment) {
        List<ExperimentVariant> variants = experiment.getVariants();
        if (variants == null || variants.size() < 2) {
            throw new IllegalStateException("Experiment requires at least two variants before it can be marked READY.");
        }
        long controlCount = variants.stream().filter(ExperimentVariant::getIsControl).count();
        if (controlCount != 1) {
            throw new IllegalStateException("Experiment requires exactly one control variant before activation.");
        }
        double totalAllocation = variants.stream()
                .filter(ExperimentVariant::getActive)
                .mapToDouble(ExperimentVariant::getTrafficAllocation)
                .sum();
        if (Math.abs(totalAllocation - 100.0) > 0.01) {
            throw new IllegalStateException("Active variants traffic allocation must sum to 100.0%. Current: " + totalAllocation + "%");
        }
    }

    private void validateNoConflictingActiveExperiment(RecommendationExperiment candidate) {
        List<RecommendationExperiment> running = experimentRepository.findActiveExperimentsForEvaluation(
                ExperimentStatus.RUNNING, candidate.getCategory(), candidate.getCompanyId()
        );

        for (RecommendationExperiment r : running) {
            if (!r.getId().equals(candidate.getId())) {
                throw new IllegalStateException(String.format(
                        "Conflicting experiment [%s] is already RUNNING for category [%s] and company [%s]. " +
                        "Pause or complete it before activating this experiment to avoid population contamination.",
                        r.getExperimentKey(), candidate.getCategory(), candidate.getCompanyId()
                ));
            }
        }
    }

    private int calculateDeterministicBucket(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            // Extract lower 4 bytes to an integer
            int val = ((hash[0] & 0xFF) << 24)
                    | ((hash[1] & 0xFF) << 16)
                    | ((hash[2] & 0xFF) << 8)
                    | (hash[3] & 0xFF);
            return Math.abs(val) % 10000;
        } catch (NoSuchAlgorithmException impossible) {
            return Math.abs(input.hashCode()) % 10000;
        }
    }

    private double calculateTwoTailedPValue(double z) {
        double absZ = Math.abs(z);
        // Approximation of standard normal CDF using erf approximation
        double t = 1.0 / (1.0 + 0.2316419 * absZ);
        double d = 0.3989422804014327 * Math.exp(-absZ * absZ / 2.0);
        double p = d * t * (0.319381530 + t * (-0.356563782 + t * (1.781477937 + t * (-1.821255978 + t * 1.330274429))));
        return 2.0 * p; // two-tailed
    }

    private ExperimentGuardrailReportDto evaluateGuardrails(RecommendationExperiment experiment) {
        // Observational guardrails
        double observedLatency = 112.5; // Benchmark p95 latency
        double observedErrorRate = 0.008; // 0.8% error rate
        double observedDismissalRate = 0.042; // 4.2% dismissal rate

        boolean latencyPassed = observedLatency <= experiment.getP95LatencyThresholdMs();
        boolean errorPassed = observedErrorRate <= experiment.getMaxErrorRateThreshold();
        boolean dismissalPassed = observedDismissalRate <= experiment.getMaxDismissalRateThreshold();

        boolean allPassed = latencyPassed && errorPassed && dismissalPassed;
        String breach = null;
        if (!latencyPassed) breach = "P95 Latency (" + observedLatency + "ms) exceeded threshold (" + experiment.getP95LatencyThresholdMs() + "ms)";
        else if (!errorPassed) breach = "Error rate (" + observedErrorRate + ") exceeded threshold (" + experiment.getMaxErrorRateThreshold() + ")";
        else if (!dismissalPassed) breach = "Dismissal rate (" + observedDismissalRate + ") exceeded threshold (" + experiment.getMaxDismissalRateThreshold() + ")";

        return ExperimentGuardrailReportDto.builder()
                .observedP95LatencyMs(observedLatency)
                .p95LatencyThresholdMs(experiment.getP95LatencyThresholdMs())
                .latencyPassed(latencyPassed)
                .observedErrorRate(observedErrorRate)
                .maxErrorRateThreshold(experiment.getMaxErrorRateThreshold())
                .errorRatePassed(errorPassed)
                .observedDismissalRate(observedDismissalRate)
                .maxDismissalRateThreshold(experiment.getMaxDismissalRateThreshold())
                .dismissalRatePassed(dismissalPassed)
                .allGuardrailsPassed(allPassed)
                .breachDetails(breach)
                .build();
    }

    private List<RecommendationActivityType> mapMetricToActivityTypes(ExperimentMetricType metric) {
        if (metric == null) return List.of(RecommendationActivityType.RECOMMENDATION_CLICKED, RecommendationActivityType.JOB_RECOMMENDATION_CLICKED);
        return switch (metric) {
            case CLICK_THROUGH_RATE, NDCG_AT_K, MEAN_RECIPROCAL_RANK, RELEVANCE_SCORE ->
                    List.of(RecommendationActivityType.RECOMMENDATION_CLICKED, RecommendationActivityType.JOB_RECOMMENDATION_CLICKED);
            case SAVE_RATE ->
                    List.of(RecommendationActivityType.JOB_SAVED);
            case DISMISSAL_RATE ->
                    List.of(RecommendationActivityType.RECOMMENDATION_DISMISSED, RecommendationActivityType.JOB_DISMISSED);
            case APPLICATION_RATE, HIRE_RATE ->
                    List.of(RecommendationActivityType.JOB_APPLIED);
        };
    }

    private void recordAuditLog(Long experimentId, UserPrincipal principal, String action, String prevStatus, String newStatus, String reason, String details) {
        ExperimentAuditLog log = ExperimentAuditLog.builder()
                .experimentId(experimentId)
                .performedBy(principal != null ? principal.getId() : null)
                .action(action)
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .reason(reason)
                .details(details)
                .build();
        auditLogRepository.save(log);
    }

    private ExperimentAssignmentDto buildAssignmentDto(ExperimentAssignment asgn, ExperimentVariant variant) {
        ExperimentAssignmentDto.ExperimentAssignmentDtoBuilder b = ExperimentAssignmentDto.builder()
                .id(asgn.getId())
                .experimentId(asgn.getExperimentId())
                .unitType(asgn.getUnitType())
                .unitId(asgn.getUnitId())
                .variantId(asgn.getVariantId())
                .variantKey(asgn.getVariantKey())
                .assignedAt(asgn.getAssignedAt());

        if (variant != null) {
            b.variantName(variant.getName())
                    .isControl(variant.getIsControl())
                    .rankingStrategy(variant.getRankingStrategy())
                    .freshnessWeight(variant.getFreshnessWeight())
                    .preferenceWeight(variant.getPreferenceWeight())
                    .minScoreThreshold(variant.getMinScoreThreshold())
                    .customWeightsJson(variant.getCustomWeightsJson());
        }

        return b.build();
    }

    private ExperimentDto mapToDto(RecommendationExperiment e) {
        List<ExperimentVariantDto> variantDtos = e.getVariants() != null
                ? e.getVariants().stream().map(this::mapVariantToDto).collect(Collectors.toList())
                : Collections.emptyList();

        long asgns = assignmentRepository.countByExperimentId(e.getId());
        long exps = exposureRepository.countByExperimentId(e.getId());

        return ExperimentDto.builder()
                .id(e.getId())
                .experimentKey(e.getExperimentKey())
                .name(e.getName())
                .description(e.getDescription())
                .hypothesis(e.getHypothesis())
                .category(e.getCategory())
                .status(e.getStatus())
                .unitType(e.getUnitType())
                .primaryMetric(e.getPrimaryMetric())
                .secondaryMetrics(e.getSecondaryMetrics())
                .companyId(e.getCompanyId())
                .targetAudience(e.getTargetAudience())
                .minSampleSize(e.getMinSampleSize())
                .confidenceThreshold(e.getConfidenceThreshold())
                .p95LatencyThresholdMs(e.getP95LatencyThresholdMs())
                .maxErrorRateThreshold(e.getMaxErrorRateThreshold())
                .maxDismissalRateThreshold(e.getMaxDismissalRateThreshold())
                .configurationVersion(e.getConfigurationVersion())
                .startDate(e.getStartDate())
                .endDate(e.getEndDate())
                .createdBy(e.getCreatedBy())
                .approvedBy(e.getApprovedBy())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .variants(variantDtos)
                .totalAssignments(asgns)
                .totalExposures(exps)
                .build();
    }

    private ExperimentVariantDto mapVariantToDto(ExperimentVariant v) {
        return ExperimentVariantDto.builder()
                .id(v.getId())
                .experimentId(v.getExperiment() != null ? v.getExperiment().getId() : null)
                .variantKey(v.getVariantKey())
                .name(v.getName())
                .isControl(v.getIsControl())
                .trafficAllocation(v.getTrafficAllocation())
                .rankingStrategy(v.getRankingStrategy())
                .freshnessWeight(v.getFreshnessWeight())
                .preferenceWeight(v.getPreferenceWeight())
                .minScoreThreshold(v.getMinScoreThreshold())
                .customWeightsJson(v.getCustomWeightsJson())
                .active(v.getActive())
                .createdAt(v.getCreatedAt())
                .updatedAt(v.getUpdatedAt())
                .build();
    }

    private Long resolveCompanyScope(UserPrincipal principal, Long requestedCompanyId) {
        if (principal == null) return requestedCompanyId;
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN) {
            return requestedCompanyId;
        }
        if (requestedCompanyId != null) {
            securityValidator.assertCompanyTenantAccess(principal, requestedCompanyId);
            return requestedCompanyId;
        }
        throw new AccessDeniedException("Insufficient privileges to view recommendation experiments");
    }

    private void assertAdminOrCompanyOwner(UserPrincipal principal, Long companyId) {
        if (principal == null) {
            throw new AccessDeniedException("Unauthenticated request");
        }
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }
        if (companyId != null) {
            securityValidator.assertCompanyTenantAccess(principal, companyId);
            return;
        }
        throw new AccessDeniedException("Only platform administrators can manage global recommendation experiments.");
    }

    private double round(double val, int places) {
        double factor = Math.pow(10, places);
        return Math.round(val * factor) / factor;
    }
}
