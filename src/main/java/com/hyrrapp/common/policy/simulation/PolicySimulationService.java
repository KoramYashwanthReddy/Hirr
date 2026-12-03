package com.hyrrapp.common.policy.simulation;

import com.hyrrapp.common.policy.PolicyEvaluationEngine;
import com.hyrrapp.common.policy.PolicyEvaluationModels;
import com.hyrrapp.common.policy.PolicyRegistryModels.Definition;
import com.hyrrapp.common.policy.PolicyRegistryModels.Lifecycle;
import com.hyrrapp.common.policy.governance.PolicyCanonicalizer;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

import static com.hyrrapp.common.policy.simulation.PolicySimulationModels.*;

/** Reuses policy-evaluation semantics while preventing a simulated result from becoming authority. */
public final class PolicySimulationService {
    @FunctionalInterface
    public interface VisibilityAuthorizer {
        boolean canInspect(String callerId, String targetPrincipalId, Long tenantId);
    }

    private final PolicyEvaluationEngine evaluator;
    private final VisibilityAuthorizer visibility;
    private final Clock clock;

    public PolicySimulationService(PolicyEvaluationEngine evaluator, VisibilityAuthorizer visibility, Clock clock) {
        this.evaluator = Objects.requireNonNull(evaluator, "evaluator");
        this.visibility = Objects.requireNonNull(visibility, "visibility");
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    public Result simulate(Request request) {
        Instant now = clock.instant();
        if (!valid(request)) return invalid(request, now, "SIMULATION_REQUEST_INCOMPLETE");
        if (!visibility.canInspect(request.callerId(), request.targetPrincipalId(), request.tenantId())) {
            throw new SecurityException("SIMULATION_VISIBILITY_DENIED");
        }
        PolicyEvaluationModels.Request evaluation = new PolicyEvaluationModels.Request(request.targetPrincipalId(), request.tenantId(),
                request.resourceType(), request.resourceId(), request.action(), request.baselineAuthorized(), request.attributes(), now);
        PolicyEvaluationModels.Decision baseline = evaluator.evaluate(evaluation, eligible(request.baselinePolicies()));
        PolicyEvaluationModels.Decision proposed = evaluator.evaluate(evaluation, eligible(request.proposedPolicies()));
        return new Result(request.simulationId(), request.mode(), true, Completeness.COMPLETE, baseline, proposed,
                impact(baseline, proposed), digest(request), now,
                List.of("SIMULATION_NON_AUTHORITATIVE", "PRODUCTION_AUTHORIZATION_MUST_BE_REEVALUATED"));
    }

    private boolean valid(Request request) {
        return request != null && request.simulationId() != null && !request.simulationId().isBlank()
                && request.mode() != null && request.callerId() != null && request.targetPrincipalId() != null
                && request.resourceType() != null && request.action() != null && request.tenantId() != null;
    }

    private Result invalid(Request request, Instant now, String limitation) {
        return new Result(request == null ? null : request.simulationId(), request == null ? null : request.mode(), true,
                Completeness.INVALID_SCENARIO, null, null, Impact.INCOMPLETE, null, now, List.of(limitation));
    }

    private List<Definition> eligible(List<Definition> policies) {
        return policies.stream().filter(Objects::nonNull).map(this::forSimulation).toList();
    }

    private Definition forSimulation(Definition policy) {
        return new Definition(policy.policyId(), policy.namespace(), policy.code(), policy.scope(), policy.tenantId(), policy.classification(),
                policy.effect(), policy.targets(), policy.conditions(), policy.obligations(), Lifecycle.VALIDATED, policy.revision());
    }

    private Impact impact(PolicyEvaluationModels.Decision baseline, PolicyEvaluationModels.Decision proposed) {
        if (baseline.candidateOutcome() == proposed.candidateOutcome()) return Impact.NO_CHANGE;
        if (proposed.reasonCode().equals("EXPLICIT_POLICY_DENY")) return Impact.SECURITY_RESTRICTION;
        return proposed.candidateOutcome() == PolicyEvaluationModels.Outcome.ALLOW ? Impact.ACCESS_EXPANSION : Impact.ACCESS_REGRESSION;
    }

    private String digest(Request request) {
        String content = request.mode() + "|" + request.targetPrincipalId() + "|" + request.tenantId() + "|" + request.resourceType()
                + "|" + request.resourceId() + "|" + request.action() + "|" + request.baselinePolicies().stream()
                .map(PolicyCanonicalizer::serialize).sorted().toList() + "|" + request.proposedPolicies().stream()
                .map(PolicyCanonicalizer::serialize).sorted().toList();
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
}
