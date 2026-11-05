package com.hyrrapp.search.ranking.job;

import java.util.Set;

/**
 * Verified inventory of query-to-job relevance ranking signals for Module 27
 * ({@code SearchEntityType.JOB}).
 *
 * <p>Strictly measures how well an eligible job requisition matches the user's query.
 * Excludes commercial/monetized promotion, employer brand desirability, popularity metrics
 * ({@code applicantCount}), compensation level ({@code salaryMin}/{@code salaryMax}),
 * and private candidate attributes.
 */
public enum JobRankingSignal {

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
     * Query phrase or token alignment against the job requisition title (title / title.raw).
     */
    JOB_TITLE_MATCH(
            "title",
            "Normalized query phrase or token match against job requisition title",
            false,
            2.50d
    ),

    /**
     * Query token or synonym alignment against required job skills (attributes.skills).
     */
    REQUIRED_SKILLS_MATCH(
            "skills",
            "Normalized query token or synonym match against required job skills",
            false,
            4.50d
    ),

    /**
     * Query token alignment against job department, location, workMode, employmentType, or experienceLevel.
     */
    CONTEXTUAL_ATTRIBUTE_ALIGNMENT(
            "department,location,workMode,employmentType,experienceLevel",
            "Query token alignment with job department, location, workMode, employmentType, or experienceLevel",
            false,
            1.25d
    ),

    /**
     * Query token alignment against job description text when present on the DTO.
     */
    DESCRIPTION_QUERY_MATCH(
            "description",
            "Normalized query token match against job description text",
            false,
            0.50d
    );

    /**
     * Job DTO fields that exist for eligibility filtering, faceted navigation, or explicit user sorting,
     * but are intentionally excluded from query-relevance boosting.
     */
    public static final Set<String> NON_RELEVANCE_JOB_FIELDS = Set.of(
            "salaryMin",
            "salaryMax",
            "currency",
            "postedAt",
            "easyApply",
            "applicantCount",
            "companyName",
            "companyId",
            "status"
    );

    /**
     * Unverified schema fields (not present in jobs-index-v1.json) and prohibited commercial or privacy signals.
     */
    public static final Set<String> PROHIBITED_OR_UNSUPPORTED_SIGNALS = Set.of(
            "subscriptionTier",
            "paidPromotion",
            "sponsoredBoost",
            "advertisingWeight",
            "featuredPlacement",
            "commercialPriority",
            "candidateId",
            "gender",
            "age",
            "ethnicity",
            "religion",
            "disability",
            "responsibilities",
            "educationRequirements"
    );

    private final String sourceField;
    private final String description;
    private final boolean requiredForNumericRanking;
    private final double maxContribution;

    JobRankingSignal(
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

    public static boolean isProhibitedOrUnsupportedSignal(String signalName) {
        if (signalName == null || signalName.isBlank()) {
            return false;
        }
        String trimmed = signalName.trim();
        return PROHIBITED_OR_UNSUPPORTED_SIGNALS.stream()
                .anyMatch(s -> s.equalsIgnoreCase(trimmed));
    }

    public static boolean isNonRelevanceSortOrFilterField(String fieldName) {
        if (fieldName == null || fieldName.isBlank()) {
            return false;
        }
        String trimmed = fieldName.trim();
        return NON_RELEVANCE_JOB_FIELDS.stream()
                .anyMatch(f -> f.equalsIgnoreCase(trimmed));
    }
}

