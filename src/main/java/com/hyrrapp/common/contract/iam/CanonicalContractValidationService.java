package com.hyrrapp.common.contract.iam;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class CanonicalContractValidationService {
    public CanonicalSecurityContracts.ValidationResult validate(CanonicalContractDtos.ValidationRequest request) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if (!CanonicalSecurityContracts.CURRENT_VERSION.equals(request.contractVersion())) {
            errors.add("Unsupported contract version; no compatibility fallback grants access");
        }
        if (request.authorizationRequest() == null && request.authorizationDecision() == null) {
            errors.add("At least one contract payload is required");
        }
        if (request.authorizationRequest() != null) {
            var auth = request.authorizationRequest();
            if (auth.actor() == null || auth.actor().identity() == null) {
                errors.add("Authorization actor and identity are required");
            } else if (auth.actor().identity().type() == CanonicalSecurityContracts.IdentityType.HUMAN && auth.actor().identity().value().contains("@")) {
                warnings.add("Email-like identity values are compatibility input, not authoritative identity keys");
            }
            if (auth.scope() == null) {
                errors.add("Authorization scope is required");
            } else if (auth.scope().trustLevel() == CanonicalSecurityContracts.TrustLevel.UNTRUSTED) {
                errors.add("Untrusted scope cannot be used for authorization");
            }
            if (auth.resource() != null && auth.resource().tenantId() != null && auth.scope() != null && !auth.scope().scopeType().toLowerCase().contains("tenant")) {
                warnings.add("Tenant-bound resource should carry an explicitly tenant-scoped scope");
            }
        }
        if (request.authorizationDecision() != null && request.authorizationDecision().outcome() == CanonicalSecurityContracts.DecisionOutcome.ALLOW
                && request.authorizationDecision().authorityReference().isBlank()) {
            errors.add("ALLOW requires an explicit existing authority reference");
        }
        return new CanonicalSecurityContracts.ValidationResult(errors.isEmpty(), request.contractVersion(), List.copyOf(errors), List.copyOf(warnings), errors.isEmpty() ? "VALID" : "REJECTED");
    }
}
