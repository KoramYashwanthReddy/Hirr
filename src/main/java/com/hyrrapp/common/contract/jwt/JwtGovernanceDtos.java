package com.hyrrapp.common.contract.jwt;

import java.util.List;

public final class JwtGovernanceDtos {
    private JwtGovernanceDtos() { }
    public record Policy(String contractVersion, List<String> allowedAlgorithms, List<String> trustedIssuers,
                         List<String> trustedAudiences, List<String> tokenPurposes, List<String> mandatoryClaims,
                         boolean productionActivationEnabled, String activationDecision) { }
    public record Implementation(String component, String responsibility, String issuer, String audience,
                                 String subjectSemantics, String status, String evidence) { }
}
