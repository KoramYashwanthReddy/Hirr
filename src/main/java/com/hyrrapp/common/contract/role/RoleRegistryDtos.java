package com.hyrrapp.common.contract.role;

import java.util.List;

public final class RoleRegistryDtos {
    private RoleRegistryDtos() { }

    public record RoleDefinition(String canonicalId, String code, String namespace,
                                 String category, String scope, String principalType,
                                 String status, String provenance) { }

    public record Policy(String contractVersion, String authorityMode,
                         List<String> namespaces, List<String> classifications,
                         boolean productionActivationEnabled, String activationDecision) { }

    public record Readiness(String decision, int coreRoleCount, int companyRoleCount,
                            List<String> verifiedControls, List<String> blockedControls,
                            List<String> unverifiedControls) { }

    public record MappingValidation(boolean valid, String source, String legacyCode,
                                    String canonicalId, String status, List<String> findings) { }

    public record PersistedRole(Long id, String canonicalId, String namespace, String code, Long tenantId,
                                String scope, String classification, String owner, String provenance,
                                String description, boolean protectedRole, String lifecycle, long version) { }
    public record PersistedMapping(Long id, Long roleId, Long tenantId, String source, String legacyCode,
                                   String provenance, String verificationState, long version) { }
    public record CommandResult(long id, long revision, String outcome) { }
    public record RoleVersion(long revision, String snapshot, Long actorId, String reason, java.time.Instant createdAt) { }
}
