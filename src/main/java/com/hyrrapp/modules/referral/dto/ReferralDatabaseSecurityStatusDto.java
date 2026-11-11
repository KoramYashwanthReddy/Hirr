package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Live PostgreSQL database security, Row-Level Security (RLS), and composite foreign key status (Module 06).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralDatabaseSecurityStatusDto {

    private String databaseProductName;
    private boolean postgresqlEngineDetected;
    private String runtimeDbRole;
    private boolean superuserRoleDetected;
    private boolean bypassRlsPrivilegeDetected;
    private int rlsProtectedTablesCount;
    private int rlsPoliciesDefinedCount;
    private int compositeForeignKeysCount;
    private List<String> sessionContextVariables;
    private String rlsEnforcementMode;
    private String productionRoleGuidance;
    private List<String> compositeForeignKeyDefinitions;
    private List<String> rlsPolicyDefinitions;
}

