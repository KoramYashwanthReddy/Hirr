package com.hyrrapp.search.ranking.company;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CompanySearchResultDto;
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
import java.util.Set;

/**
 * Company and Organization Relevance Ranking Strategy (Module 28).
 *
 * <p>Extends the Module 25 shared {@link DomainRankingStrategy} contract exclusively for
 * {@link SearchEntityType#COMPANY}. Evaluates query-to-company relevance using only verified,
 * mapped company fields ({@code score}, {@code name}, {@code industry}, {@code location},
 * and {@code description}).
 *
 * <p>Core invariants:
 * <ul>
 *   <li>Commercial Neutrality: Absolutely never awards relevance boosts based on company
 *       subscription tier, customer value, advertising/sponsorship, verified badge,
 *       or popularity ({@code activeJobsCount}).</li>
 *   <li>Lifecycle Eligibility Guard: Any company with an explicit non-{@code ACTIVE} status
 *       cannot receive a valid relevance score.</li>
 *   <li>Never penalizes missing optional fields or awards completeness bonuses.</li>
 *   <li>Never fabricates numeric relevance scores when the underlying retrieval score is missing or invalid.</li>
 * </ul>
 */
@Component
public class CompanyRelevanceRankingStrategy implements DomainRankingStrategy {

    public static final String POLICY_ID = "COMPANY_QUERY_RELEVANCE_V1";

    public static final double NAME_PHRASE_MATCH_WEIGHT = 2.50d;
    public static final double NAME_TOKEN_MATCH_WEIGHT = 1.00d;
    public static final double NAME_SYNONYM_MATCH_WEIGHT = 0.75d;
    public static final double MAX_NAME_MATCH_BOOST = 2.50d;

    public static final double PRIMARY_INDUSTRY_MATCH_WEIGHT = 1.50d;
    public static final double SYNONYM_INDUSTRY_MATCH_WEIGHT = 0.75d;
    public static final double MAX_INDUSTRY_MATCH_BOOST = 2.25d;

    public static final double LOCATION_ALIGNMENT_WEIGHT = 0.50d;
    public static final double DESCRIPTION_MATCH_WEIGHT = 0.50d;
    public static final double MAX_BOUNDED_SCORE = 10_000.0d;

    public static final int MAX_FIELD_CHARS_ANALYZED = 256;
    public static final int MAX_DESCRIPTION_CHARS_ANALYZED = 1024;
    public static final int MAX_QUERY_TOKENS_EVALUATED = 12;

    @Override
    public SearchEntityType getSupportedEntityType() {
        return SearchEntityType.COMPANY;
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
        List<RankingCandidate<T>> scored = new ArrayList<>(candidates.size());

        for (RankingCandidate<T> candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            if (!(candidate.getPayload() instanceof CompanySearchResultDto dto)) {
                scored.add(candidate.toBuilder().appliedPolicyId(POLICY_ID).build());
                continue;
            }

            CompanyScoreBreakdown breakdown = evaluateCompany(
                    dto,
                    candidate.getValidatedScore(),
                    queryContext
            );

            scored.add(candidate.toBuilder()
                    .effectiveRankScore(breakdown.getCompositeScore())
                    .appliedPolicyId(POLICY_ID)
                    .build());
        }

        return List.copyOf(scored);
    }

    /**
     * Evaluates a single company's query relevance and returns an explainable {@link CompanyScoreBreakdown}.
     */
    public CompanyScoreBreakdown evaluateCompany(
            CompanySearchResultDto dto,
            ValidatedRelevanceScore validatedScore,
            ValidatedSearchCriteria criteria) {
        return evaluateCompany(dto, validatedScore, extractQueryTermsContext(criteria));
    }

