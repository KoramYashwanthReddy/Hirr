package com.hyrrapp.common.contract.rolepermission;

import java.util.List;

public final class RolePermissionGovernanceModels {
    private RolePermissionGovernanceModels() { }

    public enum ConfigurationStatus { DISCOVERED_UNVERIFIED, BLOCKED, PUBLISHED }

    public record Policy(String contractVersion, String authorityMode, boolean mutationEnabled,
                         boolean bundleApplicationEnabled, boolean templateApplicationEnabled,
                         List<String> invariants, List<String> blockers) { }

    public record RolePermissionOverview(int roles, int permissions, int compatibilityEntries,
                                         ConfigurationStatus status, List<String> verifiedControls,
                                         List<String> blockers) { }

    public record RoleConfiguration(String canonicalRoleId, String roleCode, String namespace,
                                    String scope, ConfigurationStatus status, List<String> permissionKeys,
                                    String provenance) { }

    public record BundleOrTemplate(String identifier, String kind, String owner, String version,
                                   ConfigurationStatus status, List<String> permissionKeys,
                                   String reason) { }
}
