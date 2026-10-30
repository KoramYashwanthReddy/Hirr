package com.hyrrapp.modules.candidate.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TimeSeriesDataPointDto {
    private String periodKey;
    private String periodLabel;
    private long applicationsSubmitted;
    private long interviewsScheduled;
    private long offersReceived;
    private long rejectionsReceived;
}

