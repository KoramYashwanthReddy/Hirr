package com.hyrrapp.search.ranking;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchDocumentId;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
import com.hyrrapp.search.dto.CompanySearchResultDto;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
import com.hyrrapp.search.dto.JobSearchResultDto;
import com.hyrrapp.search.navigation.SearchSortOption;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Shared HUSP Relevance Scoring and Ranking Framework engine (Module 25).
 *
 * <p>Core guarantees:
 * <ul>
 *   <li>Operates strictly on authorized, eligible candidates already filtered by the retrieval pipeline.</li>
 *   <li>Validates and sanitizes retrieval scores ({@code NaN}, {@code Infinity}, negative, and extreme values)
 *       without ever fabricating numeric relevance values for missing or invalid scores.</li>
 *   <li>Preserves explicit user-selected sort orders ({@code date_desc}, {@code salary_desc}, {@code title_asc}, etc.)
 *       without re-sorting by relevance score.</li>
 *   <li>Applies deterministic tie-breaking ({@code validRankScore DESC -> retrievalOrderIndex ASC -> entityId ASC -> canonicalId ASC}).</li>
 *   <li>Provides a safe, governed extension point ({@link DomainRankingStrategy}) for Modules 26–28 with automatic
 *       fallback to baseline retrieval-score ranking if a domain strategy is absent or throws an exception.</li>
 * </ul>
 */
@Slf4j
@Component
public class SearchRelevanceRankingEngine {

    private final SearchRankingProperties rankingProperties;
    private final Map<SearchEntityType, DomainRankingStrategy> domainStrategies = new EnumMap<>(SearchEntityType.class);
    private final com.hyrrapp.search.ranking.config.SearchRankingConfigurationService configurationService;

    public SearchRelevanceRankingEngine() {
        this(new SearchRankingProperties(), List.of(), null);
    }

    public SearchRelevanceRankingEngine(SearchRankingProperties rankingProperties) {
        this(rankingProperties, List.of(), null);
    }

    public SearchRelevanceRankingEngine(
            SearchRankingProperties rankingProperties,
            List<DomainRankingStrategy> registeredStrategies) {
        this(rankingProperties, registeredStrategies, null);
    }

    @Autowired
    public SearchRelevanceRankingEngine(
            SearchRankingProperties rankingProperties,
            List<DomainRankingStrategy> registeredStrategies,
            @Autowired(required = false) com.hyrrapp.search.ranking.config.SearchRankingConfigurationService configurationService) {
        this.rankingProperties = rankingProperties != null ? rankingProperties : new SearchRankingProperties();
        this.configurationService = configurationService;
        if (registeredStrategies != null) {
            for (DomainRankingStrategy strategy : registeredStrategies) {
                if (strategy != null && strategy.getSupportedEntityType() != null) {
                    this.domainStrategies.put(strategy.getSupportedEntityType(), strategy);
                }
            }
        }
    }

    /**
     * Registers or replaces a domain-specific ranking strategy (for testing and Modules 26–28 extensions).
     */
    public void registerDomainStrategy(DomainRankingStrategy strategy) {
        if (strategy == null || strategy.getSupportedEntityType() == null) {
            throw new IllegalArgumentException("DomainRankingStrategy and its supportedEntityType must not be null");
        }
        if (strategy.getPolicyId() == null || strategy.getPolicyId().isBlank()) {
            throw new IllegalArgumentException("DomainRankingStrategy policyId must not be null or blank");
        }
        domainStrategies.put(strategy.getSupportedEntityType(), strategy);
    }

    /**
     * Returns the currently registered {@link DomainRankingStrategy} for the given entity type, if any.
     */
    public java.util.Optional<DomainRankingStrategy> getRegisteredStrategy(SearchEntityType entityType) {
        if (entityType == null) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.ofNullable(domainStrategies.get(entityType));
    }