    private CompanyScoreBreakdown evaluateCompany(
            CompanySearchResultDto dto,
            ValidatedRelevanceScore validatedScore,
            QueryTermsContext queryContext) {

        Long companyId = dto != null ? dto.getId() : null;

        // 1. Lifecycle eligibility guard: non-ACTIVE companies (e.g. INACTIVE, SUSPENDED, PENDING) must never receive relevance boosts
        if (dto != null && dto.getStatus() != null && !dto.getStatus().isBlank()
                && !"ACTIVE".equalsIgnoreCase(dto.getStatus().trim())) {
            return CompanyScoreBreakdown.builder()
                    .companyId(companyId)
                    .baseRetrievalScore(null)
                    .nameMatchBoost(0.0d)
                    .industryMatchBoost(0.0d)
                    .locationMatchBoost(0.0d)
                    .descriptionMatchBoost(0.0d)
                    .compositeScore(null)
                    .matchQualityTier(CompanyMatchQualityTier.MISSING_OR_UNUSABLE_SCORE)
                    .matchedIndustryCount(0)
                    .matchedNameTokenCount(0)
                    .build();
        }

        // 2. Module 25/28 invariant: if retrieval score is missing or invalid, never fabricate a numeric score.
        if (validatedScore == null || !validatedScore.isValidScore() || validatedScore.getSanitizedScore() == null) {
            return CompanyScoreBreakdown.builder()
                    .companyId(companyId)
                    .baseRetrievalScore(null)
                    .nameMatchBoost(0.0d)
                    .industryMatchBoost(0.0d)
                    .locationMatchBoost(0.0d)
                    .descriptionMatchBoost(0.0d)
                    .compositeScore(null)
                    .matchQualityTier(CompanyMatchQualityTier.MISSING_OR_UNUSABLE_SCORE)
                    .matchedIndustryCount(0)
                    .matchedNameTokenCount(0)
                    .build();
        }

        double baseScore = validatedScore.getSanitizedScore();
        if (dto == null || queryContext.isEmpty()) {
            return CompanyScoreBreakdown.builder()
                    .companyId(companyId)
                    .baseRetrievalScore(baseScore)
                    .nameMatchBoost(0.0d)
                    .industryMatchBoost(0.0d)
                    .locationMatchBoost(0.0d)
                    .descriptionMatchBoost(0.0d)
                    .compositeScore(baseScore)
                    .matchQualityTier(CompanyMatchQualityTier.WEAK_OR_BROAD_MATCH)
                    .matchedIndustryCount(0)
                    .matchedNameTokenCount(0)
                    .build();
        }

        // 3. Evaluate Company Name Match (name)
        NameEvalResult nameEval = evaluateNameMatch(dto.getName(), queryContext);

        // 4. Evaluate Industry / Sector Match (industry)
        IndustryEvalResult industryEval = evaluateIndustryMatch(dto.getIndustry(), queryContext);

        // 5. Evaluate Location Alignment (location)
        double locationBoost = evaluateLocationAlignment(dto.getLocation(), queryContext);

        // 6. Evaluate Description Query Match (description, when present)
        double descriptionBoost = evaluateDescriptionMatch(dto.getDescription(), queryContext);

        double rawComposite = Math.min(
                MAX_BOUNDED_SCORE,
                baseScore + nameEval.boost + industryEval.boost + locationBoost + descriptionBoost
        );
        double roundedComposite = Math.round(rawComposite * 10_000.0d) / 10_000.0d;

        CompanyMatchQualityTier tier = classifyMatchTier(
                nameEval.boost,
                industryEval.boost,
                locationBoost,
                descriptionBoost
        );

        return CompanyScoreBreakdown.builder()
                .companyId(companyId)
                .baseRetrievalScore(baseScore)
                .nameMatchBoost(nameEval.boost)
                .industryMatchBoost(industryEval.boost)
                .locationMatchBoost(locationBoost)
                .descriptionMatchBoost(descriptionBoost)
                .compositeScore(roundedComposite)
                .matchQualityTier(tier)
                .matchedIndustryCount(industryEval.matchedCount)
                .matchedNameTokenCount(nameEval.matchedTokens)
                .build();
    }

