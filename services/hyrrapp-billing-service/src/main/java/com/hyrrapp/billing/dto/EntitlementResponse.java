package com.hyrrapp.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EntitlementResponse {

    private Long companyId;
    private String activePlan;
    private int jobPostingLimit;
    private boolean featuredAllowed;
    private boolean aiMatchingAllowed;
    private boolean subscriptionActive;
}
