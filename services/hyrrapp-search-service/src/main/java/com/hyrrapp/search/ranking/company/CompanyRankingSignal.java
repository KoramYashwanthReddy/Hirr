package com.hyrrapp.search.ranking.company;

import java.util.Set;

/**
 * Verified inventory of query-to-company relevance ranking signals for Module 28
 * ({@code SearchEntityType.COMPANY}).
 *
 * <p>Strictly measures how closely an eligible company or organization document matches
 * the user's search query. Excludes commercial/promotional boosts (subscription tier,
 * account size, advertiser status, verified badge as score multiplier), popularity metrics
 * ({@code activeJobsCount}), and private data.
 */
public enum CompanyRankingSignal {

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
     * Query phrase or token alignment against the company name (title / title.raw).
     */
    COMPANY_NAME_MATCH(
            "name",
            "Normalized query phrase or token match against company name",
            false,
            2.50d
    ),

    /**
     * Query token or synonym alignment against the company's industry or sector (attributes.industry).
     */
    INDUSTRY_SECTOR_MATCH(
            "industry",
            "Normalized query token or synonym match against company industry sector",
            false,
            2.25d
    ),

    /**
     * Query token alignment against the company's publicly searchable location (attributes.location).
     */
    LOCATION_QUERY_ALIGNMENT(
            "location",
            "Normalized query token alignment against company location",
            false,
            0.50d
    ),

    /**
     * Query token alignment against the company's public description (content / description).
     */
    DESCRIPTION_QUERY_MATCH(
            "description",
            "Normalized query token match against company description text",
            false,
            0.50d
    );

    /**
     * Company DTO fields that exist for display, filtering, or explicit user sorting,
     * but are intentionally excluded from query-relevance boosting.
     */
    public static final Set<String> NON_RELEVANCE_COMPANY_FIELDS = Set.of(
            "activeJobsCount",
            "sizeRange",
            "verified",
            "website",
            "logoUrl",
            "status"
    );

    /**
     * Prohibited commercial, sponsorship, and demographic signals.
     */
    public static final Set<String> PROHIBITED_OR_UNSUPPORTED_SIGNALS = Set.of(
            "subscriptionTier",
            "accountTier",
            "paidPromotion",
            "sponsoredBoost",
            "advertisingWeight",
            "featuredPlacement",
            "commercialPriority",
            "customerValue",
            "annualRevenue",
            "candidateId"
    );

    private final String sourceField;
    private final String description;
    private final boolean requiredForNumericRanking;
    private final double maxContribution;

    CompanyRankingSignal(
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

    public static boolean isNonRelevanceField(String fieldName) {
        if (fieldName == null || fieldName.isBlank()) {
            return false;
        }
        String trimmed = fieldName.trim();
        return NON_RELEVANCE_COMPANY_FIELDS.stream()
                .anyMatch(f -> f.equalsIgnoreCase(trimmed));
    }
}