    /**
     * Validates scores, applies the active baseline or domain ranking strategy, and orders candidates deterministically.
     */
    public <T> RankedDomainResult<T> rankDomainItems(
            SearchEntityType entityType,
            List<T> rawItems,
            ValidatedSearchCriteria criteria) {

        long startNanos = System.nanoTime();
        String baselinePolicyId = rankingProperties.getDefaultPolicyId();

        if (entityType == null) {
            throw new IllegalArgumentException("SearchEntityType is required for relevance ranking");
        }

        if (rawItems == null || rawItems.isEmpty()) {
            RankingExecutionDiagnosticsDto emptyDiag = RankingExecutionDiagnosticsDto.builder()
                    .entityType(entityType.getCode())
                    .policyId(baselinePolicyId)
                    .explicitSortPreserved(isExplicitNonRelevanceSort(criteria))
                    .eligibleCandidatesRanked(0)
                    .validScoreCount(0)
                    .missingOrInvalidScoreCount(0)
                    .skippedMalformedCandidateCount(0)
                    .fallbackApplied(false)
                    .durationMs(elapsedMs(startNanos))
                    .build();
            return RankedDomainResult.<T>builder()
                    .entityType(entityType)
                    .policyId(baselinePolicyId)
                    .rankedItems(List.of())
                    .rankedCandidates(List.of())
                    .diagnostics(emptyDiag)
                    .build();
        }

        double maxScore = rankingProperties.getMaxBoundedScore();
        List<RankingCandidate<T>> candidates = new ArrayList<>(rawItems.size());
        int validScoreCount = 0;
        int missingOrInvalidScoreCount = 0;
        int skippedMalformedCount = 0;
        int retrievalIndex = 0;

        // 1. Validate candidate identity and sanitize retrieval scores
        for (T item : rawItems) {
            if (item == null) {
                skippedMalformedCount++;
                continue;
            }
            Long entityId = extractEntityId(item);
            if (entityId == null || entityId <= 0) {
                skippedMalformedCount++;
                continue;
            }

            String canonicalId = SearchDocumentId.of(entityType, entityId).getValue();
            Double rawScore = extractRawScore(item);
            ValidatedRelevanceScore validatedScore = ValidatedRelevanceScore.evaluate(rawScore, maxScore);

            // Update DTO score in-place with the sanitized score (null when missing/invalid; never fabricated)
            applySanitizedScore(item, validatedScore.getSanitizedScore());

            if (validatedScore.isValidScore()) {
                validScoreCount++;
            } else {
                missingOrInvalidScoreCount++;
            }

            candidates.add(RankingCandidate.<T>builder()
                    .canonicalId(canonicalId)
                    .entityType(entityType)
                    .entityId(entityId)
                    .retrievalOrderIndex(retrievalIndex++)
                    .validatedScore(validatedScore)
                    .effectiveRankScore(validatedScore.getSanitizedScore())
                    .appliedPolicyId(baselinePolicyId)
                    .payload(item)
                    .build());
        }

        boolean explicitSort = isExplicitNonRelevanceSort(criteria);
        String activePolicyId = baselinePolicyId;
        boolean fallbackApplied = false;
        String fallbackReason = null;

        // 2. If explicit non-relevance sort is active (e.g., date_desc, salary_desc, title_asc),
        // preserve the explicit sort order without re-ranking by relevance score.
        if (explicitSort && rankingProperties.isPreserveExplicitSortOrder()) {
            List<T> preservedItems = candidates.stream().map(RankingCandidate::getPayload).toList();
            RankingExecutionDiagnosticsDto diag = RankingExecutionDiagnosticsDto.builder()
                    .entityType(entityType.getCode())
                    .policyId("EXPLICIT_SORT_PRESERVED")
                    .explicitSortPreserved(true)
                    .eligibleCandidatesRanked(candidates.size())
                    .validScoreCount(validScoreCount)
                    .missingOrInvalidScoreCount(missingOrInvalidScoreCount)
                    .skippedMalformedCandidateCount(skippedMalformedCount)
                    .fallbackApplied(false)
                    .durationMs(elapsedMs(startNanos))
                    .build();
            return RankedDomainResult.<T>builder()
                    .entityType(entityType)
                    .policyId("EXPLICIT_SORT_PRESERVED")
                    .rankedItems(preservedItems)
                    .rankedCandidates(List.copyOf(candidates))
                    .diagnostics(diag)
                    .build();
        }

        // 3. Apply registered DomainRankingStrategy if available for this entityType
        List<RankingCandidate<T>> workingCandidates = List.copyOf(candidates);
        DomainRankingStrategy strategy = domainStrategies.get(entityType);
        boolean rankingActive = isRankingEnabled();
        boolean strategyActive = isDomainStrategyEnabled(entityType);

        if (rankingActive && strategy != null && strategyActive) {
            try {
                List<RankingCandidate<T>> strategyResult = strategy.scoreCandidates(workingCandidates, criteria);
                if (strategyResult != null && strategyResult.size() == workingCandidates.size()) {
                    workingCandidates = sanitizeStrategyOutput(strategyResult, maxScore, strategy.getPolicyId());
                    activePolicyId = strategy.getPolicyId();
                } else {
                    fallbackApplied = true;
                    fallbackReason = "STRATEGY_RETURNED_MISMATCHED_CANDIDATE_COUNT";
                    log.warn("HUSP Ranking Strategy [{}] returned invalid candidate list for domain [{}]; falling back to [{}]",
                            strategy.getPolicyId(), entityType.getCode(), baselinePolicyId);
                }
            } catch (Exception ex) {
                if (!rankingProperties.isFallbackToRetrievalOrderOnStrategyFailure()) {
                    throw ex;
                }
                fallbackApplied = true;
                fallbackReason = "STRATEGY_EXECUTION_EXCEPTION";
                log.warn("HUSP Ranking Strategy [{}] threw exception for domain [{}]; falling back safely to [{}]",
                        strategy.getPolicyId(), entityType.getCode(), baselinePolicyId);
            }
        } else if (strategy != null && !strategyActive) {
            fallbackApplied = true;
            fallbackReason = "FEATURE_FLAG_DISABLED";
            log.info("HUSP Ranking Strategy [{}] is disabled via feature flag for domain [{}]; preserving baseline retrieval scores",
                    strategy.getPolicyId(), entityType.getCode());
        } else if (!rankingActive) {
            fallbackApplied = true;
            fallbackReason = "RANKING_DISABLED";
        }

        // 4. Deterministic relevance ordering & tie-breaking
        List<RankingCandidate<T>> sortedCandidates = new ArrayList<>(workingCandidates);
        if (rankingActive) {
            sortedCandidates.sort(buildDeterministicRelevanceComparator());
        }

        List<T> rankedItems = sortedCandidates.stream()
                .map(c -> {
                    applySanitizedScore(c.getPayload(), c.getEffectiveRankScore());
                    return c.getPayload();
                })
                .toList();

        RankingExecutionDiagnosticsDto diag = RankingExecutionDiagnosticsDto.builder()
                .entityType(entityType.getCode())
                .policyId(activePolicyId)
                .explicitSortPreserved(false)
                .eligibleCandidatesRanked(sortedCandidates.size())
                .validScoreCount(validScoreCount)
                .missingOrInvalidScoreCount(missingOrInvalidScoreCount)
                .skippedMalformedCandidateCount(skippedMalformedCount)
                .fallbackApplied(fallbackApplied)
                .fallbackReason(fallbackReason)
                .durationMs(elapsedMs(startNanos))
                .build();

        return RankedDomainResult.<T>builder()
                .entityType(entityType)
                .policyId(activePolicyId)
                .rankedItems(rankedItems)
                .rankedCandidates(List.copyOf(sortedCandidates))
                .diagnostics(diag)
                .build();
    }

