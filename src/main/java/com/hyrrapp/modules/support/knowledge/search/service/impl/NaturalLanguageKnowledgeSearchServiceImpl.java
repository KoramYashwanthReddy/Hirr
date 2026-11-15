package com.hyrrapp.modules.support.knowledge.search.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationRequest;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationResponse;
import com.hyrrapp.modules.support.ai.service.AiSupportService;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.knowledge.search.dto.NaturalLanguageSearchRequest;
import com.hyrrapp.modules.support.knowledge.search.dto.NaturalLanguageSearchResponse;
import com.hyrrapp.modules.support.knowledge.search.dto.SearchResultItemDto;
import com.hyrrapp.modules.support.knowledge.search.entity.KnowledgeSearchEventEntity;
import com.hyrrapp.modules.support.knowledge.search.repository.KnowledgeSearchEventRepository;
import com.hyrrapp.modules.support.knowledge.search.service.NaturalLanguageKnowledgeSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NaturalLanguageKnowledgeSearchServiceImpl implements NaturalLanguageKnowledgeSearchService {

    private static final Pattern STOP_WORDS = Pattern.compile("\\b(a|an|the|is|in|at|of|on|and|or|to|for|with|by|from|about|my|i|we|you|how|why|can|what|where)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern SANITIZE_QUERY = Pattern.compile("[^a-zA-Z0-9\\s\\-_]");

    private final SupportKnowledgeArticleRepository articleRepository;
    private final KnowledgeSearchEventRepository searchEventRepository;

    @Autowired(required = false)
    private AiSupportService aiSupportService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public NaturalLanguageSearchResponse searchArticles(
            NaturalLanguageSearchRequest request,
            String userId,
            String userRole,
            String companyId
    ) {
        long startTime = System.currentTimeMillis();
        String rawQuery = request.getQuery() != null ? request.getQuery().trim() : "";
        String normalizedQuery = SANITIZE_QUERY.matcher(rawQuery).replaceAll(" ").trim().replaceAll("\\s+", " ");

        log.info("Processing NL knowledge search for query length: {} from role: {}", normalizedQuery.length(), userRole);

        // 1. Role-based Allowed Visibility Scoping
        Set<String> allowedVisibilities = resolveAllowedVisibilities(userRole);

        // 2. AI-Assisted Query Interpretation (Query Expansion / Intent Extraction)
        boolean aiAssisted = false;
        String extractedIntent = "GENERAL_INQUIRY";
        Set<String> searchTokens = extractKeywords(normalizedQuery);

        if (aiSupportService != null && normalizedQuery.length() > 5) {
            try {
                ExecuteAiOperationRequest aiReq = ExecuteAiOperationRequest.builder()
                        .operationType("SEARCH_QUERY_EXPANSION")
                        .prompt("Analyze customer knowledge query: \"" + normalizedQuery + "\". Return JSON with intent (e.g. ACCOUNT_VERIFICATION, BILLING_ISSUE, TECHNICAL_ERROR) and keywords (array of strings).")
                        .dataClassification("INTERNAL")
                        .companyId(companyId)
                        .build();

                ExecuteAiOperationResponse aiRes = aiSupportService.executeOperation(aiReq, userId, userRole);
                if (aiRes != null && "SUCCESS".equalsIgnoreCase(aiRes.getExecutionStatus()) && aiRes.getContent() != null) {
                    JsonNode node = objectMapper.readTree(aiRes.getContent());
                    if (node.hasNonNull("intent")) {
                        extractedIntent = node.path("intent").asText("GENERAL_INQUIRY");
                    }
                    if (node.has("keywords") && node.get("keywords").isArray()) {
                        for (JsonNode kw : node.get("keywords")) {
                            searchTokens.add(kw.asText().toLowerCase());
                        }
                    }
                    aiAssisted = true;
                }
            } catch (Exception e) {
                log.warn("AI query expansion skipped or failed: {}. Falling back to deterministic search.", e.getMessage());
            }
        }

        // 3. Authoritative Candidate Retrieval from Database
        List<SupportKnowledgeArticleEntity> publishedArticles = articleRepository.findByLifecycleState("PUBLISHED");

        // 4. Relevance Ranking & Scoring
        List<ScoredArticle> scoredArticles = new ArrayList<>();
        for (SupportKnowledgeArticleEntity article : publishedArticles) {
            // Visibility Check
            if (!allowedVisibilities.contains(article.getVisibilityScope())) {
                continue;
            }
            // Category Filter Check
            if (request.getCategoryId() != null && !request.getCategoryId().isBlank() &&
                    !request.getCategoryId().equalsIgnoreCase(article.getPrimaryCategory())) {
                continue;
            }
            // Scope isolation check
            if ("COMPANY".equalsIgnoreCase(article.getScopeType()) &&
                    article.getScopeId() != null && companyId != null &&
                    !article.getScopeId().equalsIgnoreCase(companyId)) {
                continue;
            }

            double score = computeRelevanceScore(article, normalizedQuery, searchTokens);
            if (score > 0.05) { // Minimum relevance threshold
                String explanation = generateMatchExplanation(article, searchTokens, normalizedQuery);
                scoredArticles.add(new ScoredArticle(article, score, explanation));
            }
        }

        // Sort descending by relevance score
        scoredArticles.sort((a, b) -> Double.compare(b.score, a.score));

        // 5. Pagination
        int page = Math.max(0, request.getPage());
        int size = Math.max(1, Math.min(request.getSize(), 50));
        int fromIndex = Math.min(page * size, scoredArticles.size());
        int toIndex = Math.min(fromIndex + size, scoredArticles.size());

        List<SearchResultItemDto> pagedResults = scoredArticles.subList(fromIndex, toIndex).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());

        long executionTime = System.currentTimeMillis() - startTime;

        // 6. Record Privacy-Preserved Search Event
        try {
            String queryHash = hashQuery(normalizedQuery);
            String preview = normalizedQuery.length() > 40 ? normalizedQuery.substring(0, 40) + "..." : normalizedQuery;
            String topArticle = !pagedResults.isEmpty() ? pagedResults.get(0).getArticleId() : null;

            KnowledgeSearchEventEntity event = KnowledgeSearchEventEntity.builder()
                    .eventId("SE-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase())
                    .userId(userId)
                    .userRole(userRole)
                    .companyId(companyId)
                    .anonymizedQueryHash(queryHash)
                    .sanitizedQueryPreview(preview)
                    .extractedIntent(extractedIntent)
                    .contextType(request.getContextType() != null ? request.getContextType() : "HELP_CENTER_SEARCH")
                    .resultCount(scoredArticles.size())
                    .topArticleId(topArticle)
                    .aiAssisted(aiAssisted)
                    .executionTimeMs(executionTime)
                    .build();

            searchEventRepository.save(event);
        } catch (Exception e) {
            log.warn("Failed to persist search analytics event: {}", e.getMessage());
        }

        return NaturalLanguageSearchResponse.builder()
                .query(normalizedQuery)
                .extractedIntent(extractedIntent)
                .aiAssisted(aiAssisted)
                .totalResults(scoredArticles.size())
                .page(page)
                .size(size)
                .results(pagedResults)
                .executionTimeMs(executionTime)
                .build();
    }

    private double computeRelevanceScore(SupportKnowledgeArticleEntity article, String fullQuery, Set<String> tokens) {
        double score = 0.0;
        String title = article.getTitle() != null ? article.getTitle().toLowerCase() : "";
        String summary = article.getSummary() != null ? article.getSummary().toLowerCase() : "";
        String content = article.getContent() != null ? article.getContent().toLowerCase() : "";
        String category = article.getPrimaryCategory() != null ? article.getPrimaryCategory().toLowerCase() : "";
        String tags = article.getTagsCsv() != null ? article.getTagsCsv().toLowerCase() : "";

        // Exact full-query phrase match boosts
        if (title.contains(fullQuery.toLowerCase())) {
            score += 0.50;
        }
        if (summary.contains(fullQuery.toLowerCase())) {
            score += 0.30;
        }

        // Tokenized matches
        int matchedTokens = 0;
        for (String token : tokens) {
            if (token.length() < 2) continue;
            boolean hit = false;
            if (title.contains(token)) {
                score += 0.20;
                hit = true;
            }
            if (summary.contains(token)) {
                score += 0.15;
                hit = true;
            }
            if (tags.contains(token)) {
                score += 0.15;
                hit = true;
            }
            if (category.contains(token)) {
                score += 0.10;
                hit = true;
            }
            if (content.contains(token)) {
                score += 0.05;
                hit = true;
            }
            if (hit) matchedTokens++;
        }

        // Normalized coverage boost
        if (!tokens.isEmpty()) {
            double coverage = (double) matchedTokens / tokens.size();
            score += (coverage * 0.20);
        }

        return Math.min(1.0, score);
    }

    private String generateMatchExplanation(SupportKnowledgeArticleEntity article, Set<String> tokens, String query) {
        String title = article.getTitle() != null ? article.getTitle().toLowerCase() : "";
        if (title.contains(query.toLowerCase())) {
            return "Exact phrase match in article title.";
        }
        List<String> matched = new ArrayList<>();
        for (String t : tokens) {
            if (t.length() > 2 && title.contains(t)) {
                matched.add(t);
            }
        }
        if (!matched.isEmpty()) {
            return "Key terms matched: " + String.join(", ", matched.subList(0, Math.min(3, matched.size())));
        }
        if (article.getPrimaryCategory() != null && query.toLowerCase().contains(article.getPrimaryCategory().toLowerCase())) {
            return "Direct category affinity: " + article.getPrimaryCategory();
        }
        return "Topical relevance across summary and guide contents.";
    }

    private Set<String> extractKeywords(String input) {
        if (input == null || input.isBlank()) return new HashSet<>();
        String cleaned = STOP_WORDS.matcher(input.toLowerCase()).replaceAll(" ");
        Set<String> keywords = new HashSet<>();
        for (String part : cleaned.split("\\s+")) {
            if (part.length() >= 2) {
                keywords.add(part);
            }
        }
        return keywords;
    }

    private Set<String> resolveAllowedVisibilities(String role) {
        Set<String> visibilities = new HashSet<>();
        visibilities.add("PUBLIC"); // Everyone can read public

        if (role == null || role.isBlank() || "ROLE_ANONYMOUS".equalsIgnoreCase(role)) {
            return visibilities;
        }

        visibilities.add("REGISTERED_USERS");
        visibilities.add("AUTHENTICATED_CUSTOMERS");
        visibilities.add("AUTHENTICATED_USERS");

        String r = role.toUpperCase();
        boolean isCustomerCompanyAdmin = r.contains("COMPANY_ADMIN") && !r.contains("SUPER_ADMIN") && !r.contains("SUPPORT_ADMIN");
        if (!isCustomerCompanyAdmin && (r.contains("SUPPORT") || r.equals("ROLE_ADMIN") || r.contains("SUPER_ADMIN") || r.contains("SPECIALIST") || r.contains("LEAD") || r.contains("AUDITOR"))) {
            visibilities.add("INTERNAL_SUPPORT");
        }

        if (!isCustomerCompanyAdmin && (r.equals("ROLE_ADMIN") || r.contains("SUPER_ADMIN") || r.contains("SUPERADMIN") || r.contains("SUPPORT_ADMIN"))) {
            visibilities.add("RESTRICTED_ADMIN");
            visibilities.add("RESTRICTED_SPECIALISTS");
        }

        return visibilities;
    }

    private String hashQuery(String query) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(query.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            return "hash_" + query.hashCode();
        }
    }

    private SearchResultItemDto mapToDto(ScoredArticle scored) {
        SupportKnowledgeArticleEntity a = scored.article;
        List<String> tags = a.getTagsCsv() != null && !a.getTagsCsv().isBlank()
                ? Arrays.stream(a.getTagsCsv().split(",")).map(String::trim).collect(Collectors.toList())
                : List.of();

        return SearchResultItemDto.builder()
                .articleId(a.getArticleId())
                .slug(a.getSlug())
                .title(a.getTitle())
                .summary(a.getSummary())
                .primaryCategory(a.getPrimaryCategory())
                .tags(tags)
                .relevanceScore(Math.round(scored.score * 100.0) / 100.0)
                .matchExplanation(scored.explanation)
                .articleType(a.getArticleType())
                .estimatedReadTimeMinutes(a.getEstimatedReadTimeMinutes())
                .publishedAt(a.getPublishedAt())
                .build();
    }

    private static class ScoredArticle {
        final SupportKnowledgeArticleEntity article;
        final double score;
        final String explanation;

        ScoredArticle(SupportKnowledgeArticleEntity article, double score, String explanation) {
            this.article = article;
            this.score = score;
            this.explanation = explanation;
        }
    }
}

