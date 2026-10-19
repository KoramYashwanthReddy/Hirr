package com.hyrrapp.modules.billing.security.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingSecurityAuditMetricsDto {
    private long totalEvents;
    private long deniedIdorAttempts;
    private long deniedUnauthorizedTenants;
    private long deniedInsufficientRoles;
    private long deniedInsufficientPermissions;
    private long allowedPrivilegedAdminOperations;
    private long highSeverityIncidents;
    private Map<String, Long> outcomeBreakdown;
}