    /**
     * Builds the canonical deterministic relevance comparator:
     * 1. Candidates with a valid finite non-negative rank score come BEFORE candidates with missing/invalid scores.
     * 2. Higher valid effectiveRankScore comes first (DESC).
     * 3. When both candidates have equal valid scores: canonical entityId ASC, then canonicalId ASC.
     * 4. When both candidates lack valid scores: preserve retrievalOrderIndex ASC, then entityId ASC.
     */
    public <T> Comparator<RankingCandidate<T>> buildDeterministicRelevanceComparator() {
        return (a, b) -> {
            boolean aValid = a.hasValidRankScore();
            boolean bValid = b.hasValidRankScore();
            if (aValid && !bValid) {
                return -1;
            }
            if (!aValid && bValid) {
                return 1;
            }
            if (aValid && bValid) {
                int scoreCmp = Double.compare(b.getEffectiveRankScore(), a.getEffectiveRankScore());
                if (scoreCmp != 0) {
                    return scoreCmp;
                }
                int idCmp = Long.compare(
                        a.getEntityId() != null ? a.getEntityId() : Long.MAX_VALUE,
                        b.getEntityId() != null ? b.getEntityId() : Long.MAX_VALUE
                );
                if (idCmp != 0) {
                    return idCmp;
                }
                return compareCanonicalIds(a.getCanonicalId(), b.getCanonicalId());
            }
            // Both lack valid scores -> preserve verified retrieval order index first, then entityId ASC
            int idxCmp = Integer.compare(a.getRetrievalOrderIndex(), b.getRetrievalOrderIndex());
            if (idxCmp != 0) {
                return idxCmp;
            }
            int idCmp = Long.compare(
                    a.getEntityId() != null ? a.getEntityId() : Long.MAX_VALUE,
                    b.getEntityId() != null ? b.getEntityId() : Long.MAX_VALUE
            );
            if (idCmp != 0) {
                return idCmp;
            }
            return compareCanonicalIds(a.getCanonicalId(), b.getCanonicalId());
        };
    }

