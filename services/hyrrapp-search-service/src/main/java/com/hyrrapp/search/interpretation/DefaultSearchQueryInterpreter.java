package com.hyrrapp.search.interpretation;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

/**
 * Default implementation of {@link SearchQueryInterpreter} (Module 21).
 *
 * <p>Coordinates {@link GovernedSynonymDictionary} and {@link TypoRecoveryEngine} with
 * bounded resource limits while preserving the caller's original normalized query intent.
 */
@Slf4j
@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class DefaultSearchQueryInterpreter implements SearchQueryInterpreter {

    private final SearchQueryInterpretationProperties properties;
    private final GovernedSynonymDictionary synonymDictionary;
    private final TypoRecoveryEngine typoRecoveryEngine;

    public DefaultSearchQueryInterpreter() {
        this(
                new SearchQueryInterpretationProperties(),
                new GovernedSynonymDictionary(),
                new TypoRecoveryEngine()
        );
    }

    @Override
    public InterpretedSearchQuery interpret(
            NormalizedSearchQuery normalizedQuery,
            Collection<SearchEntityType> requestedEntities) {

        if (normalizedQuery == null || !normalizedQuery.isValidSearchable()) {
            throw new IllegalArgumentException("Cannot interpret a null or unsearchable NormalizedSearchQuery");
        }

        if (!properties.isEnabled()) {
            return InterpretedSearchQuery.originalOnly(
                    normalizedQuery,
                    QueryInterpretationOutcome.DISABLED_BY_CONFIG
            );
        }

        // 1. Single-pass governed synonym expansion
        List<String> synonymAlternatives = List.of();
        List<String> appliedRuleIds = List.of();
        if (properties.isSynonymsEnabled()) {
            GovernedSynonymDictionary.SynonymExpansionResult synResult = synonymDictionary.expand(
                    normalizedQuery,
                    requestedEntities,
                    properties.getMaxSynonymAlternatives()
            );
            synonymAlternatives = synResult.alternatives();
            appliedRuleIds = synResult.appliedRuleIds();
        }

        // 2. Conservative typographical recovery (only on original tokens; never recursively on synonyms)
        List<TypoRecoveryCandidate> typoCandidates = List.of();
        List<String> fuzzyTokens = List.of();
        if (properties.isTypoRecoveryEnabled()) {
            typoCandidates = typoRecoveryEngine.recoverTypos(
                    normalizedQuery,
                    properties.getMinTypoTokenLength(),
                    properties.getMaxEditDistance(),
                    properties.getMaxTypoCandidates()
            );
            fuzzyTokens = typoRecoveryEngine.findFuzzyEligibleTokens(
                    normalizedQuery,
                    properties.getMinTypoTokenLength()
            );
        }

        boolean hasSynonyms = !synonymAlternatives.isEmpty();
        boolean hasTypos = !typoCandidates.isEmpty();

        QueryInterpretationOutcome outcome;
        if (hasSynonyms && hasTypos) {
            outcome = QueryInterpretationOutcome.SYNONYM_AND_TYPO_EXPANDED;
        } else if (hasSynonyms) {
            outcome = QueryInterpretationOutcome.SYNONYM_EXPANDED;
        } else if (hasTypos) {
            outcome = QueryInterpretationOutcome.TYPO_RECOVERED;
        } else {
            outcome = QueryInterpretationOutcome.ORIGINAL_ONLY;
        }

        log.debug("HUSP Query Interpretation [outcome={}, synonymCount={}, typoCandidateCount={}]",
                outcome, synonymAlternatives.size(), typoCandidates.size());

        return InterpretedSearchQuery.builder()
                .originalNormalizedQuery(normalizedQuery)
                .synonymAlternatives(synonymAlternatives)
                .typoRecoveryCandidates(typoCandidates)
                .appliedSynonymRuleIds(appliedRuleIds)
                .fuzzyEligibleTokens(fuzzyTokens)
                .outcome(outcome)
                .build();
    }
}

