package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformQuotaOversightDto {

    // Established individual poster limits
    private String individualFreeTierRule;
    private int individualFreePostsAllowed;
    private int individualFreeMaxActive;

    private String individualPremiumTierRule;
    private int individualPremiumPostsAllowed;
    private int individualPremiumMaxActive;

    private String individualProTierRule;
    private int individualProPostsAllowed;
    private int individualProMaxActive;

    // Persisted usage telemetry
    private long totalIndividualQuotasTracked;
    private long totalIndividualPostsConsumed;
    private long totalIndividualActiveJobs;
    private Map<String, Long> individualTierDistribution;

    // Company subscription stats
    private long totalCompaniesWithJobs;
    private long totalCompanyActiveJobs;
    private long companiesAtQuotaLimit;
}
