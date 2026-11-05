package com.hyrrapp.search.ranking.document;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.DocumentSearchResultDto;
import com.hyrrapp.search.interpretation.InterpretedSearchQuery;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.ranking.DomainRankingStrategy;
import com.hyrrapp.search.ranking.RankingCandidate;
import com.hyrrapp.search.ranking.ValidatedRelevanceScore;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Recruitment Document and Content Relevance Ranking Strategy (Module 28).
 *
 * <p>Extends the Module 25 shared {@link DomainRankingStrategy} contract exclusively for
 * {@link SearchEntityType#DOCUMENT}. Evaluates query-to-document relevance using only verified,
 * mapped document fields ({@code score}, {@code title}, {@code documentCategory}, and
 * {@code originalFilename}).
 *
 * <p>Core invariants:
 * <ul>
 *   <li>Strict Tenant Isolation: Any candidate document whose tenant ID does not match the
 *       active authorized tenant context cannot receive a valid relevance score.</li>
 *   <li>Candidate Privacy: Absolutely never boosts based on candidate identity, PII,
 *       application status, or file storage metadata.</li>
 *   <li>Lifecycle Guard: Inactive documents ({@code isActive == false}) cannot receive a valid score.</li>
 *   <li>Never penalizes missing optional fields or awards completeness bonuses.</li>
 *   <li>Never fabricates numeric relevance scores when the underlying retrieval score is missing or invalid.</li>
 * </ul>
 */
@Component
public class DocumentRelevanceRankingStrategy implements DomainRankingStrategy {

    public static final String POLICY_ID = "DOCUMENT_QUERY_RELEVANCE_V1";

    public static final double TITLE_PHRASE_MATCH_WEIGHT = 2.50d;
    public static final double TITLE_TOKEN_MATCH_WEIGHT = 1.00d;
    public static final double TITLE_SYNONYM_MATCH_WEIGHT = 0.75d;
    public static final double MAX_TITLE_MATCH_BOOST = 2.50d;

    public static final double CATEGORY_MATCH_WEIGHT = 1.50d;
    public static final double FILENAME_MATCH_WEIGHT = 1.00d;
    public static final double MAX_BOUNDED_SCORE = 10_000.0d;

    public static final int MAX_FIELD_CHARS_ANALYZED = 256;
    public static final int MAX_QUERY_TOKENS_EVALUATED = 12;

    @Override
    public SearchEntityType getSupportedEntityType() {
        return SearchEntityType.DOCUMENT;
    }

    @Override
    public String getPolicyId() {
        return POLICY_ID;
    }

    @Override
    public <T> List<RankingCandidate<T>> scoreCandidates(
            List<RankingCandidate<T>> candidates,
            ValidatedSearchCriteria criteria) {

        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }

        QueryTermsContext queryContext = extractQueryTermsContext(criteria);
        Long effectiveTenantId = criteria != null ? criteria.getEffectiveTenantId() : null;
        List<RankingCandidate<T>> scored = new ArrayList<>(candidates.size());

        for (RankingCandidate<T> candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            if (!(candidate.getPayload() instanceof DocumentSearchResultDto dto)) {
                scored.add(candidate.toBuilder().appliedPolicyId(POLICY_ID).build());
                continue;
            }

            DocumentScoreBreakdown breakdown = evaluateDocument(
                    dto,
                    candidate.getValidatedScore(),
                    queryContext,
                    effectiveTenantId
            );

            scored.add(candidate.toBuilder()
                    .effectiveRankScore(breakdown.getCompositeScore())
                    .appliedPolicyId(POLICY_ID)
                    .build());
        }

        return List.copyOf(scored);
    }

    /**
     * Evaluates a single recruitment document's query relevance and returns an explainable {@link DocumentScoreBreakdown}.
     */
    public DocumentScoreBreakdown evaluateDocument(
            DocumentSearchResultDto dto,
            ValidatedRelevanceScore validatedScore,
            ValidatedSearchCriteria criteria) {
        Long tenantId = criteria != null ? criteria.getEffectiveTenantId() : null;
        return evaluateDocument(dto, validatedScore, extractQueryTermsContext(criteria), tenantId);
    }

    private DocumentScoreBreakdown evaluateDocument(
            DocumentSearchResultDto dto,
            ValidatedRelevanceScore validatedScore,
            QueryTermsContext queryContext,
            Long effectiveTenantId) {

        Long documentId = dto != null ? dto.getId() : null;

        // 1. Tenant boundary guard: cross-tenant documents must never receive a valid relevance score
        if (dto != null && effectiveTenantId != null && dto.getCompanyId() != null
                && !Objects.equals(effectiveTenantId, dto.getCompanyId())) {
            return DocumentScoreBreakdown.builder()
                    .documentId(documentId)
                    .baseRetrievalScore(null)
                    .titleMatchBoost(0.0d)
                    .categoryMatchBoost(0.0d)
                    .filenameMatchBoost(0.0d)
                    .compositeScore(null)
                    .matchQualityTier(DocumentMatchQualityTier.MISSING_OR_UNUSABLE_SCORE)
                    .matchedTitleTokenCount(0)
                    .build();
        }

        // 2. Lifecycle eligibility guard: inactive documents (isActive == false) must never receive relevance boosts
        if (dto != null && Boolean.FALSE.equals(dto.getIsActive())) {
            return DocumentScoreBreakdown.builder()
                    .documentId(documentId)
                    .baseRetrievalScore(null)
                    .titleMatchBoost(0.0d)
                    .categoryMatchBoost(0.0d)
                    .filenameMatchBoost(0.0d)
                    .compositeScore(null)
                    .matchQualityTier(DocumentMatchQualityTier.MISSING_OR_UNUSABLE_SCORE)
                    .matchedTitleTokenCount(0)
                    .build();
        }

        // 3. Module 25/28 invariant: if retrieval score is missing or invalid, never fabricate a numeric score.
        if (validatedScore == null || !validatedScore.isValidScore() || validatedScore.getSanitizedScore() == null) {
            return DocumentScoreBreakdown.builder()
                    .documentId(documentId)
                    .baseRetrievalScore(null)
                    .titleMatchBoost(0.0d)
                    .categoryMatchBoost(0.0d)
                    .filenameMatchBoost(0.0d)
                    .compositeScore(null)
                    .matchQualityTier(DocumentMatchQualityTier.MISSING_OR_UNUSABLE_SCORE)
                    .matchedTitleTokenCount(0)
                    .build();
        }

        double baseScore = validatedScore.getSanitizedScore();
        if (dto == null || queryContext.isEmpty()) {
            return DocumentScoreBreakdown.builder()
                    .documentId(documentId)
                    .baseRetrievalScore(baseScore)
                    .titleMatchBoost(0.0d)
                    .categoryMatchBoost(0.0d)
                    .filenameMatchBoost(0.0d)
                    .compositeScore(baseScore)
                    .matchQualityTier(DocumentMatchQualityTier.WEAK_OR_BROAD_MATCH)
                    .matchedTitleTokenCount(0)
                    .build();
        }

        // 4. Evaluate Title Match (title)
        TitleEvalResult titleEval = evaluateTitleMatch(dto.getTitle(), queryContext);

        // 5. Evaluate Category Match (documentCategory)
        double categoryBoost = evaluateCategoryMatch(dto.getDocumentCategory(), queryContext);

        // 6. Evaluate Filename Match (originalFilename)
        double filenameBoost = evaluateFilenameMatch(dto.getOriginalFilename(), queryContext);

        double rawComposite = Math.min(
                MAX_BOUNDED_SCORE,
                baseScore + titleEval.boost + categoryBoost + filenameBoost
        );
        double roundedComposite = Math.round(rawComposite * 10_000.0d) / 10_000.0d;

        DocumentMatchQualityTier tier = classifyMatchTier(
                titleEval.boost,
                categoryBoost,
                filenameBoost
        );

        return DocumentScoreBreakdown.builder()
                .documentId(documentId)
                .baseRetrievalScore(baseScore)
                .titleMatchBoost(titleEval.boost)
                .categoryMatchBoost(categoryBoost)
                .filenameMatchBoost(filenameBoost)
                .compositeScore(roundedComposite)
                .matchQualityTier(tier)
                .matchedTitleTokenCount(titleEval.matchedTokens)
                .build();
    }

    private TitleEvalResult evaluateTitleMatch(String rawTitle, QueryTermsContext queryContext) {
        String normTitle = normalizeBoundedText(rawTitle, MAX_FIELD_CHARS_ANALYZED);
        if (normTitle.isEmpty()) {
            return new TitleEvalResult(0.0d, 0);
        }

        // Exact phrase or complete title match
        if (!queryContext.normalizedPhrase.isEmpty()
                && (normTitle.equals(queryContext.normalizedPhrase)
                || containsBoundedTerm(normTitle, queryContext.normalizedPhrase))) {
            return new TitleEvalResult(TITLE_PHRASE_MATCH_WEIGHT, 1);
        }

        double tokenBoost = 0.0d;
        int matchedTokens = 0;

        for (String token : queryContext.primaryTokens) {
            if (token.length() < 2) {
                continue;
            }
            if (containsBoundedTerm(normTitle, token)) {
                tokenBoost += TITLE_TOKEN_MATCH_WEIGHT;
                matchedTokens++;
            }
        }

        if (tokenBoost < MAX_TITLE_MATCH_BOOST) {
            for (String syn : queryContext.synonymTerms) {
                if (syn.length() < 2) {
                    continue;
                }
                if (containsBoundedTerm(normTitle, syn)) {
                    tokenBoost += TITLE_SYNONYM_MATCH_WEIGHT;
                    matchedTokens++;
                    break;
                }
            }
        }

        return new TitleEvalResult(Math.min(MAX_TITLE_MATCH_BOOST, tokenBoost), matchedTokens);
    }

    private double evaluateCategoryMatch(String rawCategory, QueryTermsContext queryContext) {
        String normCat = normalizeBoundedText(rawCategory, MAX_FIELD_CHARS_ANALYZED).replace('_', ' ');
        if (normCat.isEmpty()) {
            return 0.0d;
        }

        for (String token : queryContext.primaryTokens) {
            if (token.length() >= 2 && containsBoundedTerm(normCat, token)) {
                return CATEGORY_MATCH_WEIGHT;
            }
        }

        for (String syn : queryContext.synonymTerms) {
            if (syn.length() >= 2 && containsBoundedTerm(normCat, syn)) {
                return CATEGORY_MATCH_WEIGHT;
            }
        }

        return 0.0d;
    }

    private double evaluateFilenameMatch(String rawFilename, QueryTermsContext queryContext) {
        String normFilename = normalizeBoundedText(rawFilename, MAX_FIELD_CHARS_ANALYZED).replace('_', ' ').replace('-', ' ');
        if (normFilename.isEmpty()) {
            return 0.0d;
        }

        for (String token : queryContext.primaryTokens) {
            if (token.length() >= 2 && containsBoundedTerm(normFilename, token)) {
                return FILENAME_MATCH_WEIGHT;
            }
        }

        return 0.0d;
    }

    private DocumentMatchQualityTier classifyMatchTier(
            double titleBoost,
            double categoryBoost,
            double filenameBoost) {
        if (titleBoost >= 2.00d || categoryBoost >= CATEGORY_MATCH_WEIGHT) {
            return DocumentMatchQualityTier.STRONG_QUERY_MATCH;
        }
        if (titleBoost > 0.0d || categoryBoost > 0.0d || filenameBoost > 0.0d) {
            return DocumentMatchQualityTier.PARTIAL_QUERY_MATCH;
        }
        return DocumentMatchQualityTier.WEAK_OR_BROAD_MATCH;
    }

    private QueryTermsContext extractQueryTermsContext(ValidatedSearchCriteria criteria) {
        if (criteria == null) {
            return QueryTermsContext.EMPTY;
        }

        String rawPhrase = "";
        Set<String> primaryTokens = new LinkedHashSet<>();
        Set<String> synonymTerms = new LinkedHashSet<>();

        NormalizedSearchQuery norm = criteria.getNormalizedQuery();
        if (norm != null) {
            if (norm.getNormalizedMatchingQuery() != null) {
                rawPhrase = normalizeBoundedText(norm.getNormalizedMatchingQuery(), MAX_FIELD_CHARS_ANALYZED);
            }
            if (norm.getTokens() != null) {
                for (String token : norm.getTokens()) {
                    if (primaryTokens.size() >= MAX_QUERY_TOKENS_EVALUATED) {
                        break;
                    }
                    String clean = normalizeBoundedText(token, MAX_FIELD_CHARS_ANALYZED);
                    if (!clean.isEmpty()) {
                        primaryTokens.add(clean);
                    }
                }
            }
        }

        if (rawPhrase.isEmpty() && criteria.getSanitizedQuery() != null) {
            rawPhrase = normalizeBoundedText(criteria.getSanitizedQuery(), MAX_FIELD_CHARS_ANALYZED);
            for (String part : rawPhrase.split("\\s+")) {
                if (primaryTokens.size() >= MAX_QUERY_TOKENS_EVALUATED) {
                    break;
                }
                if (!part.isBlank()) {
                    primaryTokens.add(part);
                }
            }
        }

        InterpretedSearchQuery interpreted = criteria.getInterpretedQuery();
        if (interpreted != null && interpreted.getSynonymAlternatives() != null) {
            for (String syn : interpreted.getSynonymAlternatives()) {
                if (synonymTerms.size() >= MAX_QUERY_TOKENS_EVALUATED) {
                    break;
                }
                String cleanSyn = normalizeBoundedText(syn, MAX_FIELD_CHARS_ANALYZED);
                if (!cleanSyn.isEmpty() && !primaryTokens.contains(cleanSyn) && !cleanSyn.equals(rawPhrase)) {
                    synonymTerms.add(cleanSyn);
                }
            }
        }

        return new QueryTermsContext(rawPhrase, List.copyOf(primaryTokens), List.copyOf(synonymTerms));
    }

    private static String normalizeBoundedText(String input, int maxChars) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String trimmed = input.trim();
        if (trimmed.length() > maxChars) {
            trimmed = trimmed.substring(0, maxChars);
        }
        return trimmed.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private static boolean containsBoundedTerm(String normalizedHaystack, String normalizedNeedle) {
        if (normalizedHaystack.isEmpty() || normalizedNeedle.isEmpty()) {
            return false;
        }
        if (normalizedHaystack.equals(normalizedNeedle)) {
            return true;
        }
        int idx = normalizedHaystack.indexOf(normalizedNeedle);
        while (idx != -1) {
            boolean leftBoundary = (idx == 0) || !Character.isLetterOrDigit(normalizedHaystack.charAt(idx - 1));
            int endIdx = idx + normalizedNeedle.length();
            boolean rightBoundary = (endIdx == normalizedHaystack.length())
                    || !Character.isLetterOrDigit(normalizedHaystack.charAt(endIdx));
            if (leftBoundary && rightBoundary) {
                return true;
            }
            idx = normalizedHaystack.indexOf(normalizedNeedle, idx + 1);
        }
        return false;
    }

    private record TitleEvalResult(double boost, int matchedTokens) {}

    private record QueryTermsContext(
            String normalizedPhrase,
            List<String> primaryTokens,
            List<String> synonymTerms) {

        static final QueryTermsContext EMPTY = new QueryTermsContext("", List.of(), List.of());

        boolean isEmpty() {
            return normalizedPhrase.isEmpty() && primaryTokens.isEmpty() && synonymTerms.isEmpty();
        }
    }
}

