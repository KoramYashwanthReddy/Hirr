package com.hyrrapp.modules.candidate.interviewprep.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrepEntitlementDto {
    private String tier;
    private boolean isAdvancedPrepEnabled;
    private int maxActivePlans;
    private long activePlansCount;
    private long remainingPlanCapacity;
    private boolean customTemplatesAllowed;
    private boolean bookmarkingAllowed;
    private String upgradeUrl;
}

