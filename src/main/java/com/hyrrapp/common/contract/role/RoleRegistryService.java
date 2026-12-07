package com.hyrrapp.common.contract.role;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.common.exception.BadRequestException;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import java.util.Set;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class RoleRegistryService {
    private final CanonicalRoleRepository persistedRoles;
    private final LegacyRoleMappingRepository mappings;
    private final TenantAuthorizationService tenants;
    private final CanonicalRoleVersionRepository versions;

    /** Retains compatibility with existing diagnostic-only callers and tests. */
    public RoleRegistryService() { this.persistedRoles = null; this.mappings = null; this.tenants = null; this.versions = null; }

    /** Compatibility constructor for existing diagnostic tests. */
    public RoleRegistryService(CanonicalRoleRepository persistedRoles, LegacyRoleMappingRepository mappings, TenantAuthorizationService tenants) {
        this(persistedRoles, mappings, tenants, null);
    }

    @Autowired
    public RoleRegistryService(CanonicalRoleRepository persistedRoles, LegacyRoleMappingRepository mappings,
                               TenantAuthorizationService tenants, CanonicalRoleVersionRepository versions) {
        this.persistedRoles = persistedRoles;
        this.mappings = mappings;
        this.tenants = tenants;
        this.versions = versions;
    }

    @Transactional(readOnly = true)
    public Page<RoleRegistryDtos.PersistedRole> persistedDefinitions(Long tenantId, int page, int size, UserPrincipal actor) {
        authorizePersistedRead(tenantId, actor);
        return persistedRoles.findByTenantIdOrderByIdAsc(tenantId, PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size))))
                .map(r -> new RoleRegistryDtos.PersistedRole(r.getId(), r.getCanonicalId(), r.getNamespace(), r.getRoleCode(),
                        r.getTenantId(), r.getScopeType(), r.getClassification(), r.getOwner(), r.getProvenance(),
                        r.getDescription(), r.isProtectedRole(), r.getLifecycle(), r.getVersion()));
    }

    @Transactional(readOnly = true)
    public Page<RoleRegistryDtos.PersistedMapping> persistedMappings(Long tenantId, Long roleId, int page, int size, UserPrincipal actor) {
        authorizePersistedRead(tenantId, actor);
        if (mappings == null || roleId == null) throw new AccessDeniedException("Role mapping persistence is unavailable");
        return mappings.findByTenantIdAndRoleIdOrderByIdAsc(tenantId, roleId, PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size))))
                .map(m -> new RoleRegistryDtos.PersistedMapping(m.getId(), m.getRoleId(), m.getTenantId(), m.getSource(),
                        m.getLegacyCode(), m.getProvenance(), m.getVerificationState(), m.getVersion()));
    }

    private void authorizePersistedRead(Long tenantId, UserPrincipal actor) {
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked()
                || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Eligible trusted authentication is required");
        }
        if (persistedRoles == null || tenants == null) throw new AccessDeniedException("Role registry persistence is unavailable");
        if (tenantId == null) {
            if (actor.getRole() == null || !Set.of(Role.ADMIN, Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN).contains(actor.getRole())) {
                throw new AccessDeniedException("Platform role registry access is restricted");
            }
        } else {
            tenants.validateTenantAccess(tenantId, actor);
        }
    }
    public RoleRegistryDtos.Policy policy() {
        return new RoleRegistryDtos.Policy("1.0", "READ_ONLY_COMPATIBILITY_REGISTRY",
                List.of("CORE_SYSTEM", "COMPANY", "SPRING_SECURITY", "FRONTEND", "CROSS_SERVICE"),
                List.of("PLATFORM", "SYSTEM", "COMPANY", "RECRUITMENT", "SUPPORT", "BILLING", "SECURITY", "SPECIALIST", "GENERAL"),
                false,
                "NO_GO: canonical role authority, assignment ownership, cross-service parity and complete legacy mapping remain unverified.");
    }

    public List<RoleRegistryDtos.RoleDefinition> definitions() {
        List<RoleRegistryDtos.RoleDefinition> result = new ArrayList<>();
        for (Role role : Role.values()) {
            String code = role.name();
            result.add(new RoleRegistryDtos.RoleDefinition("CORE_SYSTEM:" + code, code, "CORE_SYSTEM",
                    classify(code), "PLATFORM", "HUMAN", "IMPLEMENTED_UNVERIFIED",
                    "src/main/java/com/hyrrapp/modules/auth/entity/Role.java"));
        }
        for (CompanyRole role : CompanyRole.values()) {
            String code = role.name();
            result.add(new RoleRegistryDtos.RoleDefinition("COMPANY:" + code, code, "COMPANY",
                    "COMPANY", "TENANT", "HUMAN", "IMPLEMENTED_UNVERIFIED",
                    "src/main/java/com/hyrrapp/modules/company/entity/CompanyRole.java"));
        }
        return List.copyOf(result);
    }

    public RoleRegistryDtos.Readiness readiness() {
        return new RoleRegistryDtos.Readiness("NO_GO", Role.values().length, CompanyRole.values().length,
                List.of("core and company role sources are discoverable", "canonical IDs are collision-resistant in this read-only projection", "role definitions are separated from permission decisions"),
                List.of("authoritative registry persistence and ownership", "complete legacy enum/string/JWT/frontend mapping", "collision and unmapped-role remediation", "assignment governance and tenant-scoped role administration"),
                List.of("runtime role vocabulary across all services", "database role values and migration parity", "effective permission compatibility after mapping", "role registry audit history and synchronization"));
    }

    @Transactional(readOnly = true)
    public Page<RoleRegistryDtos.RoleVersion> versions(long roleId, int page, int size, UserPrincipal actor) {
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked()
                || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()
                || persistedRoles == null || versions == null) {
            throw new AccessDeniedException("Role registry access is unavailable");
        }
        if (roleId <= 0) throw new BadRequestException("Invalid role identifier");
        CanonicalRoleEntity role = persistedRoles.findById(roleId)
                .orElseThrow(() -> new BadRequestException("Canonical role not found"));
        authorizePersistedRead(role.getTenantId(), actor);
        return versions.findByRoleIdOrderByRevisionDesc(roleId,
                        PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size))))
                .map(version -> new RoleRegistryDtos.RoleVersion(version.getRevision(), version.getSnapshot(),
                        version.getActorId(), version.getReason(), version.getCreatedAt()));
    }

    /** Diagnostic only: an enum match is not an approved or effective mapping. */
    public RoleRegistryDtos.MappingValidation validateLegacyMapping(String source, String legacyCode, String canonicalId) {
        if (source == null || legacyCode == null || canonicalId == null) {
            return new RoleRegistryDtos.MappingValidation(false, source, legacyCode, canonicalId,
                    "REJECTED", List.of("Source, legacy code and canonical identifier are required"));
        }
        String namespace = source.trim().toUpperCase(Locale.ROOT);
        String code = legacyCode.trim().toUpperCase(Locale.ROOT);
        String expected = namespace + ":" + code;
        boolean supported = namespace.equals("CORE_SYSTEM") || namespace.equals("COMPANY");
        boolean exists = supported && definitions().stream().anyMatch(role -> role.canonicalId().equals(expected));
        if (!exists || !expected.equals(canonicalId.trim().toUpperCase(Locale.ROOT))) {
            return new RoleRegistryDtos.MappingValidation(false, namespace, code, canonicalId,
                    "REJECTED", List.of("Unknown source or role, or identifier does not match its source"));
        }
        return new RoleRegistryDtos.MappingValidation(true, namespace, code, expected,
                "UNVERIFIED", List.of("Diagnostic enum match only; mapping is not approved or effective"));
    }

    private String classify(String code) {
        if (code.contains("SUPPORT") || code.contains("SPECIALIST") || code.contains("ESCALATION") || code.contains("CUSTOMER_SUCCESS")) return "SUPPORT";
        if (code.contains("BILLING") || code.contains("FINANCE") || code.contains("REFUND") || code.contains("REVENUE") || code.contains("CREDITS")) return "BILLING";
        if (code.contains("SECURITY") || code.contains("COMPLIANCE") || code.contains("AUDIT")) return "SECURITY";
        if (code.contains("COMPANY") || code.contains("RECRUITER") || code.contains("HIRING") || code.contains("INTERVIEWER")) return "RECRUITMENT";
        if (code.contains("ADMIN") || code.contains("MODERATOR")) return "SYSTEM";
        return "GENERAL";
    }
}
