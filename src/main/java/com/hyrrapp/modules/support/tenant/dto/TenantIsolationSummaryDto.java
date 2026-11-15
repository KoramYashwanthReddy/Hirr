package com.hyrrapp.modules.support.tenant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantIsolationSummaryDto {
    private String boundaryStatus; // STRICT_ISOLATION_ACTIVE
    private int totalPolicies;
    private int activePolicies;
    private int strictPoliciesCount;
    private int totalContracts;
    private int activeContracts;
    private int totalAudits;
    private int violationsBlockedCount;
    private Map<String, String> tenantSecurityModel;
    private List<String> securityGuarantees;
}

