package com.hyrrapp.common.contract.lifecycle;

import java.util.List;

public final class IdentityLifecycleGovernanceDtos {
    private IdentityLifecycleGovernanceDtos() { }

    public record Policy(String contractVersion, List<String> statuses,
                         List<String> revocationSignals, List<String> protectedSurfaces,
                         boolean productionActivationEnabled, String activationDecision) { }

    public record Implementation(String component, String responsibility,
                                 String status, String evidence) { }

    public record Readiness(String decision, List<String> verifiedControls,
                            List<String> blockedControls, List<String> unverifiedControls) { }
}
