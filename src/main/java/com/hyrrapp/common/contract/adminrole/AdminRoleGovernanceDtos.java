package com.hyrrapp.common.contract.adminrole;

import java.util.List;

public final class AdminRoleGovernanceDtos {
    private AdminRoleGovernanceDtos() { }

    public record Role(String canonicalId, String code, String className, String owner,
                       String scope, boolean protectedRole, boolean selfModificationBlocked,
                       String status, String provenance) { }

    public record Policy(String contractVersion, String authorityMode,
                         List<String> protectedBoundaries, List<String> actionClasses,
                         boolean mutationEnabled, String activationDecision) { }

    public record Readiness(String decision, int discoveredRoleCount,
                            List<String> verifiedControls, List<String> blockedControls,
                            List<String> unverifiedControls) { }
}
