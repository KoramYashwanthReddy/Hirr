package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.config.RecommendationConfigProperties;
import com.hyrrapp.modules.recommendation.dto.diversity.*;
import com.hyrrapp.modules.recommendation.dto.ranking.RankableItem;
import com.hyrrapp.modules.recommendation.dto.ranking.RankedResult;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.entity.UserRecommendationPreference;
import com.hyrrapp.modules.recommendation.enums.FeedbackType;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.enums.SuppressionReason;
import com.hyrrapp.modules.recommendation.repository.RecommendationFeedbackRepository;
import com.hyrrapp.modules.recommendation.repository.RecommendationImpressionRepository;
import com.hyrrapp.modules.recommendation.service.RecommendationDiversityFreshnessService;
import com.hyrrapp.modules.recommendation.service.UnifiedRecommendationRankingService;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production implementation of Module 22: Recommendation Diversity, Freshness & Duplicate Suppression Engine.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationDiversityFreshnessServiceImpl implements RecommendationDiversityFreshnessService {

    private final RecommendationConfigProperties configProperties;
    private final RecommendationImpressionRepository impressionRepository;
    private final RecommendationFeedbackRepository feedbackRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UnifiedRecommendationRankingService rankingService;
    private final RedisKeyService redisKeyService;
    private final CacheService cacheService;
    private final CacheInvalidationService cacheInvalidationService;
    private final RecommendationSecurityValidator securityValidator;

    private static final long CONFIG_CACHE_TTL = 1800; // 30 minutes
    private static final Set<FeedbackType> SUPPRESSION_FEEDBACK_TYPES = Set.of(
            FeedbackType.DISMISS,
            FeedbackType.NOT_INTERESTED,
            FeedbackType.NOT_RELEVANT,
            FeedbackType.HIDE_RECOMMENDATION
    );

    @Override
    public <T> DiversityFilterResponse<T> filterAndRank(
            List<RankableItem<T>> candidates,
            RankingContext context,
            DiversityConfigDto overrideConfig,
            int page,
            int size
    ) {
        long startTime = System.currentTimeMillis();
        int totalCandidatesReceived = (candidates != null) ? candidates.size() : 0;

        List<SuppressedItemDto> suppressionAudit = new ArrayList<>();
        if (candidates == null || candidates.isEmpty()) {
            return DiversityFilterResponse.<T>builder()
                    .items(Collections.emptyList())
                    .suppressedItems(suppressionAudit)
                    .metrics(DeduplicationMetricsDto.builder()
                            .totalCandidatesReceived(0)
                            .finalEligibleCount(0)
                            .executionTimeMs(System.currentTimeMillis() - startTime)
                            .build())
                    .page(page)
                    .size(size)
                    .totalElements(0)
                    .totalPages(0)
                    .first(true)
                    .last(true)
                    .build();
        }

        Long companyId = (context != null) ? context.getCompanyId() : null;
        DiversityConfigDto effectiveConfig = (overrideConfig != null) ? overrideConfig : getDiversityConfig(companyId);

        // Step 1: Duplicate suppression (Canonical and Near-duplicate clusters)
        List<RankableItem<T>> deduplicated = suppressDuplicates(candidates, effectiveConfig, suppressionAudit);
        int exactDuplicatesRemoved = (int) suppressionAudit.stream()
                .filter(s -> s.getReason() == SuppressionReason.EXACT_DUPLICATE).count();
        int nearDuplicatesSuppressed = (int) suppressionAudit.stream()
                .filter(s -> s.getReason() == SuppressionReason.NEAR_DUPLICATE_CLUSTER).count();

        // Step 2: Stale / Closed / Expired / Completed lifecycle exclusion
        List<RankableItem<T>> activeEligible = excludeStaleOrClosed(deduplicated, suppressionAudit);
        int staleOrExpiredExcluded = (int) suppressionAudit.stream()
                .filter(s -> s.getReason() == SuppressionReason.STALE_CLOSED_OR_EXPIRED).count();

        // Step 3: User dismissals & negative feedback (Module 10)
        List<RankableItem<T>> postDismissals = filterUserDismissals(activeEligible, context, suppressionAudit);
        int userDismissedExcluded = (int) suppressionAudit.stream()
                .filter(s -> s.getReason() == SuppressionReason.USER_DISMISSED).count();

        // Step 4: Impression-aware fatigue cooldown (Module 07)
        Long userId = (context != null && context.getPrincipal() != null) ? context.getPrincipal().getId() : null;
        RecommendationCategory category = postDismissals.isEmpty() ? null : postDismissals.get(0).getCategory();
        List<RankableItem<T>> postImpression = applyImpressionFatigue(userId, category, postDismissals, effectiveConfig, suppressionAudit);
        int impressionFatiguedPenalized = (int) suppressionAudit.stream()
                .filter(s -> s.getReason() == SuppressionReason.IMPRESSION_FATIGUE).count();

        // Step 5: Freshness scoring & temporal decay
        List<RankableItem<T>> freshScored = applyFreshnessDecay(postImpression, effectiveConfig);

        // Step 6: Rank candidates using Unified Ranking Engine (Module 21)
        List<RankedResult<T>> rankedResults = rankingService.rankAll(freshScored, context);

        // Step 7: Diversity-Aware Selection & Attribute Concentration Capping
        List<RankedResult<T>> diverseResults = applyDiversityToRanked(rankedResults, context, effectiveConfig, suppressionAudit);
        int attributeCappedExcluded = (int) suppressionAudit.stream()
                .filter(s -> s.getReason() == SuppressionReason.ATTRIBUTE_CONCENTRATION_CAP).count();

        // Step 8: Deterministic Pagination
        int pageSize = Math.min(Math.max(1, size), 100);
        int pageIndex = Math.max(0, page);
        int totalElements = diverseResults.size();
        int totalPages = (totalElements == 0) ? 0 : (int) Math.ceil((double) totalElements / pageSize);

        int start = Math.min(pageIndex * pageSize, totalElements);
        int end = Math.min(start + pageSize, totalElements);

        List<RankedResult<T>> pagedResults = (start < end) ? diverseResults.subList(start, end) : Collections.emptyList();

        // Reassign ranks for the diverse final presentation
        for (int i = 0; i < pagedResults.size(); i++) {
            pagedResults.get(i).setRank(start + i + 1);
        }

        DeduplicationMetricsDto metrics = DeduplicationMetricsDto.builder()
                .totalCandidatesReceived(totalCandidatesReceived)
                .exactDuplicatesRemoved(exactDuplicatesRemoved)
                .nearDuplicatesSuppressed(nearDuplicatesSuppressed)
                .staleOrExpiredExcluded(staleOrExpiredExcluded)
                .userDismissedExcluded(userDismissedExcluded)
                .impressionFatiguedPenalized(impressionFatiguedPenalized)
                .attributeCappedExcluded(attributeCappedExcluded)
                .finalEligibleCount(totalElements)
                .executionTimeMs(System.currentTimeMillis() - startTime)
                .build();

        return DiversityFilterResponse.<T>builder()
                .items(pagedResults)
                .suppressedItems(suppressionAudit)
                .metrics(metrics)
                .page(pageIndex)
                .size(pageSize)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .first(pageIndex == 0)
                .last(pageIndex >= totalPages - 1)
                .build();
    }

    @Override
    public <T> List<RankableItem<T>> suppressDuplicates(
            List<RankableItem<T>> candidates,
            DiversityConfigDto config,
            List<SuppressedItemDto> suppressionAudit
    ) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> seenTargetIds = new HashSet<>();
        Set<String> seenIds = new HashSet<>();
        Map<String, Integer> clusterCounts = new HashMap<>();

        List<RankableItem<T>> result = new ArrayList<>();
        double nearDupThreshold = (config != null && config.getNearDuplicateThreshold() != null)
                ? config.getNearDuplicateThreshold()
                : configProperties.getNearDuplicateThreshold();

        for (RankableItem<T> item : candidates) {
            // A. Exact Canonical Duplicate Detection
            boolean isExactDuplicate = false;
            if (item.getTargetId() != null && seenTargetIds.contains(item.getTargetId())) {
                isExactDuplicate = true;
            } else if (item.getId() != null && seenIds.contains(item.getId())) {
                isExactDuplicate = true;
            }

            if (isExactDuplicate) {
                if (suppressionAudit != null) {
                    suppressionAudit.add(SuppressedItemDto.builder()
                            .id(item.getId())
                            .targetId(item.getTargetId())
                            .reason(SuppressionReason.EXACT_DUPLICATE)
                            .explanation(String.format("Duplicate recommendation target entity [%s:%s] already selected",
                                    item.getCategory(), item.getTargetId()))
                            .build());
                }
                continue;
            }

            // B. Near-Duplicate Cluster Detection
            String clusterKey = resolveClusterKey(item);
            if (clusterKey != null && !clusterKey.isBlank()) {
                int count = clusterCounts.getOrDefault(clusterKey, 0);
                if (count >= 1 && nearDupThreshold <= 0.85) {
                    if (suppressionAudit != null) {
                        suppressionAudit.add(SuppressedItemDto.builder()
                                .id(item.getId())
                                .targetId(item.getTargetId())
                                .reason(SuppressionReason.NEAR_DUPLICATE_CLUSTER)
                                .explanation(String.format("Near-duplicate cluster limit reached for signature [%s]", clusterKey))
                                .build());
                    }
                    continue;
                }
                clusterCounts.put(clusterKey, count + 1);
            }

            // Valid unique item
            if (item.getTargetId() != null) {
                seenTargetIds.add(item.getTargetId());
            }
            if (item.getId() != null) {
                seenIds.add(item.getId());
            }
            result.add(item);
        }

        return result;
    }

    @Override
    public <T> List<RankableItem<T>> excludeStaleOrClosed(
            List<RankableItem<T>> candidates,
            List<SuppressedItemDto> suppressionAudit
    ) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        LocalDateTime now = LocalDateTime.now();
        List<RankableItem<T>> result = new ArrayList<>();

        for (RankableItem<T> item : candidates) {
            boolean isStaleOrClosed = false;
            String reasonExplanation = null;

            // 1. Check contextual signals for lifecycle status
            if (item.getContextualSignals() != null) {
                Object statusObj = item.getContextualSignals().get("status");
                if (statusObj != null) {
                    String status = statusObj.toString().trim().toUpperCase();
                    if ("CLOSED".equals(status) || "EXPIRED".equals(status) || "COMPLETED".equals(status)
                            || "CANCELLED".equals(status) || "ARCHIVED".equals(status) || "DRAFT".equals(status)) {
                        isStaleOrClosed = true;
                        reasonExplanation = "Entity lifecycle state is " + status;
                    }
                }
            }

            // 2. Check operational deadline
            if (!isStaleOrClosed && item.getDeadline() != null && item.getDeadline().isBefore(now)) {
                isStaleOrClosed = true;
                reasonExplanation = "Application or task deadline expired on " + item.getDeadline();
            }

            // 3. Check underlying JobPosting entity if available in payload or repository
            if (!isStaleOrClosed && (item.getCategory() == RecommendationCategory.JOBS || item.getCategory() == RecommendationCategory.SIMILAR_JOBS) && item.getTargetId() != null) {
                if (item.getPayload() instanceof JobPosting job) {
                    if (!"ACTIVE".equalsIgnoreCase(job.getStatus())) {
                        isStaleOrClosed = true;
                        reasonExplanation = "Job posting is " + job.getStatus();
                    }
                } else {
                    Optional<JobPosting> jobOpt = jobPostingRepository.findById(item.getTargetId());
                    if (jobOpt.isPresent() && !"ACTIVE".equalsIgnoreCase(jobOpt.get().getStatus())) {
                        isStaleOrClosed = true;
                        reasonExplanation = "Job posting in database is " + jobOpt.get().getStatus();
                    }
                }
            }

            if (isStaleOrClosed) {
                if (suppressionAudit != null) {
                    suppressionAudit.add(SuppressedItemDto.builder()
                            .id(item.getId())
                            .targetId(item.getTargetId())
                            .reason(SuppressionReason.STALE_CLOSED_OR_EXPIRED)
                            .explanation(reasonExplanation != null ? reasonExplanation : "Stale or closed recommendation entity")
                            .build());
                }
                continue;
            }

            result.add(item);
        }

        return result;
    }

    private <T> List<RankableItem<T>> filterUserDismissals(
            List<RankableItem<T>> candidates,
            RankingContext context,
            List<SuppressedItemDto> suppressionAudit
    ) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> suppressedTargetIds = new HashSet<>();
        if (context != null && context.getSuppressedTargetIds() != null) {
            suppressedTargetIds.addAll(context.getSuppressedTargetIds());
        }

        Long userId = (context != null && context.getPrincipal() != null) ? context.getPrincipal().getId() : null;
        if (userId != null && !candidates.isEmpty()) {
            RecommendationCategory category = candidates.get(0).getCategory();
            List<Long> activeDismissed = feedbackRepository.findActiveSuppressedTargetIds(
                    userId,
                    category,
                    SUPPRESSION_FEEDBACK_TYPES,
                    LocalDateTime.now()
            );
            if (activeDismissed != null) {
                suppressedTargetIds.addAll(activeDismissed);
            }
        }

        if (suppressedTargetIds.isEmpty()) {
            return candidates;
        }

        List<RankableItem<T>> result = new ArrayList<>();
        for (RankableItem<T> item : candidates) {
            if (item.getTargetId() != null && suppressedTargetIds.contains(item.getTargetId())) {
                if (suppressionAudit != null) {
                    suppressionAudit.add(SuppressedItemDto.builder()
                            .id(item.getId())
                            .targetId(item.getTargetId())
                            .reason(SuppressionReason.USER_DISMISSED)
                            .explanation("Explicitly dismissed or suppressed by user feedback")
                            .build());
                }
                continue;
            }
            result.add(item);
        }

        return result;
    }

    @Override
    public <T> List<RankableItem<T>> applyImpressionFatigue(
            Long userId,
            RecommendationCategory category,
            List<RankableItem<T>> candidates,
            DiversityConfigDto config,
            List<SuppressedItemDto> suppressionAudit
    ) {
        if (candidates == null || candidates.isEmpty() || userId == null || category == null) {
            return candidates != null ? candidates : Collections.emptyList();
        }

        int cooldownDays = (config != null && config.getImpressionCooldownDays() != null)
                ? config.getImpressionCooldownDays()
                : configProperties.getImpressionCooldownDays();

        double fatiguePenalty = (config != null && config.getImpressionFatiguePenalty() != null)
                ? config.getImpressionFatiguePenalty()
                : configProperties.getImpressionFatiguePenalty();

        LocalDateTime since = LocalDateTime.now().minusDays(cooldownDays);
        List<Long> recentImpressions = impressionRepository.findRecentTargetIds(userId, category, since);

        if (recentImpressions == null || recentImpressions.isEmpty()) {
            return candidates;
        }

        Map<Long, Long> impressionCounts = recentImpressions.stream()
                .collect(Collectors.groupingBy(id -> id, Collectors.counting()));

        List<RankableItem<T>> result = new ArrayList<>();
        for (RankableItem<T> item : candidates) {
            // Strict Exemption: Urgent SLA obligations (CRITICAL or HIGH priority) must NEVER be suppressed by impression fatigue
            if (item.getPriority() == HiringActionPriority.CRITICAL || item.getPriority() == HiringActionPriority.HIGH) {
                result.add(item);
                continue;
            }

            if (item.getTargetId() != null && impressionCounts.containsKey(item.getTargetId())) {
                long views = impressionCounts.get(item.getTargetId());
                double penalty = Math.min(fatiguePenalty * views, 30.0);

                double currentScore = (item.getRawScore() != null) ? item.getRawScore() : 50.0;
                double adjustedScore = Math.max(0.0, currentScore - penalty);
                item.setRawScore(adjustedScore);

                if (item.getContextualSignals() == null) {
                    item.setContextualSignals(new HashMap<>());
                }
                item.getContextualSignals().put("impressionPenalty", penalty);
                item.getContextualSignals().put("recentImpressionCount", views);

                if (suppressionAudit != null) {
                    suppressionAudit.add(SuppressedItemDto.builder()
                            .id(item.getId())
                            .targetId(item.getTargetId())
                            .reason(SuppressionReason.IMPRESSION_FATIGUE)
                            .explanation(String.format("Frequency cooldown: rendered %d times in last %dd (penalty: -%.1f pts)",
                                    views, cooldownDays, penalty))
                            .build());
                }
            }

            result.add(item);
        }

        return result;
    }

    private <T> List<RankableItem<T>> applyFreshnessDecay(
            List<RankableItem<T>> candidates,
            DiversityConfigDto config
    ) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        int decayDays = (config != null && config.getFreshnessDecayDays() != null)
                ? config.getFreshnessDecayDays()
                : configProperties.getFreshnessDecayDays();

        double maxBoost = (config != null && config.getFreshnessMaxBoost() != null)
                ? config.getFreshnessMaxBoost()
                : configProperties.getFreshnessMaxBoost();

        LocalDateTime now = LocalDateTime.now();

        for (RankableItem<T> item : candidates) {
            LocalDateTime itemDate = item.getItemDate();
            if (itemDate != null) {
                long ageDays = ChronoUnit.DAYS.between(itemDate, now);
                if (ageDays < 0) ageDays = 0;

                double freshnessBoost = 0.0;
                if (ageDays <= decayDays) {
                    freshnessBoost = maxBoost * (1.0 - ((double) ageDays / decayDays));
                    freshnessBoost = Math.round(freshnessBoost * 10.0) / 10.0;
                }

                if (item.getContextualSignals() == null) {
                    item.setContextualSignals(new HashMap<>());
                }
                item.getContextualSignals().put("freshnessBoost", freshnessBoost);
                item.getContextualSignals().put("itemAgeDays", (double) ageDays);

                if (freshnessBoost > 0.0) {
                    double currentScore = (item.getRawScore() != null) ? item.getRawScore() : 50.0;
                    item.setRawScore(Math.min(100.0, currentScore + freshnessBoost));
                    if (item.getMatchHighlights() != null) {
                        item.getMatchHighlights().add(String.format("Fresh opportunity (posted %dd ago, +%.1f freshness)",
                                ageDays, freshnessBoost));
                    }
                }
            }
        }

        return candidates;
    }

    @Override
    public <T> List<RankableItem<T>> applyDiversitySelection(
            List<RankableItem<T>> candidates,
            RankingContext context,
            DiversityConfigDto config,
            List<SuppressedItemDto> suppressionAudit
    ) {
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        // Apply diversity attribute concentration capping directly on candidates
        int maxCompany = (config != null && config.getMaxPerCompany() != null)
                ? config.getMaxPerCompany()
                : configProperties.getMaxPerCompany();

        int maxCat = (config != null && config.getMaxPerCategory() != null)
                ? config.getMaxPerCategory()
                : configProperties.getMaxPerCategory();

        Map<String, Integer> companyCounts = new HashMap<>();
        Map<String, Integer> categoryCounts = new HashMap<>();
        List<RankableItem<T>> selected = new ArrayList<>();
        List<RankableItem<T>> backfillPool = new ArrayList<>();

        for (RankableItem<T> item : candidates) {
            // Strict Exemption: Urgent SLA obligations (CRITICAL or HIGH priority) are never capped
            if (item.getPriority() == HiringActionPriority.CRITICAL || item.getPriority() == HiringActionPriority.HIGH) {
                selected.add(item);
                continue;
            }

            String companyKey = resolveCompanyKey(item);
            String catKey = item.getCategory() != null ? item.getCategory().name() : "GENERAL";

            int compCount = companyKey != null ? companyCounts.getOrDefault(companyKey, 0) : 0;
            int catCount = categoryCounts.getOrDefault(catKey, 0);

            if (companyKey != null && compCount >= maxCompany) {
                if (suppressionAudit != null) {
                    suppressionAudit.add(SuppressedItemDto.builder()
                            .id(item.getId())
                            .targetId(item.getTargetId())
                            .reason(SuppressionReason.ATTRIBUTE_CONCENTRATION_CAP)
                            .explanation(String.format("Company [%s] exceeds maximum concentration threshold (%d items)",
                                    companyKey, maxCompany))
                            .build());
                }
                backfillPool.add(item);
                continue;
            }

            if (catCount >= maxCat) {
                if (suppressionAudit != null) {
                    suppressionAudit.add(SuppressedItemDto.builder()
                            .id(item.getId())
                            .targetId(item.getTargetId())
                            .reason(SuppressionReason.ATTRIBUTE_CONCENTRATION_CAP)
                            .explanation(String.format("Category [%s] exceeds maximum concentration threshold (%d items)",
                                    catKey, maxCat))
                            .build());
                }
                backfillPool.add(item);
                continue;
            }

            if (companyKey != null) {
                companyCounts.put(companyKey, compCount + 1);
            }
            categoryCounts.put(catKey, catCount + 1);
            selected.add(item);
        }

        // Graceful Fallback: Ensure small candidate pools are not depleted
        if (selected.size() < 5 && !backfillPool.isEmpty()) {
            for (RankableItem<T> fallbackItem : backfillPool) {
                if (!selected.contains(fallbackItem)) {
                    selected.add(fallbackItem);
                }
            }
        }

        return selected;
    }

    private <T> List<RankedResult<T>> applyDiversityToRanked(
            List<RankedResult<T>> rankedResults,
            RankingContext context,
            DiversityConfigDto config,
            List<SuppressedItemDto> suppressionAudit
    ) {
        if (rankedResults == null || rankedResults.isEmpty()) {
            return Collections.emptyList();
        }

        if (config != null && Boolean.FALSE.equals(config.getDiversityEnabled())) {
            return rankedResults;
        }

        int maxCompany = (config != null && config.getMaxPerCompany() != null)
                ? config.getMaxPerCompany()
                : configProperties.getMaxPerCompany();

        int maxCat = (config != null && config.getMaxPerCategory() != null)
                ? config.getMaxPerCategory()
                : configProperties.getMaxPerCategory();

        // Check user preferences: never compromise user explicit constraints
        UserRecommendationPreference userPref = (context != null) ? context.getUserPreferences() : null;
        Set<String> excludedCategories = resolveExcludedCategories(userPref);

        Map<String, Integer> companyCounts = new HashMap<>();
        Map<String, Integer> categoryCounts = new HashMap<>();
        List<RankedResult<T>> selected = new ArrayList<>();
        List<RankedResult<T>> backfillPool = new ArrayList<>();

        for (RankedResult<T> item : rankedResults) {
            // 1. Enforce explicit user preference exclusions
            if (item.getCategory() != null && excludedCategories.contains(item.getCategory().name())) {
                if (suppressionAudit != null) {
                    suppressionAudit.add(SuppressedItemDto.builder()
                            .id(item.getId())
                            .targetId(item.getTargetId())
                            .reason(SuppressionReason.USER_DISMISSED)
                            .explanation("Excluded by explicit user preference profile")
                            .build());
                }
                continue;
            }

            // 2. Urgent obligations exemption
            if (item.getPriority() == HiringActionPriority.CRITICAL || item.getPriority() == HiringActionPriority.HIGH) {
                selected.add(item);
                continue;
            }

            String companyKey = resolveCompanyFromPayload(item);
            String catKey = item.getCategory() != null ? item.getCategory().name() : "GENERAL";

            int compCount = companyKey != null ? companyCounts.getOrDefault(companyKey, 0) : 0;
            int catCount = categoryCounts.getOrDefault(catKey, 0);

            if (companyKey != null && compCount >= maxCompany) {
                if (suppressionAudit != null) {
                    suppressionAudit.add(SuppressedItemDto.builder()
                            .id(item.getId())
                            .targetId(item.getTargetId())
                            .reason(SuppressionReason.ATTRIBUTE_CONCENTRATION_CAP)
                            .explanation(String.format("Company [%s] concentration cap reached in top results (%d max)",
                                    companyKey, maxCompany))
                            .build());
                }
                backfillPool.add(item);
                continue;
            }

            if (catCount >= maxCat) {
                if (suppressionAudit != null) {
                    suppressionAudit.add(SuppressedItemDto.builder()
                            .id(item.getId())
                            .targetId(item.getTargetId())
                            .reason(SuppressionReason.ATTRIBUTE_CONCENTRATION_CAP)
                            .explanation(String.format("Category [%s] concentration cap reached in top results (%d max)",
                                    catKey, maxCat))
                            .build());
                }
                backfillPool.add(item);
                continue;
            }

            if (companyKey != null) {
                companyCounts.put(companyKey, compCount + 1);
            }
            categoryCounts.put(catKey, catCount + 1);
            selected.add(item);
        }

        // Graceful Fallback: If selected items are insufficient, backfill from backfillPool to preserve utility
        if (selected.size() < 5 && !backfillPool.isEmpty()) {
            for (RankedResult<T> fallbackItem : backfillPool) {
                if (!selected.contains(fallbackItem)) {
                    selected.add(fallbackItem);
                }
            }
        }

        return selected;
    }

    private <T> String resolveClusterKey(RankableItem<T> item) {
        if (item.getContextualSignals() != null) {
            Object clusterSig = item.getContextualSignals().get("clusterSignature");
            if (clusterSig != null) {
                return clusterSig.toString().trim().toLowerCase();
            }
            Object comp = item.getContextualSignals().get("companyName");
            Object role = item.getContextualSignals().get("roleCategory");
            Object loc = item.getContextualSignals().get("location");
            if (comp != null && role != null) {
                return (comp + ":" + role + ":" + (loc != null ? loc : "")).trim().toLowerCase();
            }
        }
        if (item.getPayload() instanceof JobPosting job) {
            return (job.getCompany() + ":" + job.getTitle() + ":" + (job.getLocation() != null ? job.getLocation() : ""))
                    .trim().toLowerCase();
        }
        return null;
    }

    private <T> String resolveCompanyKey(RankableItem<T> item) {
        if (item.getContextualSignals() != null) {
            Object comp = item.getContextualSignals().get("companyName");
            if (comp != null) return comp.toString().trim().toLowerCase();
            Object compId = item.getContextualSignals().get("companyId");
            if (compId != null) return "cid:" + compId;
        }
        if (item.getPayload() instanceof JobPosting job) {
            return (job.getCompany() != null) ? job.getCompany().trim().toLowerCase() : null;
        }
        return null;
    }

    private <T> String resolveCompanyFromPayload(RankedResult<T> item) {
        if (item.getPayload() instanceof JobPosting job) {
            return (job.getCompany() != null) ? job.getCompany().trim().toLowerCase() : null;
        }
        if (item.getMatchHighlights() != null) {
            for (String highlight : item.getMatchHighlights()) {
                if (highlight != null && highlight.startsWith("company:")) {
                    return highlight.substring("company:".length()).trim().toLowerCase();
                }
            }
        }
        return null;
    }

    private Set<String> resolveExcludedCategories(UserRecommendationPreference pref) {
        if (pref == null || pref.getExcludedCategories() == null || pref.getExcludedCategories().isBlank()) {
            return Collections.emptySet();
        }
        return Arrays.stream(pref.getExcludedCategories().split(","))
                .map(String::trim)
                .map(String::toUpperCase)
                .collect(Collectors.toSet());
    }

    @Override
    public DiversityConfigDto getDiversityConfig(Long companyId) {
        String cacheKey = redisKeyService.getDiversityConfigKey(companyId);
        Optional<DiversityConfigDto> cached = cacheService.get(cacheKey, DiversityConfigDto.class);
        if (cached != null && cached.isPresent()) {
            return cached.get();
        }

        DiversityConfigDto config = DiversityConfigDto.builder()
                .diversityEnabled(configProperties.isDiversityEnabled())
                .maxPerCompany(configProperties.getMaxPerCompany())
                .maxPerCategory(configProperties.getMaxPerCategory())
                .freshnessDecayDays(configProperties.getFreshnessDecayDays())
                .freshnessMaxBoost(configProperties.getFreshnessMaxBoost())
                .impressionCooldownDays(configProperties.getImpressionCooldownDays())
                .impressionFatiguePenalty(configProperties.getImpressionFatiguePenalty())
                .nearDuplicateThreshold(configProperties.getNearDuplicateThreshold())
                .build();

        cacheService.set(cacheKey, config, CONFIG_CACHE_TTL);
        return config;
    }

    @Override
    public DiversityConfigDto updateDiversityConfig(UserPrincipal principal, Long companyId, DiversityConfigDto newConfig) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to manage diversity configuration");
        }
        if (companyId != null) {
            securityValidator.assertCompanyTenantAccess(principal, companyId);
        } else {
            if (principal.getRole() != Role.ADMIN && principal.getRole() != Role.SUPER_ADMIN) {
                throw new AccessDeniedException("Only platform administrators (ADMIN / SUPER_ADMIN) can configure global recommendation diversity");
            }
        }

        if (newConfig == null) {
            throw new IllegalArgumentException("Diversity configuration cannot be null");
        }

        if (newConfig.getDiversityEnabled() != null) {
            configProperties.setDiversityEnabled(newConfig.getDiversityEnabled());
        }
        if (newConfig.getMaxPerCompany() != null) {
            configProperties.setMaxPerCompany(newConfig.getMaxPerCompany());
        }
        if (newConfig.getMaxPerCategory() != null) {
            configProperties.setMaxPerCategory(newConfig.getMaxPerCategory());
        }
        if (newConfig.getFreshnessDecayDays() != null) {
            configProperties.setFreshnessDecayDays(newConfig.getFreshnessDecayDays());
        }
        if (newConfig.getFreshnessMaxBoost() != null) {
            configProperties.setFreshnessMaxBoost(newConfig.getFreshnessMaxBoost());
        }
        if (newConfig.getImpressionCooldownDays() != null) {
            configProperties.setImpressionCooldownDays(newConfig.getImpressionCooldownDays());
        }
        if (newConfig.getImpressionFatiguePenalty() != null) {
            configProperties.setImpressionFatiguePenalty(newConfig.getImpressionFatiguePenalty());
        }
        if (newConfig.getNearDuplicateThreshold() != null) {
            configProperties.setNearDuplicateThreshold(newConfig.getNearDuplicateThreshold());
        }

        invalidateDiversityCache(companyId);
        log.info("Updated recommendation diversity and freshness config for companyId: {}", companyId);
        return getDiversityConfig(companyId);
    }

    @Override
    public void invalidateDiversityCache(Long companyId) {
        cacheInvalidationService.invalidateDiversityCache(companyId);
    }

    private void assertAdminOrCompanyOwner(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to manage diversity configuration");
        }
        boolean isAuthorized = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + Role.SUPER_ADMIN.name()) ||
                               a.getAuthority().equals("ROLE_" + Role.COMPANY_ADMIN.name()) ||
                               a.getAuthority().equals("ROLE_" + Role.COMPANY_OWNER.name()));
        if (!isAuthorized) {
            throw new AccessDeniedException("Only Admins and Company Owners can configure recommendation diversity");
        }
    }
}
