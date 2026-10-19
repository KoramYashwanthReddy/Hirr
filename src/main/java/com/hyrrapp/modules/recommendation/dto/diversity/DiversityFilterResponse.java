package com.hyrrapp.modules.recommendation.dto.diversity;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recommendation.dto.ranking.RankedResult;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Standard response envelope for diversity and duplicate suppression evaluation.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DiversityFilterResponse<T> {

    @Builder.Default
    private List<RankedResult<T>> items = new ArrayList<>();

    @Builder.Default
    private List<SuppressedItemDto> suppressedItems = new ArrayList<>();

    private DeduplicationMetricsDto metrics;

    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
    private boolean first;
    private boolean last;
}
