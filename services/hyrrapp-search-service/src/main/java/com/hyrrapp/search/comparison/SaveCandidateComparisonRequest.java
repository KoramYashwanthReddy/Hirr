package com.hyrrapp.search.comparison;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Request payload to save a candidate comparison snapshot (Module 70).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveCandidateComparisonRequest {

    private String name;
    private String description;
    private Long jobId;

    @Builder.Default
    private List<Long> candidateIds = new ArrayList<>();

    private String notes;
}

