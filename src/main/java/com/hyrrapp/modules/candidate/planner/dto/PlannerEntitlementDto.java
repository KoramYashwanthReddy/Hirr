package com.hyrrapp.modules.candidate.planner.dto;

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
public class PlannerEntitlementDto {
    private String tier;
    private boolean isPlannerEnabled;
    private boolean isAdvancedPlannerEnabled;
    private int maxActiveReminders;
    private boolean customRemindersAllowed;
}

