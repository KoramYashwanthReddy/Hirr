package com.hyrrapp.modules.support.tenant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyTenantScopeDto {
    private String companyId;
    private String companyName;
    private Long numericCompanyId;
    private String status;
    private List<String> authorizedSupportTeams;
    private List<String> activeMemberships;
    private boolean isPlatformAdminScope;
}

