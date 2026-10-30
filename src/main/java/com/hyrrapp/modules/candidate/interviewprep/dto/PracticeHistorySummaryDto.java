package com.hyrrapp.modules.candidate.interviewprep.dto;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PracticeHistorySummaryDto {
    private long totalSessions;
    private long totalMinutes;
    private double totalHours;
    private Map<String, Long> categoryCountMap;
    private Map<String, Long> categoryDurationMinutesMap;
}

