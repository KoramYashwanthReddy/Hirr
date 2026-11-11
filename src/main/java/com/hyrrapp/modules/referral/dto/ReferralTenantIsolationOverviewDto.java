package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Comprehensive overview of Module 06: Multi-Tenant Referral Isolation & Database Security Enforcement.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralTenantIsolationOverviewDto {

    private String moduleId;
    private String moduleName;
    private String status;
    private int totalTablesAudited;
    private int tenantScopedTablesCount;
    private int dualScopedTablesCount;
    private int platformGlobalTablesCount;
    private int compositeForeignKeysCount;
    private int rlsPoliciesCount;
    private boolean strictFilterPathsRegistered;
    private boolean failClosedGuardActive;
    private boolean backgroundContextPropagationActive;
    private List<String> isolationPrinciples;
    private List<ReferralTableOwnershipDto> tableOwnershipMatrix;
    private ReferralDatabaseSecurityStatusDto databaseSecurity;
    private LocalDateTime evaluatedAt;
}

