package com.hyrrapp.common.policy.simulation;

import com.hyrrapp.common.policy.PolicyEvaluationModels.Decision;
import com.hyrrapp.common.policy.PolicyRegistryModels.Definition;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Contracts for non-authoritative policy diagnostics. */
public final class PolicySimulationModels {
    private PolicySimulationModels() { }

    public enum Mode { CURRENT, DRAFT, PROPOSED_RELEASE, HISTORICAL }
    public enum Impact { NO_CHANGE, ACCESS_EXPANSION, ACCESS_REGRESSION, SECURITY_RESTRICTION, INCOMPLETE }
    public enum Completeness { COMPLETE, INVALID_SCENARIO, UNSUPPORTED }

    public record Request(String simulationId, Mode mode, String callerId, String targetPrincipalId, Long tenantId,
                          String resourceType, String resourceId, String action, boolean baselineAuthorized,
                          Map<String, String> attributes, List<Definition> baselinePolicies, List<Definition> proposedPolicies,
                          Instant requestedAt) {
        public Request {
            attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
            baselinePolicies = baselinePolicies == null ? List.of() : List.copyOf(baselinePolicies);
            proposedPolicies = proposedPolicies == null ? List.of() : List.copyOf(proposedPolicies);
        }
    }

    public record Result(String simulationId, Mode mode, boolean nonAuthoritative, Completeness completeness,
                         Decision baselineDecision, Decision proposedDecision, Impact impact, String scenarioDigest,
                         Instant evaluatedAt, List<String> limitations) {
        public Result {
            limitations = limitations == null ? List.of() : List.copyOf(limitations);
        }
    }
}
