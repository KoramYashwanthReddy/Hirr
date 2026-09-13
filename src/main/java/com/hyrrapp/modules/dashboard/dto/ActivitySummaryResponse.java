package com.hyrrapp.modules.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivitySummaryResponse {

    private long applicationsLast7Days;
    private long applicationsLast30Days;
    private long interviewsLast7Days;
    private long interviewsLast30Days;
}
