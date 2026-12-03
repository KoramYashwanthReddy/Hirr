package com.hyrrapp.common.contract.customrole;

import java.util.List;

public final class CustomRoleGovernanceDtos {
    private CustomRoleGovernanceDtos() { }

    public record Source(String component, String capability, String scope,
                         String lifecycle, String status, String provenance) { }

    public record Policy(String contractVersion, String authorityMode,
                         List<String> supportedScopes, List<String> lifecycleStates,
                         boolean mutationEnabled, String activationDecision) { }

    public record Readiness(String decision, int sourceCount, List<String> verifiedControls,
                            List<String> blockedControls, List<String> unverifiedControls) { }
}
