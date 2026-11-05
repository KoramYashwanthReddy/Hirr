package com.hyrrapp.modules.search.zeroresult;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.zeroresult.SearchZeroResultDtos.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service implementation for HUSP Module 78 — Zero-Result Recovery and Alternative Query Recommendations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchZeroResultRecoveryServiceImpl implements SearchZeroResultRecoveryService {

    private final DeterministicRecoveryAnalysisEngine analysisEngine;
    private final SearchRecoveryAuditRepository auditRepository;

    @Override
    @Transactional
    public RecoveryAnalysisResponse analyzeUnsuccessfulSearch(RecoveryAnalysisRequest request, UserPrincipal principal) {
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

        // Persist audit record for analytics and recovery observability
        try {
            Long userId = principal != null ? principal.getId() : null;
            Long companyId = null;
            String originalQuery = request != null && request.getQuery() != null ? request.getQuery() : "";
            String domain = request != null && request.getDomain() != null ? request.getDomain() : "JOB";
            int resultCount = request != null ? request.getTotalResults() : 0;

            SearchRecoveryAudit audit = SearchRecoveryAudit.builder()
                    .userId(userId)
                    .companyId(companyId)
                    .searchDomain(domain)
                    .originalQuery(originalQuery)
                    .resultCount(resultCount)
                    .classification(classification.name())
                    .recommendationCount(recommendations.size())
                    .createdAt(LocalDateTime.now())
                    .build();

            auditRepository.save(audit);
        } catch (Exception ex) {
            log.warn("Non-fatal: Failed to persist search recovery audit record: {}", ex.getMessage());
        }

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
    public RecoveryPreviewResponse previewAlternativeQuery(RecoveryPreviewRequest request, UserPrincipal principal) {
        return analysisEngine.generatePreview(request);
    }

    @Override
    @Transactional
    public void recordRecoveryAction(RecordRecoveryActionRequest request, UserPrincipal principal) {
        if (request == null) return;
        try {
            Long userId = principal != null ? principal.getId() : null;
            Long companyId = null;

            SearchRecoveryAudit audit = SearchRecoveryAudit.builder()
                    .userId(userId)
                    .companyId(companyId)
                    .searchDomain(request.getDomain() != null ? request.getDomain() : "JOB")
                    .originalQuery(request.getOriginalQuery() != null ? request.getOriginalQuery() : "")
                    .resultCount(request.getResultCount())
                    .classification(request.getClassification() != null ? request.getClassification() : "ZERO_RESULTS")
                    .recommendationCount(1)
                    .selectedRecommendationId(request.getSelectedRecommendationId())
                    .selectedCategory(request.getSelectedCategory())
                    .appliedQuery(request.getAppliedQuery())
                    .createdAt(LocalDateTime.now())
                    .appliedAt(LocalDateTime.now())
                    .build();

            auditRepository.save(audit);
            log.info("Recorded applied search recovery action [{}] for user {}", request.getSelectedRecommendationId(), userId);
        } catch (Exception ex) {
            log.warn("Non-fatal: Failed to record search recovery application action: {}", ex.getMessage());
        }
    }

    @Override
    public ZeroResultRecoveryConfig getConfiguration(UserPrincipal principal) {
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
