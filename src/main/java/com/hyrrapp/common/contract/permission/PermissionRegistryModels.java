package com.hyrrapp.common.contract.permission;

import java.util.List;

public final class PermissionRegistryModels {
    private PermissionRegistryModels() { }

    public enum SourceType { VERIFIED_PERMISSION, POTENTIAL_PERMISSION, ROLE_REFERENCE, OAUTH_SCOPE, API_KEY_SCOPE, UNKNOWN }
    public enum ScopeType { PLATFORM, COMPANY, WORKSPACE, PERSONAL, AUTHENTICATED, GLOBAL }
    public enum PrincipalType { HUMAN, SERVICE, MACHINE, SYSTEM_PROCESS }
    public enum Sensitivity { STANDARD, SENSITIVE, HIGH_RISK, PROTECTED }
    public enum Status { DISCOVERED_UNVERIFIED, REGISTERED, BLOCKED }

    public record PermissionDefinition(
            String canonicalId, String key, String namespace, String resource, String action,
            String owningDomain, String source, SourceType sourceType, List<ScopeType> scopes,
            List<PrincipalType> principals, Sensitivity sensitivity, boolean grantable,
            boolean assignable, Status status, String provenance) { }

    public record ValidationResult(boolean valid, String normalizedKey, List<String> errors, List<String> warnings) { }

    public record Policy(String contractVersion, String authorityMode, boolean registrationEnabled,
                         boolean productionActivationEnabled, List<String> invariants, List<String> blockers) { }

    public record Readiness(String decision, int definitions, int namespaces, int resources,
                            int actions, List<String> verifiedControls, List<String> blockers) { }
}