    private <T> List<RankingCandidate<T>> sanitizeStrategyOutput(
            List<RankingCandidate<T>> rawStrategyOutput,
            double maxScore,
            String policyId) {

        List<RankingCandidate<T>> sanitized = new ArrayList<>(rawStrategyOutput.size());
        for (RankingCandidate<T> c : rawStrategyOutput) {
            if (c == null) continue;
            ValidatedRelevanceScore validated = ValidatedRelevanceScore.evaluate(c.getEffectiveRankScore(), maxScore);
            sanitized.add(c.toBuilder()
                    .effectiveRankScore(validated.getSanitizedScore())
                    .appliedPolicyId(policyId)
                    .build());
        }
        return List.copyOf(sanitized);
    }

    private boolean isExplicitNonRelevanceSort(ValidatedSearchCriteria criteria) {
        if (criteria == null) {
            return false;
        }
        SearchSortOption sortOpt = criteria.getSortOption();
        if (sortOpt != null) {
            return !sortOpt.isRelevanceSort();
        }
        String rawSort = criteria.getSort();
        return rawSort != null && !rawSort.isBlank()
                && !"relevance".equalsIgnoreCase(rawSort.trim())
                && !"_score".equalsIgnoreCase(rawSort.trim());
    }

    private Long extractEntityId(Object dto) {
        if (dto instanceof JobSearchResultDto j) return j.getId();
        if (dto instanceof CompanySearchResultDto c) return c.getId();
        if (dto instanceof CandidateSearchResultDto c) return c.getId();
        if (dto instanceof DocumentSearchResultDto d) return d.getId();
        return null;
    }

    private Double extractRawScore(Object dto) {
        if (dto instanceof JobSearchResultDto j) return j.getScore();
        if (dto instanceof CompanySearchResultDto c) return c.getScore();
        if (dto instanceof CandidateSearchResultDto c) return c.getScore();
        if (dto instanceof DocumentSearchResultDto d) return d.getScore();
        return null;
    }

    private void applySanitizedScore(Object dto, Double sanitizedScore) {
        if (dto instanceof JobSearchResultDto j) j.setScore(sanitizedScore);
        else if (dto instanceof CompanySearchResultDto c) c.setScore(sanitizedScore);
        else if (dto instanceof CandidateSearchResultDto c) c.setScore(sanitizedScore);
        else if (dto instanceof DocumentSearchResultDto d) d.setScore(sanitizedScore);
    }

    private int compareCanonicalIds(String a, String b) {
        String safeA = a != null ? a : "";
        String safeB = b != null ? b : "";
        return safeA.compareTo(safeB);
    }

    private boolean isRankingEnabled() {
        if (configurationService != null) {
            return configurationService.isRankingEnabled();
        }
        return rankingProperties.isEnabled();
    }

    private boolean isDomainStrategyEnabled(SearchEntityType entityType) {
        if (configurationService != null) {
            return switch (entityType) {
                case CANDIDATE -> configurationService.isCandidateRankingEnabled();
                case JOB -> configurationService.isJobRankingEnabled();
                case COMPANY -> configurationService.isCompanyRankingEnabled();
                case DOCUMENT -> configurationService.isDocumentRankingEnabled();
                default -> true;
            };
        }
        if (rankingProperties.getFeatureFlags() != null) {
            return switch (entityType) {
                case CANDIDATE -> rankingProperties.getFeatureFlags().isCandidateRankingEnabled();
                case JOB -> rankingProperties.getFeatureFlags().isJobRankingEnabled();
                case COMPANY -> rankingProperties.getFeatureFlags().isCompanyRankingEnabled();
                case DOCUMENT -> rankingProperties.getFeatureFlags().isDocumentRankingEnabled();
                default -> true;
            };
        }
        return true;
    }

    private long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }
}

