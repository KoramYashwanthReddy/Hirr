package com.hyrrapp.modules.support.identity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportIdentitySummaryDto {
    private String canonicalAuthority;
    private String passwordAuthority;
    private int totalAssignments;
    private int activeAssignments;
    private int suspendedAssignments;
    private int revokedAssignments;
    private int expiredAssignments;
    private int globalScopeCount;
    private int companyScopeCount;
    private int totalCatalogRoles;
}

