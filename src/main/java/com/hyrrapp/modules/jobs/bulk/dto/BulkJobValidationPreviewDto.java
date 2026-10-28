package com.hyrrapp.modules.jobs.bulk.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkJobValidationPreviewDto {
    private String batchReference;
    private int totalRows;
    private int validRows;
    private int invalidRows;
    private int duplicateCandidates;
    private int estimatedQuotaImpact;

    // Subscription & Quota indicators
    private Integer availableCredits;
    private Integer maxActiveSlots;
    private Integer currentActiveJobs;
    private boolean quotaExceeded;
    private String quotaMessage;

    @Builder.Default
    private List<BulkJobRowPreviewDto> sampleRows = new ArrayList<>();

    @Builder.Default
    private List<String> validationErrorsSummary = new ArrayList<>();
}
