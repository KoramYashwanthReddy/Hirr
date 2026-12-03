package com.hyrrapp.common.contract.adminrole;

import com.hyrrapp.modules.auth.entity.Role;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
public class AdminRoleGovernanceService {
    private static final List<String> ADMIN_CODES = List.of("ADMIN", "SUPER_ADMIN", "SYSTEM_ADMIN", "SECURITY_ADMIN", "COMPLIANCE_ADMIN", "AUDIT_ADMIN", "FINANCE_ADMIN", "SUPPORT_ADMIN", "BILLING_ADMIN");

    public AdminRoleGovernanceDtos.Policy policy() {
        return new AdminRoleGovernanceDtos.Policy("1.0", "READ_ONLY_ADMIN_ROLE_GOVERNANCE",
                List.of("PLATFORM", "SYSTEM", "SECURITY", "COMPLIANCE", "AUDIT", "FINANCE", "SUPPORT", "BILLING"),
                List.of("VIEW", "INSPECT_ASSIGNMENT", "MODIFY_METADATA", "ASSIGN", "SUSPEND", "REVOKE", "EXPORT"),
                false,
                "NO_GO: authoritative assignment management, approval controls, eligibility proof and runtime boundary parity remain unverified.");
    }

    public List<AdminRoleGovernanceDtos.Role> roles() {
        return Arrays.stream(Role.values()).filter(role -> ADMIN_CODES.contains(role.name())).map(this::toRole).toList();
    }

    public AdminRoleGovernanceDtos.Readiness readiness() {
        return new AdminRoleGovernanceDtos.Readiness("NO_GO", roles().size(),
                List.of("administrative role definitions are discoverable", "protected role list is explicit", "platform and company role sources remain separate", "mutation surface is disabled in this governance layer"),
                List.of("canonical assignment authority", "dual-control and approval enforcement", "administrative eligibility and recent-authentication proof", "self-modification and privilege-escalation E2E proof"),
                List.of("database assignment state and tenant boundaries", "cross-service role parity", "role-change session/revocation propagation", "audit history, notifications and impact analysis"));
    }

    private AdminRoleGovernanceDtos.Role toRole(Role role) {
        String code = role.name();
        String className = code.equals("ADMIN") || code.equals("SUPER_ADMIN") ? "PLATFORM" : code.replace("_ADMIN", "");
        String owner = code.equals("SUPER_ADMIN") ? "SECURITY_GOVERNANCE" : code.equals("ADMIN") ? "PLATFORM_OPERATIONS" : className + "_OWNERSHIP";
        return new AdminRoleGovernanceDtos.Role("CORE_SYSTEM:" + code, code, className, owner, "PLATFORM", true, true, "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/entity/Role.java");
    }
}
