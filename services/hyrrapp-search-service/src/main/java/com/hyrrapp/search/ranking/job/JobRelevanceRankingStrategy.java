package com.hyrrapp.search.ranking.job;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.JobSearchResultDto;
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
 * Job and Recruitment Relevance Ranking Strategy (Module 27).
 *
 * <p>Extends the Module 25 shared {@link DomainRankingStrategy} contract exclusively for
 * {@link SearchEntityType#JOB}. Evaluates query-to-job relevance using only verified,
 * mapped job fields ({@code score}, {@code title}, {@code skills}, {@code department},
 * {@code location}, {@code workMode}, {@code employmentType}, {@code experienceLevel},
 * and {@code description}).
 *
 * <p>Core invariants:
 * <ul>
 *   <li>Measures query-to-job relevance only — never commercial promotion, employer brand desirability,
 *       compensation level ({@code salaryMin}/{@code salaryMax}), or popularity ({@code applicantCount}).</li>
 *   <li>Preserves lifecycle eligibility: any job with an explicit non-{@code ACTIVE} status cannot receive
 *       a valid relevance score.</li>
 *   <li>Never penalizes missing optional fields or awards completeness bonuses for having more fields populated.</li>
 *   <li>Never fabricates numeric relevance scores when the underlying retrieval score is missing or invalid.</li>
 * </ul>
 */
@Component
public class JobRelevanceRankingStrategy implements DomainRankingStrategy {

    public static final String POLICY_ID = "JOB_QUERY_RELEVANCE_V1";

    public static final double TITLE_PHRASE_MATCH_WEIGHT = 2.50d;
    public static final double TITLE_TOKEN_MATCH_WEIGHT = 1.00d;
    public static final double TITLE_SYNONYM_MATCH_WEIGHT = 0.75d;
    public static final double MAX_TITLE_MATCH_BOOST = 2.50d;

    public static final double PRIMARY_SKILL_MATCH_WEIGHT = 1.50d;
    public static final double SYNONYM_SKILL_MATCH_WEIGHT = 0.75d;
    public static final double MAX_SKILL_MATCH_BOOST = 4.50d;

    public static final double DEPARTMENT_ALIGNMENT_WEIGHT = 0.75d;
    public static final double LOCATION_OR_MODE_ALIGNMENT_WEIGHT = 0.50d;
    public static final double MAX_CONTEXTUAL_ALIGNMENT_BOOST = 1.25d;

    public static final double DESCRIPTION_MATCH_WEIGHT = 0.50d;
    public static final double MAX_BOUNDED_SCORE = 10_000.0d;

    public static final int MAX_FIELD_CHARS_ANALYZED = 256;
    public static final int MAX_DESCRIPTION_CHARS_ANALYZED = 1024;
    public static final int MAX_SKILLS_EVALUATED = 30;
    public static final int MAX_QUERY_TOKENS_EVALUATED = 12;

    @Override
    public SearchEntityType getSupportedEntityType() {
        return SearchEntityType.JOB;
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
            if (!(candidate.getPayload() instanceof JobSearchResultDto dto)) {
                scored.add(candidate.toBuilder().appliedPolicyId(POLICY_ID).build());
                continue;
            }

            JobScoreBreakdown breakdown = evaluateJob(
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
     * Evaluates a single job requisition's query relevance and returns an explainable {@link JobScoreBreakdown}.
     */
    public JobScoreBreakdown evaluateJob(
            JobSearchResultDto dto,
            ValidatedRelevanceScore validatedScore,
            ValidatedSearchCriteria criteria) {
        return evaluateJob(dto, validatedScore, extractQueryTermsContext(criteria));
    }

    private JobScoreBreakdown evaluateJob(
            JobSearchResultDto dto,
            ValidatedRelevanceScore validatedScore,
            QueryTermsContext queryContext) {

        Long jobId = dto != null ? dto.getId() : null;

        // 1. Lifecycle eligibility guard: non-ACTIVE jobs (e.g. CLOSED, ARCHIVED, DRAFT) must never receive relevance boosts
        if (dto != null && dto.getStatus() != null && !dto.getStatus().isBlank()
                && !"ACTIVE".equalsIgnoreCase(dto.getStatus().trim())) {
            return JobScoreBreakdown.builder()
                    .jobId(jobId)
                    .baseRetrievalScore(null)
                    .titleMatchBoost(0.0d)
                    .skillMatchBoost(0.0d)
                    .contextualAlignmentBoost(0.0d)
                    .descriptionMatchBoost(0.0d)
                    .compositeScore(null)
                    .matchQualityTier(JobMatchQualityTier.MISSING_OR_UNUSABLE_SCORE)
                    .matchedSkillCount(0)
                    .matchedTitleTokenCount(0)
                    .build();
        }

        // 2. Module 25/27 invariant: if retrieval score is missing or invalid, never fabricate a numeric score.
        if (validatedScore == null || !validatedScore.isValidScore() || validatedScore.getSanitizedScore() == null) {
            return JobScoreBreakdown.builder()
                    .jobId(jobId)
                    .baseRetrievalScore(null)
                    .titleMatchBoost(0.0d)
                    .skillMatchBoost(0.0d)
                    .contextualAlignmentBoost(0.0d)
                    .descriptionMatchBoost(0.0d)
                    .compositeScore(null)
                    .matchQualityTier(JobMatchQualityTier.MISSING_OR_UNUSABLE_SCORE)
                    .matchedSkillCount(0)
                    .matchedTitleTokenCount(0)
                    .build();
        }

        double baseScore = validatedScore.getSanitizedScore();
        if (dto == null || queryContext.isEmpty()) {
            return JobScoreBreakdown.builder()
                    .jobId(jobId)
                    .baseRetrievalScore(baseScore)
                    .titleMatchBoost(0.0d)
                    .skillMatchBoost(0.0d)
                    .contextualAlignmentBoost(0.0d)
                    .descriptionMatchBoost(0.0d)
                    .compositeScore(baseScore)
                    .matchQualityTier(JobMatchQualityTier.WEAK_OR_BROAD_MATCH)
                    .matchedSkillCount(0)
                    .matchedTitleTokenCount(0)
                    .build();
        }

        // 3. Evaluate Job Title Match (title)
        TitleEvalResult titleEval = evaluateTitleMatch(dto.getTitle(), queryContext);

        // 4. Evaluate Required Skills Match (attributes.skills)
        SkillEvalResult skillEval = evaluateSkillMatches(dto.getSkills(), queryContext);

        // 5. Evaluate Contextual Attribute Alignment (department, location, workMode, employmentType, experienceLevel)
        double contextualBoost = evaluateContextualAlignment(dto, queryContext);

        // 6. Evaluate Description Query Match (description, when present)
        double descriptionBoost = evaluateDescriptionMatch(dto.getDescription(), queryContext);

        double rawComposite = Math.min(
                MAX_BOUNDED_SCORE,
                baseScore + titleEval.boost + skillEval.boost + contextualBoost + descriptionBoost
        );
        double roundedComposite = Math.round(rawComposite * 10_000.0d) / 10_000.0d;

        JobMatchQualityTier tier = classifyMatchTier(
                titleEval.boost,
                skillEval.boost,
                contextualBoost,
                descriptionBoost
        );

        return JobScoreBreakdown.builder()
                .jobId(jobId)
                .baseRetrievalScore(baseScore)
                .titleMatchBoost(titleEval.boost)
                .skillMatchBoost(skillEval.boost)
                .contextualAlignmentBoost(contextualBoost)
                .descriptionMatchBoost(descriptionBoost)
                .compositeScore(roundedComposite)
                .matchQualityTier(tier)
                .matchedSkillCount(skillEval.matchedCount)
                .matchedTitleTokenCount(titleEval.matchedTokens)
                .build();
    }

    private TitleEvalResult evaluateTitleMatch(String rawTitle, QueryTermsContext queryContext) {
        String normalizedTitle = normalizeBoundedText(rawTitle, MAX_FIELD_CHARS_ANALYZED);
        if (normalizedTitle.isEmpty()) {
            return new TitleEvalResult(0.0d, 0);
        }

        int matchedTokens = 0;
        for (String token : queryContext.primaryTokens) {
            if (containsBoundedTerm(normalizedTitle, token)) {
                matchedTokens++;
            }
        }

        // Full normalized query phrase match in title (only when query has 2+ tokens or exact full title match,
        // or single-token query matching bounded word in title)
        if (!queryContext.normalizedPhrase.isEmpty()
                && containsBoundedTerm(normalizedTitle, queryContext.normalizedPhrase)) {
            return new TitleEvalResult(
                    TITLE_PHRASE_MATCH_WEIGHT,
                    Math.max(1, matchedTokens)
            );
        }

        if (matchedTokens > 0) {
            double tokenBoost = Math.min(2.00d, matchedTokens * TITLE_TOKEN_MATCH_WEIGHT);
            return new TitleEvalResult(tokenBoost, matchedTokens);
        }

        for (String syn : queryContext.synonymTerms) {
            if (containsBoundedTerm(normalizedTitle, syn)) {
                return new TitleEvalResult(TITLE_SYNONYM_MATCH_WEIGHT, 1);
            }
        }

        return new TitleEvalResult(0.0d, 0);
    }

    private SkillEvalResult evaluateSkillMatches(List<String> rawSkills, QueryTermsContext queryContext) {
        if (rawSkills == null || rawSkills.isEmpty()) {
            return new SkillEvalResult(0.0d, 0);
        }

        Set<String> normalizedJobSkills = new LinkedHashSet<>();
        int inspected = 0;
        for (String skill : rawSkills) {
            if (inspected >= MAX_SKILLS_EVALUATED) {
                break;
            }
            inspected++;
            String norm = normalizeBoundedText(skill, MAX_FIELD_CHARS_ANALYZED);
            if (!norm.isEmpty()) {
                normalizedJobSkills.add(norm);
            }
        }

        if (normalizedJobSkills.isEmpty()) {
            return new SkillEvalResult(0.0d, 0);
        }

        double boost = 0.0d;
        int matchedCount = 0;
        Set<String> creditedSkills = new LinkedHashSet<>();

        if (!queryContext.normalizedPhrase.isEmpty()
                && normalizedJobSkills.contains(queryContext.normalizedPhrase)) {
            boost += PRIMARY_SKILL_MATCH_WEIGHT;
            matchedCount++;
            creditedSkills.add(queryContext.normalizedPhrase);
        }

        for (String token : queryContext.primaryTokens) {
            if (normalizedJobSkills.contains(token) && creditedSkills.add(token)) {
                boost += PRIMARY_SKILL_MATCH_WEIGHT;
                matchedCount++;
            }
        }

        for (String syn : queryContext.synonymTerms) {
            if (normalizedJobSkills.contains(syn) && creditedSkills.add(syn)) {
                boost += SYNONYM_SKILL_MATCH_WEIGHT;
                matchedCount++;
            }
        }

        return new SkillEvalResult(Math.min(MAX_SKILL_MATCH_BOOST, boost), matchedCount);
    }

    private double evaluateContextualAlignment(JobSearchResultDto dto, QueryTermsContext queryContext) {
        double boost = 0.0d;

        String normDept = normalizeBoundedText(dto.getDepartment(), MAX_FIELD_CHARS_ANALYZED);
        if (!normDept.isEmpty()) {
            for (String token : queryContext.primaryTokens) {
                if (token.length() >= 2 && containsBoundedTerm(normDept, token)) {
                    boost += DEPARTMENT_ALIGNMENT_WEIGHT;
                    break;
                }
            }
        }

        String normLocation = normalizeBoundedText(dto.getLocation(), MAX_FIELD_CHARS_ANALYZED);
        String normWorkMode = normalizeBoundedText(dto.getWorkMode(), MAX_FIELD_CHARS_ANALYZED).replace('_', ' ');
        String normEmpType = normalizeBoundedText(dto.getEmploymentType(), MAX_FIELD_CHARS_ANALYZED).replace('_', ' ');
        String normExpLevel = normalizeBoundedText(dto.getExperienceLevel(), MAX_FIELD_CHARS_ANALYZED).replace('_', ' ');

        boolean matchedSecondaryContext = false;
        for (String token : queryContext.primaryTokens) {
            if (token.length() < 2) {
                continue;
            }
            if ((!normLocation.isEmpty() && containsBoundedTerm(normLocation, token))
                    || (!normWorkMode.isEmpty() && containsBoundedTerm(normWorkMode, token))
                    || (!normEmpType.isEmpty() && containsBoundedTerm(normEmpType, token))
                    || (!normExpLevel.isEmpty() && containsBoundedTerm(normExpLevel, token))) {
                matchedSecondaryContext = true;
                break;
            }
        }

        if (matchedSecondaryContext) {
            boost += LOCATION_OR_MODE_ALIGNMENT_WEIGHT;
        }

        return Math.min(MAX_CONTEXTUAL_ALIGNMENT_BOOST, boost);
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

    private JobMatchQualityTier classifyMatchTier(
            double titleBoost,
            double skillBoost,
            double contextualBoost,
            double descriptionBoost) {
        if (titleBoost >= 2.00d || skillBoost >= PRIMARY_SKILL_MATCH_WEIGHT) {
            return JobMatchQualityTier.STRONG_QUERY_MATCH;
        }
        if (titleBoost > 0.0d || skillBoost > 0.0d || contextualBoost > 0.0d || descriptionBoost > 0.0d) {
            return JobMatchQualityTier.PARTIAL_QUERY_MATCH;
        }
        return JobMatchQualityTier.WEAK_OR_BROAD_MATCH;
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

    private record SkillEvalResult(double boost, int matchedCount) {}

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

