package com.hyrrapp.search.navigation;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.Builder;
import lombok.Value;

import java.util.Set;

/**
 * Immutable server-controlled definition of an approved facet aggregation for HUSP (Module 22).
 */
@Value
@Builder
public class SearchFacetDefinition {

    public enum FacetPrivacyClassification {
        PUBLIC,
        RECRUITER_VISIBLE,
        TENANT_RESTRICTED
    }

    /**
     * Public facet key accepted in {@code UnifiedSearchRequest.facets} and returned in responses.
     */
    String publicFacetKey;

    /**
     * Human-readable display label for the facet group.
     */
    String displayLabel;

    /**
     * Entity types for which this facet is mapped as a keyword/raw field.
     */
    Set<SearchEntityType> applicableEntityTypes;

    /**
     * Physical OpenSearch keyword or .raw field path for terms aggregation.
     */
    String openSearchFieldPath;

    /**
     * Maximum number of buckets returned for this facet (bounded <= 20).
     */
    @Builder.Default
    int maxBuckets = 10;

    /**
     * Privacy classification governing who can request/view this facet.
     */
    FacetPrivacyClassification privacyClassification;

    /**
     * Whether bucket keys returned from OpenSearch should be formatted in uppercase (e.g. REMOTE, FULL_TIME).
     */
    @Builder.Default
    boolean uppercaseBucketKeys = false;

    public boolean supportsEntity(SearchEntityType entityType) {
        return entityType != null && applicableEntityTypes != null && applicableEntityTypes.contains(entityType);
    }
}

