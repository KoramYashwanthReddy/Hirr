package com.hyrrapp.common.contract.domainrole;

import java.util.List;

public final class DomainRoleIntegrationDtos {
    private DomainRoleIntegrationDtos() { }

    public record Role(String canonicalId, String code, String domain, String owner,
                       String scope, List<String> boundaries, String status, String provenance) { }

    public record Policy(String contractVersion, String authorityMode,
                         List<String> domains, List<String> requiredBoundaries,
                         boolean mutationEnabled, String activationDecision) { }

    public record Readiness(String decision, int roleCount, List<String> verifiedControls,
                            List<String> blockedControls, List<String> unverifiedControls) { }
}
