package com.hyrrapp.common.contract.domainrole;

import com.hyrrapp.modules.auth.entity.Role;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

@Service
public class DomainRoleIntegrationService {
    public DomainRoleIntegrationDtos.Policy policy() {
        return new DomainRoleIntegrationDtos.Policy("1.0", "READ_ONLY_DOMAIN_ROLE_INTEGRATION",
                List.of("RECRUITMENT", "SUPPORT", "BILLING", "SECURITY", "COMPLIANCE", "MODERATION", "VERIFICATION", "INTEGRATIONS", "REFERRALS"),
                List.of("domain ownership", "tenant/resource scope", "least privilege", "sensitive-data boundary", "separation of duties", "cross-domain escalation prevention"),
                false,
                "NO_GO: domain permission parity, assignment compatibility, drift detection and distributed role synchronization remain unverified.");
    }

    public List<DomainRoleIntegrationDtos.Role> roles() {
        return Arrays.stream(Role.values()).filter(this::isDomainRole).map(this::toRole).toList();
    }

    public DomainRoleIntegrationDtos.Readiness readiness() {
        return new DomainRoleIntegrationDtos.Readiness("NO_GO", roles().size(),
                List.of("domain role vocabulary is discoverable from core role definitions", "specialized roles remain represented as distinct authorities", "company scope is not implicitly converted into platform authority"),
                List.of("canonical domain permission authority", "complete cross-domain role/permission compatibility", "sensitive-resource and separation-of-duties E2E proof", "distributed role synchronization and drift remediation"),
                List.of("service-local role vocabularies", "database assignment and permission state", "frontend workspace coverage", "role-specific audit attribution and notifications"));
    }

    private boolean isDomainRole(Role role) {
        String code = role.name();
        return code.contains("SUPPORT") || code.contains("BILLING") || code.contains("RECRUITER") || code.contains("HIRING") || code.contains("INTERVIEWER") || code.contains("CANDIDATE") || code.contains("SPECIALIST") || code.contains("MODERATOR") || code.contains("CUSTOMER_SUCCESS") || code.contains("ESCALATION");
    }

    private DomainRoleIntegrationDtos.Role toRole(Role role) {
        String code = role.name();
        String domain = code.contains("SUPPORT") || code.contains("CUSTOMER_SUCCESS") || code.contains("ESCALATION") ? "SUPPORT" : code.contains("BILLING") || code.contains("FINANCE") || code.contains("REFUND") || code.contains("REVENUE") || code.contains("CREDITS") ? "BILLING" : code.contains("RECRUITER") || code.contains("HIRING") || code.contains("INTERVIEWER") || code.contains("CANDIDATE") ? "RECRUITMENT" : "SPECIALIST";
        String owner = domain + "_DOMAIN_OWNER";
        return new DomainRoleIntegrationDtos.Role("CORE_SYSTEM:" + code, code, domain, owner, "TENANT_OR_DOMAIN", List.of("resource ownership", "tenant membership", "sensitive-data minimization"), "IMPLEMENTED_UNVERIFIED", "src/main/java/com/hyrrapp/modules/auth/entity/Role.java");
    }
}
