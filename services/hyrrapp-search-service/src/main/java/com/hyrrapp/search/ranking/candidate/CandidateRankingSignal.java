package com.hyrrapp.search.ranking.candidate;

import java.util.Set;

/**
 * Registry of approved, verified query-to-candidate relevance signals for Module 26
 * ({@code SearchEntityType.CANDIDATE}).
 *
 * <p>Strictly excludes identity proxies ({@code fullName}, {@code avatarUrl}, {@code userId})
 * and protected or sensitive personal attributes.
 */
public enum CandidateRankingSignal {

    /**
     * Verified OpenSearch BM25 multi-field retrieval score or local projection lexical match score.
     */
    RETRIEVAL_BASE_SCORE(
            "score",
            "Verified retrieval relevance score from Module 20/25",
            true,
            10_000.0d
    ),

    /**
     * Exact normalized token/phrase match against the candidate's searchable skills list.
     */
    EXACT_SKILL_MATCH(
            "skills",
            "Normalized query token or synonym match against candidate skills (attributes.skills)",
            false,
            4.50d
    ),

    /**
     * Phrase or token alignment against the candidate's professional headline.
     */
    HEADLINE_ROLE_MATCH(
            "headline",
            "Normalized query phrase or token match against candidate professional headline (attributes.headline)",
            false,
            2.00d
    ),

    /**
     * Query token alignment against the candidate's geographic location.
     */
    LOCATION_QUERY_ALIGNMENT(
            "location",
            "Normalized query token alignment against candidate location (attributes.location)",
            false,
            0.50d
    );

    /**
     * Fields and attributes that are strictly prohibited from influencing candidate relevance ranking
     * (identity proxies, photographs, internal user IDs, employer pedigree, and demographic/protected attributes).
     */
    public static final Set<String> PROHIBITED_RANKING_ATTRIBUTES = Set.of(
            "fullName",
            "avatarUrl",
            "userId",
            "currentCompany",
            "gender",
            "age",
            "dateOfBirth",
            "religion",
            "ethnicity",
            "race",
            "disability",
            "maritalStatus",
            "nationality",
            "salaryExpectation"
    );

    private final String sourceField;
    private final String description;
    private final boolean requiredForNumericRanking;
    private final double maxContribution;

    CandidateRankingSignal(
            String sourceField,
            String description,
            boolean requiredForNumericRanking,
            double maxContribution) {
        this.sourceField = sourceField;
        this.description = description;
        this.requiredForNumericRanking = requiredForNumericRanking;
        this.maxContribution = maxContribution;
    }

    public String getSourceField() {
        return sourceField;
    }

    public String getDescription() {
        return description;
    }

    public boolean isRequiredForNumericRanking() {
        return requiredForNumericRanking;
    }

    public double getMaxContribution() {
        return maxContribution;
    }

    public static boolean isProhibitedAttribute(String fieldName) {
        if (fieldName == null || fieldName.isBlank()) {
            return false;
        }
        String trimmed = fieldName.trim();
        return PROHIBITED_RANKING_ATTRIBUTES.stream()
                .anyMatch(prohibited -> prohibited.equalsIgnoreCase(trimmed));
    }
}

