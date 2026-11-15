package com.hyrrapp.common.tenant.isolation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class TenantSecuritySummaryDto {
    private String status;
    private String enforcementMode; // FAIL_CLOSED
    private Long totalSecurityPolicies;
    private Long activeCrossCompanyGrants;
    private Long totalSecurityAuditEvents;
    private Long blockedViolationAttempts;
    private List<TenantSecurityPolicyDto> policies;
    private List<TenantCrossCompanyAuthDto> activeGrants;
    private List<TenantSecurityAuditLedgerDto> recentAuditEvents;
}

