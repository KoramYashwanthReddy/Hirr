package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SlaDashboardSummaryResponse {
    private long totalActiveCases;
    private long onTrackCount;
    private long approachingDeadlineCount;
    private long overdueCount;
    private long escalatedCount;
    private long pausedCount;
    private long completedCount;

    private List<CaseSlaDetailResponse> approachingCases;
    private List<CaseSlaDetailResponse> overdueCases;
    private List<CaseSlaDetailResponse> escalatedCases;
}
