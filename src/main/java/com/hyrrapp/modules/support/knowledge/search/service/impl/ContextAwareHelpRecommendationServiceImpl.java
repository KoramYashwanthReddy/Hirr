package com.hyrrapp.modules.support.knowledge.search.service.impl;

import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.knowledge.search.dto.*;
import com.hyrrapp.modules.support.knowledge.search.entity.KnowledgeRecommendationFeedbackEntity;
import com.hyrrapp.modules.support.knowledge.search.repository.KnowledgeRecommendationFeedbackRepository;
import com.hyrrapp.modules.support.knowledge.search.repository.KnowledgeSearchEventRepository;
import com.hyrrapp.modules.support.knowledge.search.service.ContextAwareHelpRecommendationService;
import com.hyrrapp.modules.support.knowledge.search.service.NaturalLanguageKnowledgeSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContextAwareHelpRecommendationServiceImpl implements ContextAwareHelpRecommendationService {

    private final NaturalLanguageKnowledgeSearchService searchService;
    private final SupportKnowledgeArticleRepository articleRepository;
    private final KnowledgeRecommendationFeedbackRepository feedbackRepository;
    private final KnowledgeSearchEventRepository searchEventRepository;

    @Override
    @Transactional(readOnly = true)
    public ContextualRecommendationResponse recommendHelpArticles(
            ContextualRecommendationRequest request,
            String userId,
            String userRole,
            String companyId
    ) {
        log.info("Generating contextual help recommendations for context: {} from user: {}", request.getContextType(), userId);

        String contextType = request.getContextType() != null ? request.getContextType().toUpperCase() : "GENERAL_SUPPORT";
        String combinedQuery = buildContextQuery(request);

        int limit = Math.max(1, Math.min(request.getLimit(), 10));

        NaturalLanguageSearchRequest searchReq = NaturalLanguageSearchRequest.builder()
                .query(combinedQuery.length() >= 2 ? combinedQuery : "help guide")
                .categoryId(request.getCategoryId())
                .contextType(contextType)
                .page(0)
                .size(limit)
                .build();

        NaturalLanguageSearchResponse searchRes = searchService.searchArticles(searchReq, userId, userRole, companyId);
        List<SearchResultItemDto> recs = searchRes.getResults();

        String contextualBasis = describeContextualBasis(contextType, request);

        return ContextualRecommendationResponse.builder()
                .contextType(contextType)
                .returnedCount(recs.size())
                .recommendations(recs)
                .contextualBasis(contextualBasis)
                .build();
    }

    @Override
    @Transactional
    public RecommendationFeedbackResponse submitFeedback(
            SubmitRecommendationFeedbackRequest request,
            String userId,
            String userRole,
            String companyId
    ) {
        log.info("Recording knowledge recommendation feedback for article: {} type: {}", request.getArticleId(), request.getFeedbackType());

        // Auditor Zero-Mutation Guard
        if (userRole != null && userRole.toUpperCase().contains("AUDITOR")) {
            log.warn("Auditor Zero-Mutation Guard: Auditor {} attempted recommendation feedback submission", userId);
            throw new org.springframework.security.access.AccessDeniedException("Auditors have strictly read-only access.");
        }

        String articleTitle = request.getArticleTitle();
        if (articleTitle == null || articleTitle.isBlank()) {
            articleTitle = articleRepository.findByArticleId(request.getArticleId())
                    .map(SupportKnowledgeArticleEntity::getTitle)
                    .orElse("Knowledge Base Article");
        }

        String feedbackId = "KFB-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        KnowledgeRecommendationFeedbackEntity feedback = KnowledgeRecommendationFeedbackEntity.builder()
                .feedbackId(feedbackId)
                .articleId(request.getArticleId())
                .articleTitle(articleTitle)
                .contextType(request.getContextType())
                .feedbackType(request.getFeedbackType().toUpperCase())
                .rating(request.getRating())
                .feedbackNotes(request.getFeedbackNotes())
                .actorUserId(userId)
                .actorRole(userRole)
                .companyId(companyId)
                .build();

        feedbackRepository.save(feedback);

        return RecommendationFeedbackResponse.builder()
                .feedbackId(feedbackId)
                .articleId(request.getArticleId())
                .contextType(request.getContextType())
                .feedbackType(request.getFeedbackType())
                .status("RECORDED")
                .createdAt(feedback.getCreatedAt() != null ? feedback.getCreatedAt() : java.time.LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public KnowledgeSearchMetricsResponse getSearchMetrics() {
        long totalSearches = searchEventRepository.count();
        long totalFeedbacks = feedbackRepository.count();
        long helpful = feedbackRepository.countByFeedbackType("HELPFUL");
        long deflected = feedbackRepository.countByFeedbackType("DEFLECTED_TICKET");

        double rate = totalFeedbacks > 0 ? ((double) deflected / totalFeedbacks) * 100.0 : 0.0;

        Map<String, Long> dist = new HashMap<>();
        dist.put("TICKET_CREATION", searchEventRepository.countByContextType("TICKET_CREATION"));
        dist.put("HELP_CENTER_SEARCH", searchEventRepository.countByContextType("HELP_CENTER_SEARCH"));
        dist.put("SUPPORT_DIAGNOSTICS", searchEventRepository.countByContextType("SUPPORT_DIAGNOSTICS"));

        return KnowledgeSearchMetricsResponse.builder()
                .totalSearches(totalSearches)
                .totalFeedbacks(totalFeedbacks)
                .totalHelpful(helpful)
                .totalDeflected(deflected)
                .deflectionRatePercentage(Math.round(rate * 10.0) / 10.0)
                .contextDistribution(dist)
                .build();
    }

    private String buildContextQuery(ContextualRecommendationRequest req) {
        StringBuilder sb = new StringBuilder();
        if (req.getSubject() != null && !req.getSubject().isBlank()) {
            sb.append(req.getSubject().trim()).append(" ");
        }
        if (req.getDescription() != null && !req.getDescription().isBlank()) {
            // Include first 150 chars of description to preserve query bounding
            String desc = req.getDescription().trim();
            if (desc.length() > 150) {
                desc = desc.substring(0, 150);
            }
            sb.append(desc);
        }
        return sb.toString().trim();
    }

    private String describeContextualBasis(String contextType, ContextualRecommendationRequest req) {
        switch (contextType) {
            case "TICKET_CREATION":
                return "Recommendations dynamically matched based on entered ticket subject and problem description.";
            case "TICKET_CATEGORY_SELECTION":
                return "Category-aligned help guides matched to support specialization: " + req.getCategoryId();
            case "SUPPORT_DIAGNOSTICS":
                return "Diagnostic troubleshooting guides matched to current error telemetry.";
            default:
                return "Topical matching based on active help center session.";
        }
    }
}

