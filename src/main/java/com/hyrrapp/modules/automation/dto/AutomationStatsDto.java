package com.hyrrapp.modules.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AutomationStatsDto {
    private long totalRules;
    private long activeRules;
    private long pausedRules;
    private long failedExecutions;
}
