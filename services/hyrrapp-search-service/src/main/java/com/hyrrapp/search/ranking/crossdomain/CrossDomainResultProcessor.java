package com.hyrrapp.search.ranking.crossdomain;

import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.orchestration.UniversalSearchHitDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Universal Cross-Domain Result Processor (Module 29).
 *
 * <p>Orchestrates the 3-stage cross-domain pipeline:
 * <ol>
 *   <li><b>Identity-Based Deduplication:</b> Strips redundant representations of the identical
 *       canonical entity (keyed strictly by {@code canonicalId}) while preserving distinct entities.</li>
 *   <li><b>Cross-Domain Sorting & Interleaving:</b> Applies deterministic Round-Robin Rank-Priority
 *       Interleaving for relevance queries, or shared-field sorting for explicit sort options.</li>
 *   <li><b>Deterministic Diversification:</b> Dampens domain bursts and organization repetition
 *       for multi-domain relevance queries without overriding explicit sorts or single-domain queries.</li>
 * </ol>
 */
@Component
public class CrossDomainResultProcessor {

    private final CrossDomainDeduplicator deduplicator;
    private final CrossDomainDiversifier diversifier;
    private final com.hyrrapp.search.ranking.config.SearchRankingConfigurationService configurationService;

    public CrossDomainResultProcessor() {
        this(new CrossDomainDeduplicator(), new CrossDomainDiversifier(), null);
    }

    public CrossDomainResultProcessor(
            CrossDomainDeduplicator deduplicator,
            CrossDomainDiversifier diversifier) {
        this(deduplicator, diversifier, null);
    }

    @Autowired
    public CrossDomainResultProcessor(
            CrossDomainDeduplicator deduplicator,
            CrossDomainDiversifier diversifier,
            @Autowired(required = false)
            com.hyrrapp.search.ranking.config.SearchRankingConfigurationService configurationService) {
        this.deduplicator = deduplicator != null ? deduplicator : new CrossDomainDeduplicator();
        this.diversifier = diversifier != null ? diversifier : new CrossDomainDiversifier();
        this.configurationService = configurationService;
    }

    public record ProcessingResult(
            List<UniversalSearchHitDto> blendedHits,
            CrossDomainExecutionDiagnosticsDto diagnostics
    ) {}

    /**
     * Executes the cross-domain deduplication, ranking, and diversification pipeline.
     */
    public ProcessingResult process(
            List<UniversalSearchHitDto> allHits,
            SearchSortOption sortOption,
            int maxBlendedResults,
            int participatingDomainCount,
            Long effectiveTenantId) {

        if (allHits == null || allHits.isEmpty() || maxBlendedResults <= 0) {
            CrossDomainExecutionDiagnosticsDto emptyDiag = CrossDomainExecutionDiagnosticsDto.builder()
                    .policyId(CrossDomainScorePolicy.POLICY_ID)
                    .scoreComparabilityState(CrossDomainScorePolicy.SCORE_COMPATIBILITY_STATUS)
                    .initialHitCount(0)
                    .deduplicatedHitCount(0)
                    .duplicatesRemovedCount(0)
                    .diversificationApplied(false)
                    .diversificationSkippedReason("EMPTY_INPUT")
                    .itemsReorderedCount(0)
                    .finalBlendedCount(0)
                    .build();
            return new ProcessingResult(List.of(), emptyDiag);
        }

        boolean dedupEnabled = configurationService == null || configurationService.isCrossDomainDeduplicationEnabled();
        boolean divEnabled = configurationService == null || configurationService.isCrossDomainDiversificationEnabled();

        // Stage 1: Identity-based deduplication
        CrossDomainDeduplicator.DeduplicationResult dedupResult;
        if (dedupEnabled) {
            dedupResult = deduplicator.deduplicate(allHits, effectiveTenantId);
        } else {
            dedupResult = new CrossDomainDeduplicator.DeduplicationResult(allHits, allHits.size(), 0);
        }
        List<UniversalSearchHitDto> uniqueHits = new ArrayList<>(dedupResult.uniqueHits());

        // Stage 2: Cross-domain sorting & interleaving
        Comparator<UniversalSearchHitDto> comparator = buildBlendComparator(sortOption);
        uniqueHits.sort(comparator);

        // Stage 3: Deterministic diversification
        CrossDomainDiversifier.DiversificationResult divResult;
        if (divEnabled) {
            divResult = diversifier.diversify(
                    uniqueHits,
                    sortOption,
                    participatingDomainCount
            );
        } else {
            divResult = new CrossDomainDiversifier.DiversificationResult(uniqueHits, false, 0, "FEATURE_FLAG_DISABLED");
        }

        List<UniversalSearchHitDto> finalHits = divResult.diversifiedHits();
        if (finalHits.size() > maxBlendedResults) {
            finalHits = finalHits.subList(0, maxBlendedResults);
        }

        CrossDomainExecutionDiagnosticsDto diagnostics = CrossDomainExecutionDiagnosticsDto.builder()
                .policyId(CrossDomainScorePolicy.POLICY_ID)
                .scoreComparabilityState(CrossDomainScorePolicy.SCORE_COMPATIBILITY_STATUS)
                .initialHitCount(dedupResult.initialCount())
                .deduplicatedHitCount(dedupResult.uniqueHits().size())
                .duplicatesRemovedCount(dedupResult.duplicatesRemovedCount())
                .diversificationApplied(divResult.applied())
                .diversificationSkippedReason(divResult.skippedReason())
                .itemsReorderedCount(divResult.reorderedCount())
                .finalBlendedCount(finalHits.size())
                .build();

        return new ProcessingResult(List.copyOf(finalHits), diagnostics);
    }

    private Comparator<UniversalSearchHitDto> buildBlendComparator(SearchSortOption sortOption) {
        Comparator<UniversalSearchHitDto> tieBreakers = Comparator
                .comparingInt(UniversalSearchHitDto::getDomainPriority)
                .thenComparingInt(UniversalSearchHitDto::getDomainRank)
                .thenComparing(h -> h.getCanonicalId() != null ? h.getCanonicalId() : "");

        String sortKey = sortOption != null ? sortOption.getCanonicalKey() : "relevance";

        return switch (sortKey) {
            case "title_asc" -> Comparator.comparing(
                    (UniversalSearchHitDto h) -> h.getTitle() != null ? h.getTitle().toLowerCase(Locale.ROOT) : "\uffff"
            ).thenComparing(tieBreakers);
            case "title_desc" -> Comparator.comparing(
                    (UniversalSearchHitDto h) -> h.getTitle() != null ? h.getTitle().toLowerCase(Locale.ROOT) : ""
            ).reversed().thenComparing(tieBreakers);
            case "date_desc" -> Comparator.comparing(
                    (UniversalSearchHitDto h) -> h.getTimestamp() != null ? h.getTimestamp() : LocalDateTime.MIN
            ).reversed().thenComparing(tieBreakers);
            case "date_asc" -> Comparator.comparing(
                    (UniversalSearchHitDto h) -> h.getTimestamp() != null ? h.getTimestamp() : LocalDateTime.MAX
            ).thenComparing(tieBreakers);
            default ->
                // Deterministic Rank-Priority Interleaving (RPI)
                Comparator.comparingInt(UniversalSearchHitDto::getDomainRank)
                        .thenComparingInt(UniversalSearchHitDto::getDomainPriority)
                        .thenComparing(h -> h.getCanonicalId() != null ? h.getCanonicalId() : "");
        };
    }
}

