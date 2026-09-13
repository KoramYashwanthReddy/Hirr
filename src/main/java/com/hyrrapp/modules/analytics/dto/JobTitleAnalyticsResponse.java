package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobTitleAnalyticsResponse {
    private String jobTitle;
    private long applicationCount;
    private long interviewCount;
    private long offerCount;
}
