package com.hyrrapp.common.contract.tenantrole;

import java.util.List;

public final class TenantRoleGovernanceDtos {
    private TenantRoleGovernanceDtos() { }

    public record Role(String canonicalId, String code, String scope, String owner,
                       List<String> eligibleMembershipStatuses, boolean protectedRole,
                       String status, String provenance) { }

    public record Policy(String contractVersion, String authorityMode,
                         List<String> scopes, List<String> boundaries,
                         boolean mutationEnabled, String activationDecision) { }

    public record Readiness(String decision, int companyRoleCount,
                            List<String> verifiedControls, List<String> blockedControls,
                            List<String> unverifiedControls) { }
}
