package com.hyrrapp.common.contract.session;

import java.util.List;

public final class SessionGovernanceDtos {
    private SessionGovernanceDtos() { }

    public record Policy(String contractVersion, String sessionIdentifier,
                         List<String> lifecycleStates, List<String> protections,
                         List<String> persistenceAuthorities, boolean productionActivationEnabled,
                         String activationDecision) { }

    public record Implementation(String component, String responsibility,
                                 String status, String evidence) { }

    public record Readiness(String decision, List<String> verifiedControls,
                            List<String> blockedControls, List<String> unverifiedControls) { }
}
