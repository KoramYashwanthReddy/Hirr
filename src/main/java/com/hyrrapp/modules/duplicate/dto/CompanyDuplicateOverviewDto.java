package com.hyrrapp.modules.duplicate.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyDuplicateOverviewDto {

    private Long companyId;
    private long totalCases;
    private long pendingReviewCases;
    private long confirmedDuplicateCases;
    private long resolvedCases;
    private long activeApplicationDuplicates;
    private long resumeCollisions;
    private long candidateProfileMatches;
    private List<DuplicateDetectionCaseDto> recentCases;
}

