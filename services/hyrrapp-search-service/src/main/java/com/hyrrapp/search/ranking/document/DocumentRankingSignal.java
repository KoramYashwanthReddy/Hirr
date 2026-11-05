package com.hyrrapp.search.ranking.document;

import java.util.Set;

/**
 * Verified inventory of query-to-document relevance ranking signals for Module 28
 * ({@code SearchEntityType.DOCUMENT}).
 *
 * <p>Strictly measures how closely an eligible recruitment document matches the user's
 * search query within the authorized tenant context. Excludes candidate personal information,
 * application data, file system attributes, and non-relevance metadata.
 */
public enum DocumentRankingSignal {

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
     * Query phrase or token alignment against document title (title / title.raw).
     */
    DOCUMENT_TITLE_MATCH(
            "title",
            "Normalized query phrase or token match against document title",
            false,
            2.50d
    ),

    /**
     * Query token or synonym alignment against the document category (attributes.documentCategory).
     */
    DOCUMENT_CATEGORY_MATCH(
            "documentCategory",
            "Query token or synonym match against document category",
            false,
            1.50d
    ),

    /**
     * Query token alignment against the original uploaded filename (attributes.originalFilename).
     */
    FILENAME_MATCH(
            "originalFilename",
            "Normalized query token match against original filename",
            false,
            1.00d
    );

    /**
     * Document DTO fields that exist for display, security, or tenant isolation,
     * but are intentionally excluded from query-relevance boosting.
     */
    public static final Set<String> NON_RELEVANCE_DOCUMENT_FIELDS = Set.of(
            "companyId",
            "candidateId",
            "mimeType",
            "fileSize",
            "verificationStatus",
            "isActive",
            "updatedAt"
    );

    /**
     * Prohibited candidate PII, storage internals, or commercial signals.
     */
    public static final Set<String> PROHIBITED_OR_UNSUPPORTED_SIGNALS = Set.of(
            "candidatePii",
            "candidateName",
            "candidateEmail",
            "fileChecksum",
            "ownerId",
            "applicationId",
            "commercialTier",
            "subscriptionTier",
            "paidPromotion"
    );

    private final String sourceField;
    private final String description;
    private final boolean requiredForNumericRanking;
    private final double maxContribution;

    DocumentRankingSignal(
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
        return NON_RELEVANCE_DOCUMENT_FIELDS.stream()
                .anyMatch(f -> f.equalsIgnoreCase(trimmed));
    }
}

