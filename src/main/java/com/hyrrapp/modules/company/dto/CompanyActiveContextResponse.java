package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyActiveContextResponse {
    private boolean hasEligibleMemberships;
    private int availableCompaniesCount;
    private Long companyId;
    private String companyName;
    private String companyLogoUrl;
    private String companyStatus;
    private Long membershipId;
    private CompanyRole role;
    private CompanyMemberStatus membershipStatus;
    private String title;
    private String department;
    private String workEmail;
    private List<String> permissions;
}
