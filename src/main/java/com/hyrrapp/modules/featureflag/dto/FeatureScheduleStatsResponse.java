package com.hyrrapp.modules.featureflag.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureScheduleStatsResponse {

    private long totalSchedules;
    private long upcomingSchedules;
    private long completedSchedules;
    private long failedSchedules;
    private long draftSchedules;
    private long cancelledSchedules;
}
