package com.hyrrapp.common.contract.machine;

import java.util.List;

public final class MachineIdentityGovernanceDtos {
    private MachineIdentityGovernanceDtos() { }

    public record Policy(String contractVersion, List<String> identityClasses,
                         List<String> authenticationMechanisms, List<String> mandatoryBoundaries,
                         boolean productionActivationEnabled, String activationDecision) { }

    public record Implementation(String component, String mechanism, String trustBoundary,
                                 String status, String evidence) { }

    public record Readiness(String decision, List<String> verifiedControls,
                            List<String> blockedControls, List<String> unverifiedControls) { }
}
