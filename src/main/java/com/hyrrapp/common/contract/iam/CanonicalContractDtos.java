package com.hyrrapp.common.contract.iam;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class CanonicalContractDtos {
    private CanonicalContractDtos() { }
    public record Vocabulary(String version, List<String> identityTypes, List<String> identityStatuses,
                             List<String> contextTypes, List<String> trustLevels, List<String> decisionOutcomes,
                             List<String> invariants) { }
    public record Catalog(String module, String status, String version, List<String> contracts,
                          List<String> compatibilityRules, List<String> nonGoals) { }
    public record ValidationRequest(@NotBlank @Size(max = 16) String contractVersion,
                                    @Valid CanonicalSecurityContracts.AuthorizationRequest authorizationRequest,
                                    @Valid CanonicalSecurityContracts.AuthorizationDecision authorizationDecision) { }
}
