package com.hyrrapp.search.navigation;

import com.hyrrapp.search.dto.FacetBucket;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Typed public DTO representing a computed facet group and its bounded buckets (Module 22).
 * Never exposes internal OpenSearch aggregation structures.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FacetGroupDto {

    /**
     * Public facet key (e.g. "workMode", "employmentType", "location").
     */
    private String facetKey;

    /**
     * Human-readable display label (e.g. "Work Mode", "Location").
     */
    private String label;

    /**
     * Maximum bucket limit configured for this facet.
     */
    private int maxBuckets;

    /**
     * Ordered list of non-empty facet buckets (sorted by count DESC, key ASC).
     */
    private List<FacetBucket> buckets;
}

