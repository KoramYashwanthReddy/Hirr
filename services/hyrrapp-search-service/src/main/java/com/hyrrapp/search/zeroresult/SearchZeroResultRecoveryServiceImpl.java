package com.hyrrapp.search.zeroresult;

import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.zeroresult.SearchZeroResultDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Service implementation for HUSP Module 78 in Search Microservice.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchZeroResultRecoveryServiceImpl implements SearchZeroResultRecoveryService {

    private final DeterministicRecoveryAnalysisEngine analysisEngine;

    @Override
    public RecoveryAnalysisResponse analyzeUnsuccessfulSearch(RecoveryAnalysisRequest request, SearchPrincipal principal) {
        long startTime = System.currentTimeMillis();

        ZeroResultClassification classification = analysisEngine.classify(request);
        List<RecoveryRecommendationDto> recommendations = analysisEngine.analyzeAndRecommend(request, classification);

        String explanation;
        switch (classification) {
            case SEARCH_ERROR -> explanation = "The search service encountered an operational disruption. Recommendations focus on verifying query syntax.";
            case INVALID_QUERY -> explanation = "The query could not be executed due to syntax or quotation formatting issues.";
            case FILTERED_OUT -> explanation = "Active filters eliminated all candidate matches. Relaxing one or more filters will restore results.";
            case ZERO_RESULTS -> explanation = "No results matched your search criteria. Review suggested keyword, skill, and location alternatives.";
            case LOW_RESULTS -> explanation = "Search returned fewer results than typical (" + (request != null ? request.getTotalResults() : 0) + " found). Explore optional broadenings.";
            case NO_RECOVERY_REQUIRED -> explanation = "Search returned sufficient matching results.";
            default -> explanation = "Search evaluation complete.";
        }

        long duration = System.currentTimeMillis() - startTime;

        return RecoveryAnalysisResponse.builder()
                .originalQuery(request != null ? request.getQuery() : "")
                .domain(request != null ? request.getDomain() : "JOB")
                .totalResults(request != null ? request.getTotalResults() : 0)
                .classification(classification)
                .isRecoveryAvailable(!recommendations.isEmpty())
                .recommendations(recommendations)
                .totalRecommendations(recommendations.size())
                .explanation(explanation)
                .analysisDurationMs(duration)
                .build();
    }

    @Override
    public RecoveryPreviewResponse previewAlternativeQuery(RecoveryPreviewRequest request, SearchPrincipal principal) {
        return analysisEngine.generatePreview(request);
    }

    @Override
    public void recordRecoveryAction(RecordRecoveryActionRequest request, SearchPrincipal principal) {
        if (request == null) return;
        Long userId = principal != null ? principal.getId() : null;
        log.info("Recorded applied search recovery action [{}] in Search Service for user {}",
                request.getSelectedRecommendationId(), userId);
    }

    @Override
    public ZeroResultRecoveryConfig getConfiguration(SearchPrincipal principal) {
        return ZeroResultRecoveryConfig.builder()
                .lowResultThreshold(3)
                .maxRecommendations(5)
                .skillRelaxationEnabled(true)
                .locationExpansionEnabled(true)
                .experienceBroadeningEnabled(true)
                .booleanSimplificationEnabled(true)
                .nlpRefinementEnabled(true)
                .build();
    }
}

