package com.hyrrapp.common.contract.tenantrole;

import com.hyrrapp.modules.company.entity.CompanyRole;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
public class TenantRoleGovernanceService {
    public TenantRoleGovernanceDtos.Policy policy() {
        return new TenantRoleGovernanceDtos.Policy("1.0", "READ_ONLY_TENANT_ROLE_GOVERNANCE",
                List.of("COMPANY", "ORGANIZATION", "WORKSPACE"),
                List.of("tenant membership required", "company role cannot grant platform authority", "tenant context must be validated", "cross-company access must fail closed", "role definition is separate from assignment"),
                false,
                "NO_GO: organization/workspace authorities, centralized assignment ownership, and complete cross-tenant runtime proof remain unverified.");
    }

    public List<TenantRoleGovernanceDtos.Role> roles() {
        return Arrays.stream(CompanyRole.values()).map(role -> new TenantRoleGovernanceDtos.Role(
                "COMPANY:" + role.name(), role.name(), "COMPANY", role == CompanyRole.COMPANY_OWNER ? "COMPANY_OWNERSHIP" : "COMPANY_ADMINISTRATION",
                List.of("ACTIVE"), role == CompanyRole.COMPANY_OWNER || role == CompanyRole.COMPANY_ADMIN,
                "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/company/entity/CompanyRole.java")).toList();
    }

    public TenantRoleGovernanceDtos.Readiness readiness() {
        return new TenantRoleGovernanceDtos.Readiness("NO_GO", CompanyRole.values().length,
                List.of("company role enum is discoverable", "company membership stores role and status", "tenant context and membership validation services exist", "company roles remain distinct from platform roles"),
                List.of("organization and workspace role authority", "centralized tenant assignment management", "cross-company and cross-organization escalation E2E proof", "owner/admin lockout prevention controls"),
                List.of("database membership state and migration parity", "multi-company role compatibility", "distributed role metadata synchronization", "role change impact, audit and notification evidence"));
    }
}
