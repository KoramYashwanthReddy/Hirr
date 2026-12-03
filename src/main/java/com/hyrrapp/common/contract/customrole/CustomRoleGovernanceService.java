package com.hyrrapp.common.contract.customrole;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomRoleGovernanceService {
    public CustomRoleGovernanceDtos.Policy policy() {
        return new CustomRoleGovernanceDtos.Policy("1.0", "READ_ONLY_CUSTOM_ROLE_DISCOVERY",
                List.of("PLATFORM", "COMPANY", "ORGANIZATION", "WORKSPACE", "DEPARTMENT", "SPECIALIST"),
                List.of("DRAFT", "VALIDATED", "PUBLISHED", "ACTIVE", "SUSPENDED", "DEPRECATED", "RETIRED", "ARCHIVED"),
                false,
                "NO_GO: no single custom-role authority, immutable version store, approval workflow, or safe permission boundary is verified.");
    }

    public List<CustomRoleGovernanceDtos.Source> sources() {
        return List.of(
                new CustomRoleGovernanceDtos.Source("CompanyRolePermission", "company role permission overrides", "COMPANY", "active/updateable configuration", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/company/entity/CompanyRolePermission.java"),
                new CustomRoleGovernanceDtos.Source("SupportRole / SupportRoleAssignment", "support role definitions and assignments", "SUPPORT", "assignment and audit lifecycle", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/support/identity/entity/SupportRole.java"),
                new CustomRoleGovernanceDtos.Source("RoleActivationProfile", "company role activation workflow metadata", "COMPANY", "in-progress/verified activation", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/company/entity/RoleActivationProfile.java"),
                new CustomRoleGovernanceDtos.Source("Billing, integration and referral permission assignments", "domain-specific permission configuration", "DOMAIN", "domain-local lifecycle", "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/billing/permission and modules/integration/permission"));
    }

    public CustomRoleGovernanceDtos.Readiness readiness() {
        return new CustomRoleGovernanceDtos.Readiness("NO_GO", sources().size(),
                List.of("existing configurable role/permission sources are discoverable", "reserved core roles are not modified by this layer", "raw credentials and permission secrets are not exposed"),
                List.of("custom role definition authority", "permission grant boundary validation", "immutable versions and rollback", "approval, publication and activation workflow", "scope/ownership enforcement and deletion safety"),
                List.of("database custom-role state", "organization/workspace/department support", "role dependency and impact analysis", "assignment migration and effective-access compatibility", "audit, notifications and distributed synchronization"));
    }
}