    private NameEvalResult evaluateNameMatch(String rawName, QueryTermsContext queryContext) {
        String normName = normalizeBoundedText(rawName, MAX_FIELD_CHARS_ANALYZED);
        if (normName.isEmpty()) {
            return new NameEvalResult(0.0d, 0);
        }

        // Exact phrase or complete name match
        if (!queryContext.normalizedPhrase.isEmpty()
                && (normName.equals(queryContext.normalizedPhrase)
                || containsBoundedTerm(normName, queryContext.normalizedPhrase))) {
            return new NameEvalResult(NAME_PHRASE_MATCH_WEIGHT, 1);
        }

        double tokenBoost = 0.0d;
        int matchedTokens = 0;

        for (String token : queryContext.primaryTokens) {
            if (token.length() < 2) {
                continue;
            }
            if (containsBoundedTerm(normName, token)) {
                tokenBoost += NAME_TOKEN_MATCH_WEIGHT;
                matchedTokens++;
            }
        }

        if (tokenBoost < MAX_NAME_MATCH_BOOST) {
            for (String syn : queryContext.synonymTerms) {
                if (syn.length() < 2) {
                    continue;
                }
                if (containsBoundedTerm(normName, syn)) {
                    tokenBoost += NAME_SYNONYM_MATCH_WEIGHT;
                    matchedTokens++;
                    break;
                }
            }
        }

        return new NameEvalResult(Math.min(MAX_NAME_MATCH_BOOST, tokenBoost), matchedTokens);
    }

    private IndustryEvalResult evaluateIndustryMatch(String rawIndustry, QueryTermsContext queryContext) {
        String normIndustry = normalizeBoundedText(rawIndustry, MAX_FIELD_CHARS_ANALYZED);
        if (normIndustry.isEmpty()) {
            return new IndustryEvalResult(0.0d, 0);
        }

        double boost = 0.0d;
        int matchedCount = 0;

        for (String token : queryContext.primaryTokens) {
            if (token.length() < 2) {
                continue;
            }
            if (containsBoundedTerm(normIndustry, token)) {
                boost += PRIMARY_INDUSTRY_MATCH_WEIGHT;
                matchedCount++;
                break;
            }
        }

        if (boost < MAX_INDUSTRY_MATCH_BOOST) {
            for (String syn : queryContext.synonymTerms) {
                if (syn.length() < 2) {
                    continue;
                }
                if (containsBoundedTerm(normIndustry, syn)) {
                    boost += SYNONYM_INDUSTRY_MATCH_WEIGHT;
                    matchedCount++;
                    break;
                }
            }
        }

        return new IndustryEvalResult(Math.min(MAX_INDUSTRY_MATCH_BOOST, boost), matchedCount);
    }

    private double evaluateLocationAlignment(String rawLocation, QueryTermsContext queryContext) {
        String normLocation = normalizeBoundedText(rawLocation, MAX_FIELD_CHARS_ANALYZED);
        if (normLocation.isEmpty()) {
            return 0.0d;
        }

        for (String token : queryContext.primaryTokens) {
            if (token.length() >= 2 && containsBoundedTerm(normLocation, token)) {
                return LOCATION_ALIGNMENT_WEIGHT;
            }
        }

        return 0.0d;
    }

    private double evaluateDescriptionMatch(String rawDescription, QueryTermsContext queryContext) {
        String normDesc = normalizeBoundedText(rawDescription, MAX_DESCRIPTION_CHARS_ANALYZED);
        if (normDesc.isEmpty()) {
            return 0.0d;
        }

        for (String token : queryContext.primaryTokens) {
            if (token.length() >= 2 && containsBoundedTerm(normDesc, token)) {
                return DESCRIPTION_MATCH_WEIGHT;
            }
        }

        return 0.0d;
    }

    private CompanyMatchQualityTier classifyMatchTier(
            double nameBoost,
            double industryBoost,
            double locationBoost,
            double descriptionBoost) {
        if (nameBoost >= 2.00d || industryBoost >= PRIMARY_INDUSTRY_MATCH_WEIGHT) {
            return CompanyMatchQualityTier.STRONG_QUERY_MATCH;
        }
        if (nameBoost > 0.0d || industryBoost > 0.0d || locationBoost > 0.0d || descriptionBoost > 0.0d) {
            return CompanyMatchQualityTier.PARTIAL_QUERY_MATCH;
        }
        return CompanyMatchQualityTier.WEAK_OR_BROAD_MATCH;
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

    private record NameEvalResult(double boost, int matchedTokens) {}

    private record IndustryEvalResult(double boost, int matchedCount) {}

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

