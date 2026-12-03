package com.hyrrapp.common.contract.rolepermission;

import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.common.contract.permission.compatibility.PermissionCompatibilityService;
import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RolePermissionGovernanceService {
    private final RoleRegistryService roles;
    private final PermissionRegistryService permissions;
    private final PermissionCompatibilityService compatibility;

    public RolePermissionGovernanceModels.Policy policy() {
        return new RolePermissionGovernanceModels.Policy("1.0", "READ_ONLY_DISCOVERY", false, false, false,
                List.of("default deny", "no implicit user assignment", "no bundle wildcard expansion",
                        "no template privilege expansion", "protected configuration remains inactive"),
                List.of("Module 16 and 17 are NO-GO", "role-permission authority is not persisted",
                        "approval and revision history are absent", "existing domain mappings are unverified"));
    }

    public RolePermissionGovernanceModels.RolePermissionOverview overview() {
        return new RolePermissionGovernanceModels.RolePermissionOverview(roles.definitions().size(),
                permissions.definitions().size(), compatibility.entries().size(),
                RolePermissionGovernanceModels.ConfigurationStatus.BLOCKED,
                List.of("role definitions are discoverable", "permission definitions are discoverable",
                        "compatibility mappings remain inactive"), policy().blockers());
    }

    public List<RolePermissionGovernanceModels.RoleConfiguration> roleConfigurations() {
        return roles.definitions().stream().map(this::blockedConfiguration).toList();
    }

    public List<RolePermissionGovernanceModels.BundleOrTemplate> bundles() {
        return List.of(new RolePermissionGovernanceModels.BundleOrTemplate("", "BUNDLE", "", "",
                RolePermissionGovernanceModels.ConfigurationStatus.BLOCKED, List.of(),
                "No bundle registry is activated while canonical mapping and grantability remain unverified"));
    }

    public List<RolePermissionGovernanceModels.BundleOrTemplate> templates() {
        return List.of(new RolePermissionGovernanceModels.BundleOrTemplate("", "TEMPLATE", "", "",
                RolePermissionGovernanceModels.ConfigurationStatus.BLOCKED, List.of(),
                "No template registry is activated while canonical mapping and grantability remain unverified"));
    }

    private RolePermissionGovernanceModels.RoleConfiguration blockedConfiguration(RoleRegistryDtos.RoleDefinition role) {
        return new RolePermissionGovernanceModels.RoleConfiguration(role.canonicalId(), role.code(), role.namespace(),
                role.scope(), RolePermissionGovernanceModels.ConfigurationStatus.BLOCKED, List.of(), role.provenance());
    }
}
