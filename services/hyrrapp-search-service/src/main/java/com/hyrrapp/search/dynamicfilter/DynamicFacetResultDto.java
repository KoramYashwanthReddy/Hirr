package com.hyrrapp.search.dynamicfilter;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.search.dto.FacetBucket;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Result DTO containing dynamic aggregation facet counts (Module 65).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DynamicFacetResultDto {

    private String field;
    private String displayName;

    @Builder.Default
    private List<FacetBucket> buckets = new ArrayList<>();
}

