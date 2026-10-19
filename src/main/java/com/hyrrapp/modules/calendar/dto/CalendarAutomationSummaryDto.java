package com.hyrrapp.modules.calendar.dto;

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
public class CalendarAutomationSummaryDto {

    private long totalRules;
    private long enabledRules;
    private long disabledRules;
    private long totalExecutions;
    private long successfulExecutions;
    private long failedExecutions;
    private long pendingExecutions;
    private String successRate;
}
