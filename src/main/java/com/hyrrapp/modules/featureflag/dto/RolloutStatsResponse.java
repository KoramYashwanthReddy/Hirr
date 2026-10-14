package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RolloutStatsResponse {

    private long totalRollouts;
    private long draftRollouts;
    private long activeRollouts;
    private long pausedRollouts;
    private long stoppedRollouts;
    private long archivedRollouts;
}
