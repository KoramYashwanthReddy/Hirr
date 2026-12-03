package com.hyrrapp.common.policy.enforcement.legacy;

import com.hyrrapp.common.contract.role.RoleRegistryDtos;
import com.hyrrapp.common.contract.role.RoleRegistryService;
import com.hyrrapp.common.policy.PolicyEvaluationModels.Outcome;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementRequest;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.TrustedContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Legacy Authorization Compatibility Adapter (Part K).
 * Translates legacy security outcomes into comparable diagnostic contracts without
 * fabricating equivalence or accepting insecure legacy ALLOW decisions as acceptable.
 */
@Service
@RequiredArgsConstructor
public class LegacyCompatibilityService {

    public static final String LEGACY_ADAPTER_VERSION = "1.0.0";

    private final RoleRegistryService roleRegistry;

    public record LegacyDecision(
            Outcome outcome,
            String reasonCode,
            List<String> obligations,
            List<String> limitations,
            boolean mappingAmbiguous,
            boolean securityDefectDetected,
            String legacyVersion
    ) { }

    public LegacyDecision evaluateLegacyEquivalent(EnforcementRequest request,
                                                   TrustedContext context,
                                                   Boolean explicitLegacyOutcome) {
        List<String> limitations = new ArrayList<>();
        limitations.add("NO_POLICY_VERSION_PROVENANCE");
        limitations.add("LIMITED_FIELD_OBLIGATION_PROVENANCE");

        if (request == null || context == null || !context.complete()) {
            return new LegacyDecision(Outcome.INDETERMINATE, "LEGACY_CONTEXT_INCOMPLETE",
                    List.of(), limitations, false, false, LEGACY_ADAPTER_VERSION);
        }

        boolean hasCanonicalRoleMatch = roleRegistry.definitions().stream()
                .map(RoleRegistryDtos.RoleDefinition::canonicalId)
                .anyMatch(context.effectiveRoles()::contains);
        if (!hasCanonicalRoleMatch && !context.effectiveRoles().isEmpty()) {
            return new LegacyDecision(Outcome.INDETERMINATE, "LEGACY_ROLE_MAPPING_AMBIGUOUS",
                    List.of(), limitations, true, false, LEGACY_ADAPTER_VERSION);
        }

        boolean mandatorySecurityViolated = !context.principal().accountEligible()
                || !context.principal().sessionValid()
                || (context.tenant().tenantRequired()
                && (!context.tenant().membershipVerified() || !context.tenant().companyEligible()))
                || (request.canonicalPermission() != null
                && context.explicitDenies().contains(request.canonicalPermission()));

        boolean legacyAllowed = explicitLegacyOutcome != null ? explicitLegacyOutcome : request.legacyAuthorizedHint();
        if (legacyAllowed && mandatorySecurityViolated) {
            return new LegacyDecision(Outcome.ALLOW, "LEGACY_ALLOW_VIOLATES_MANDATORY_SECURITY",
                    List.of(), limitations, false, true, LEGACY_ADAPTER_VERSION);
        }

        Outcome outcome = legacyAllowed ? Outcome.ALLOW : Outcome.DENY;
        String reason = legacyAllowed ? "LEGACY_GUARD_PERMITTED" : "LEGACY_GUARD_DENIED";
        List<String> legacyObligations = Set.of("FIELD_MASKING", "QUERY_RESTRICTION").stream()
                .filter(ob -> "QUERY_RESTRICTION".equals(ob) && context.tenant().tenantRequired())
                .toList();
        return new LegacyDecision(outcome, reason, legacyObligations, limitations, false, false, LEGACY_ADAPTER_VERSION);
    }
}
