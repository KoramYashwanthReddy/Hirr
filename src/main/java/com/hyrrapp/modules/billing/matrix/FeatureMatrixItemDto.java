package com.hyrrapp.modules.billing.matrix;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entitlement.EntitlementCategory;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

/**
 * Canonical Feature Matrix item describing an application feature's
 * availability, tier gating, role constraints, and resource authorization requirements.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureMatrixItemDto {

    private String featureCode;
    private String featureName;
    private String description;
    private EntitlementCategory category;
    private PlanAudience audience;
    private Set<Role> allowedRoles;
    private Set<CompanyRole> allowedCompanyRoles;
    private boolean freeIncluded;
    private boolean proIncluded;
    private boolean premiumOrEnterpriseIncluded;
    private Long numericLimitFree;
    private Long numericLimitPro;
    private Long numericLimitEnterprise;
    private boolean coreIndependent;
    private String resourceRequirement;
    private String backendEnforcementPoint;
    private String frontendEntryPoint;
}
