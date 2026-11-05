package com.hyrrapp.search.ranking.candidate;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.CandidateSearchResultDto;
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
 * People and Candidate Relevance Ranking Strategy (Module 26).
 *
 * <p>Extends the Module 25 shared {@link DomainRankingStrategy} contract exclusively for
 * {@link SearchEntityType#CANDIDATE}. Evaluates query-to-candidate relevance using only
 * verified, non-sensitive candidate search fields ({@code score}, {@code skills},
 * {@code headline}, and {@code location}).
 *
 * <p>Privacy and fairness invariants:
 * <ul>
 *   <li>Never uses {@code fullName}, {@code avatarUrl}, {@code userId}, {@code currentCompany},
 *       or any protected/demographic attribute as a ranking boost.</li>
 *   <li>Never awards artificial completeness bonuses for having more populated optional fields.</li>
 *   <li>Never penalizes missing optional fields ({@code skills}, {@code headline}, {@code location}).</li>
 *   <li>Never fabricates numeric relevance scores when the underlying retrieval score is missing or invalid.</li>
 * </ul>
 */
@Component
public class CandidateRelevanceRankingStrategy implements DomainRankingStrategy {

    public static final String POLICY_ID = "CANDIDATE_QUERY_RELEVANCE_V1";

    public static final double PRIMARY_SKILL_MATCH_WEIGHT = 1.50d;
    public static final double SYNONYM_SKILL_MATCH_WEIGHT = 0.75d;
    public static final double MAX_SKILL_MATCH_BOOST = 4.50d;

    public static final double HEADLINE_PHRASE_MATCH_WEIGHT = 2.00d;
    public static final double HEADLINE_TOKEN_MATCH_WEIGHT = 0.75d;
    public static final double MAX_HEADLINE_MATCH_BOOST = 2.00d;

    public static final double LOCATION_ALIGNMENT_WEIGHT = 0.50d;
    public static final double MAX_BOUNDED_SCORE = 10_000.0d;

    public static final int MAX_FIELD_CHARS_ANALYZED = 256;
    public static final int MAX_SKILLS_EVALUATED = 30;
    public static final int MAX_QUERY_TOKENS_EVALUATED = 12;

    @Override
    public SearchEntityType getSupportedEntityType() {
        return SearchEntityType.CANDIDATE;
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
            if (!(candidate.getPayload() instanceof CandidateSearchResultDto dto)) {
                scored.add(candidate.toBuilder().appliedPolicyId(POLICY_ID).build());
                continue;
            }

            CandidateScoreBreakdown breakdown = evaluateCandidate(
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
     * Evaluates a single candidate's query relevance and returns an auditable {@link CandidateScoreBreakdown}.
     */
    public CandidateScoreBreakdown evaluateCandidate(
            CandidateSearchResultDto dto,
            ValidatedRelevanceScore validatedScore,
            ValidatedSearchCriteria criteria) {
        return evaluateCandidate(dto, validatedScore, extractQueryTermsContext(criteria));
    }

    private CandidateScoreBreakdown evaluateCandidate(
            CandidateSearchResultDto dto,
            ValidatedRelevanceScore validatedScore,
            QueryTermsContext queryContext) {

        Long candidateId = dto != null ? dto.getId() : null;

        // Module 25/26 invariant: if retrieval score is missing or invalid, never fabricate a numeric score.
        if (validatedScore == null || !validatedScore.isValidScore() || validatedScore.getSanitizedScore() == null) {
            return CandidateScoreBreakdown.builder()
                    .candidateId(candidateId)
                    .baseRetrievalScore(null)
                    .skillMatchBoost(0.0d)
                    .headlineMatchBoost(0.0d)
                    .locationMatchBoost(0.0d)
                    .compositeScore(null)
                    .matchQualityTier(CandidateMatchQualityTier.MISSING_OR_UNUSABLE_MATCH)
                    .matchedSkillCount(0)
                    .matchedHeadlineTokenCount(0)
                    .build();
        }

        double baseScore = validatedScore.getSanitizedScore();
        if (dto == null || queryContext.isEmpty()) {
            return CandidateScoreBreakdown.builder()
                    .candidateId(candidateId)
                    .baseRetrievalScore(baseScore)
                    .skillMatchBoost(0.0d)
                    .headlineMatchBoost(0.0d)
                    .locationMatchBoost(0.0d)
                    .compositeScore(baseScore)
                    .matchQualityTier(CandidateMatchQualityTier.WEAK_OR_BROAD_MATCH)
                    .matchedSkillCount(0)
                    .matchedHeadlineTokenCount(0)
                    .build();
        }

        // 1. Evaluate Exact Skill Matches (attributes.skills)
        SkillEvalResult skillEval = evaluateSkillMatches(dto.getSkills(), queryContext);

        // 2. Evaluate Professional Headline Alignment (attributes.headline)
        HeadlineEvalResult headlineEval = evaluateHeadlineMatch(dto.getHeadline(), queryContext);

        // 3. Evaluate Location Query Alignment (attributes.location)
        double locationBoost = evaluateLocationAlignment(dto.getLocation(), queryContext);

        double rawComposite = Math.min(
                MAX_BOUNDED_SCORE,
                baseScore + skillEval.boost + headlineEval.boost + locationBoost
        );
        double roundedComposite = Math.round(rawComposite * 10_000.0d) / 10_000.0d;

        CandidateMatchQualityTier tier = classifyMatchTier(
                skillEval.boost,
                headlineEval.boost,
                locationBoost
        );

        return CandidateScoreBreakdown.builder()
                .candidateId(candidateId)
                .baseRetrievalScore(baseScore)
                .skillMatchBoost(skillEval.boost)
                .headlineMatchBoost(headlineEval.boost)
                .locationMatchBoost(locationBoost)
                .compositeScore(roundedComposite)
                .matchQualityTier(tier)
                .matchedSkillCount(skillEval.matchedCount)
                .matchedHeadlineTokenCount(headlineEval.matchedTokens)
                .build();
    }

    private SkillEvalResult evaluateSkillMatches(List<String> rawSkills, QueryTermsContext queryContext) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return new SkillEvalResult(0.0d, 0);
        }

        Set<String> normalizedCandidateSkills = new LinkedHashSet<>();
        int inspected = 0;
        for (String skill : rawSkills) {
            if (inspected >= MAX_SKILLS_EVALUATED) {
                break;
            }
            inspected++;
            String norm = normalizeBoundedText(skill);
            if (!norm.isEmpty()) {
                normalizedCandidateSkills.add(norm);
            }
        }

        if (normalizedCandidateSkills.isEmpty()) {
            return new SkillEvalResult(0.0d, 0);
        }

        double boost = 0.0d;
        int matchedCount = 0;
        Set<String> creditedSkills = new LinkedHashSet<>();

        // Full normalized query phrase match against a multi-word skill (e.g. "spring boot", "machine learning")
        if (!queryContext.normalizedPhrase.isEmpty()
                && normalizedCandidateSkills.contains(queryContext.normalizedPhrase)) {
            boost += PRIMARY_SKILL_MATCH_WEIGHT;
            matchedCount++;
            creditedSkills.add(queryContext.normalizedPhrase);
        }

        // Individual normalized query token matches against candidate skills
        for (String token : queryContext.primaryTokens) {
            if (normalizedCandidateSkills.contains(token) && creditedSkills.add(token)) {
                boost += PRIMARY_SKILL_MATCH_WEIGHT;
                matchedCount++;
            }
        }

        // Governed synonym alternative matches against candidate skills
        for (String syn : queryContext.synonymTerms) {
            if (normalizedCandidateSkills.contains(syn) && creditedSkills.add(syn)) {
                boost += SYNONYM_SKILL_MATCH_WEIGHT;
                matchedCount++;
            }
        }

        return new SkillEvalResult(Math.min(MAX_SKILL_MATCH_BOOST, boost), matchedCount);
    }

    private HeadlineEvalResult evaluateHeadlineMatch(String rawHeadline, QueryTermsContext queryContext) {
        String normalizedHeadline = normalizeBoundedText(rawHeadline);
        if (normalizedHeadline.isEmpty()) {
            return new HeadlineEvalResult(0.0d, 0);
        }

        int matchedTokens = 0;
        for (String token : queryContext.primaryTokens) {
            if (containsBoundedTerm(normalizedHeadline, token)) {
                matchedTokens++;
            }
        }

        if (!queryContext.normalizedPhrase.isEmpty()
                && containsBoundedTerm(normalizedHeadline, queryContext.normalizedPhrase)) {
            return new HeadlineEvalResult(
                    HEADLINE_PHRASE_MATCH_WEIGHT,
                    Math.max(1, matchedTokens)
            );
        }

        if (matchedTokens > 0) {
            double tokenBoost = Math.min(1.50d, matchedTokens * HEADLINE_TOKEN_MATCH_WEIGHT);
            return new HeadlineEvalResult(tokenBoost, matchedTokens);
        }

        for (String syn : queryContext.synonymTerms) {
            if (containsBoundedTerm(normalizedHeadline, syn)) {
                return new HeadlineEvalResult(SYNONYM_SKILL_MATCH_WEIGHT, 1);
            }
        }

        return new HeadlineEvalResult(0.0d, 0);
    }

    private double evaluateLocationAlignment(String rawLocation, QueryTermsContext queryContext) {
        String normalizedLocation = normalizeBoundedText(rawLocation);
        if (normalizedLocation.isEmpty()) {
            return 0.0d;
        }
        for (String token : queryContext.primaryTokens) {
            if (token.length() >= 2 && containsBoundedTerm(normalizedLocation, token)) {
                return LOCATION_ALIGNMENT_WEIGHT;
            }
        }
        return 0.0d;
    }

    private CandidateMatchQualityTier classifyMatchTier(
            double skillBoost,
            double headlineBoost,
            double locationBoost) {
        if (skillBoost >= PRIMARY_SKILL_MATCH_WEIGHT || headlineBoost >= 1.50d) {
            return CandidateMatchQualityTier.STRONG_MATCH;
        }
        if (skillBoost > 0.0d || headlineBoost > 0.0d || locationBoost > 0.0d) {
            return CandidateMatchQualityTier.PARTIAL_MATCH;
        }
        return CandidateMatchQualityTier.WEAK_OR_BROAD_MATCH;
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
                rawPhrase = normalizeBoundedText(norm.getNormalizedMatchingQuery());
            }
            if (norm.getTokens() != null) {
                for (String token : norm.getTokens()) {
                    if (primaryTokens.size() >= MAX_QUERY_TOKENS_EVALUATED) {
                        break;
                    }
                    String clean = normalizeBoundedText(token);
                    if (!clean.isEmpty()) {
                        primaryTokens.add(clean);
                    }
                }
            }
        }

        if (rawPhrase.isEmpty() && criteria.getSanitizedQuery() != null) {
            rawPhrase = normalizeBoundedText(criteria.getSanitizedQuery());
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
                String cleanSyn = normalizeBoundedText(syn);
                if (!cleanSyn.isEmpty() && !primaryTokens.contains(cleanSyn) && !cleanSyn.equals(rawPhrase)) {
                    synonymTerms.add(cleanSyn);
                }
            }
        }

        return new QueryTermsContext(rawPhrase, List.copyOf(primaryTokens), List.copyOf(synonymTerms));
    }

    private static String normalizeBoundedText(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String trimmed = input.trim();
        if (trimmed.length() > MAX_FIELD_CHARS_ANALYZED) {
            trimmed = trimmed.substring(0, MAX_FIELD_CHARS_ANALYZED);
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

    private record SkillEvalResult(double boost, int matchedCount) {}

    private record HeadlineEvalResult(double boost, int matchedTokens) {}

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

