package com.hyrrapp.common.policy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.hyrrapp.common.policy.PolicyEvaluationModels.*;
import static com.hyrrapp.common.policy.PolicyRegistryModels.*;

/**
 * Deterministic canonical policy evaluator.
 * Preserves fail-closed diagnostic behavior for unverified/unreleased policy lists while supporting
 * verified active-release evaluation with mandatory obligations and completeness reporting.
 */
public final class PolicyEvaluationEngine {
    public static final String EVALUATOR_VERSION = "2.0.0";

    public enum Completeness {
        COMPLETE,
        INCOMPLETE,
        INDETERMINATE,
        UNSUPPORTED,
        INVALID_CONTEXT,
        STALE
    }

    public record AuthoritativeEvaluation(
            Outcome outcome,
            Completeness completeness,
            String reasonCode,
            List<String> obligations,
            List<Trace> traces,
            String evaluatorVersion,
            Instant evaluatedAt
    ) {
        public AuthoritativeEvaluation {
            obligations = obligations == null ? List.of() : List.copyOf(obligations);
            traces = traces == null ? List.of() : List.copyOf(traces);
        }
    }

    public Decision evaluate(Request request, List<Definition> policies) {
        Instant now = request == null || request.evaluatedAt() == null ? Instant.now() : request.evaluatedAt();
        if (request == null || !request.baselineAuthorized()) return denied("BASELINE_AUTHORIZATION_DENIED", List.of(), now);
        if (policies == null) return denied("POLICY_SOURCE_UNAVAILABLE", List.of(), now);

        List<Trace> traces = new ArrayList<>();
        boolean permitCandidate = false;
        for (Definition policy : policies) {
            if (policy == null || policy.lifecycle() != Lifecycle.VALIDATED) continue;
            boolean applicable = appliesScope(policy, request) && targetMatches(policy.targets(), request);
            boolean matched = applicable && conditionsMatch(policy.conditions(), request.attributes());
            traces.add(new Trace(policy.policyId(), applicable, matched, matched ? "MATCHED" : "NOT_APPLICABLE"));
            if (!matched) continue;
            if (policy.effect() == Effect.DENY || policy.effect() == Effect.RESTRICT) return denied("EXPLICIT_POLICY_DENY", traces, now);
            if (policy.effect() == Effect.PERMIT) permitCandidate = true;
        }
        if (!permitCandidate) return denied("NO_POLICY_PERMIT_CANDIDATE", traces, now);
        // Module 36 has no approved publication/deployment state. A policy
        // candidate must not become an authority independently of canonical IAM.
        return new Decision(Outcome.DENY, Outcome.ALLOW, "POLICY_DEPLOYMENT_NOT_AUTHORIZED", List.copyOf(traces), now);
    }

    /**
     * Evaluates an authoritative policy release snapshot. Only invoked by governed PDP/PEP paths
     * after active release digest and security revision checks succeed.
     */
    public AuthoritativeEvaluation evaluateAuthoritative(
            Request request,
            List<Definition> activePolicies,
            boolean releaseVerified,
            boolean contextComplete) {
        Instant now = request == null || request.evaluatedAt() == null ? Instant.now() : request.evaluatedAt();
        if (request == null || request.principalId() == null || request.principalId().isBlank()
                || request.resourceType() == null || request.resourceType().isBlank()
                || request.action() == null || request.action().isBlank()) {
            return new AuthoritativeEvaluation(Outcome.INDETERMINATE, Completeness.INVALID_CONTEXT,
                    "AUTHORIZATION_CONTEXT_INVALID", List.of(), List.of(), EVALUATOR_VERSION, now);
        }
        if (!contextComplete) {
            return new AuthoritativeEvaluation(Outcome.INDETERMINATE, Completeness.INCOMPLETE,
                    "AUTHORIZATION_CONTEXT_INCOMPLETE", List.of(), List.of(), EVALUATOR_VERSION, now);
        }
        if (!releaseVerified || activePolicies == null) {
            return new AuthoritativeEvaluation(Outcome.INDETERMINATE, Completeness.STALE,
                    "POLICY_RELEASE_UNVERIFIED", List.of(), List.of(), EVALUATOR_VERSION, now);
        }
        if (!request.baselineAuthorized()) {
            return new AuthoritativeEvaluation(Outcome.DENY, Completeness.COMPLETE,
                    "BASELINE_AUTHORIZATION_DENIED", List.of(), List.of(), EVALUATOR_VERSION, now);
        }

        List<Trace> traces = new ArrayList<>();
        Set<String> obligations = new LinkedHashSet<>();
        boolean permitMatched = false;
        boolean stepUpRequired = false;

        for (Definition policy : activePolicies) {
            if (policy == null || policy.lifecycle() != Lifecycle.VALIDATED) {
                continue;
            }
            boolean applicable = appliesScope(policy, request) && targetMatches(policy.targets(), request);
            if (!applicable) {
                traces.add(new Trace(policy.policyId(), false, false, "NOT_APPLICABLE"));
                continue;
            }
            ConditionResult conditionResult = evaluateConditions(policy.conditions(), request.attributes());
            if (conditionResult == ConditionResult.UNSUPPORTED) {
                traces.add(new Trace(policy.policyId(), true, false, "UNSUPPORTED_CONDITION_OPERATOR"));
                return new AuthoritativeEvaluation(Outcome.INDETERMINATE, Completeness.UNSUPPORTED,
                        "UNSUPPORTED_POLICY_SEMANTICS", List.of(), traces, EVALUATOR_VERSION, now);
            }
            boolean matched = conditionResult == ConditionResult.MATCHED;
            traces.add(new Trace(policy.policyId(), true, matched, matched ? "MATCHED" : "CONDITION_NOT_MET"));
            if (!matched) {
                continue;
            }
            if (policy.obligations() != null) {
                policy.obligations().stream().filter(Objects::nonNull).map(String::trim)
                        .filter(s -> !s.isBlank()).forEach(obligations::add);
            }
            if (policy.effect() == Effect.DENY) {
                return new AuthoritativeEvaluation(Outcome.DENY, Completeness.COMPLETE,
                        "EXPLICIT_POLICY_DENY", List.copyOf(obligations), traces, EVALUATOR_VERSION, now);
            }
            if (policy.effect() == Effect.RESTRICT) {
                if (policy.obligations() == null || policy.obligations().isEmpty()) {
                    return new AuthoritativeEvaluation(Outcome.DENY, Completeness.COMPLETE,
                            "EXPLICIT_POLICY_RESTRICTION", List.copyOf(obligations), traces, EVALUATOR_VERSION, now);
                }
            } else if (policy.effect() == Effect.REQUIRE_ASSURANCE) {
                stepUpRequired = true;
                obligations.add("STEP_UP_AUTH");
            } else if (policy.effect() == Effect.PERMIT) {
                permitMatched = true;
            }
        }

        if (!permitMatched) {
            return new AuthoritativeEvaluation(Outcome.DENY, Completeness.COMPLETE,
                    "DEFAULT_DENY_NO_PERMIT", List.copyOf(obligations), traces, EVALUATOR_VERSION, now);
        }
        String reason = stepUpRequired ? "PERMIT_WITH_MANDATORY_ASSURANCE" : "POLICY_PERMITTED";
        return new AuthoritativeEvaluation(Outcome.ALLOW, Completeness.COMPLETE,
                reason, List.copyOf(obligations), traces, EVALUATOR_VERSION, now);
    }

    private enum ConditionResult { MATCHED, NOT_MATCHED, UNSUPPORTED }

    private boolean appliesScope(Definition policy, Request request) {
        return (policy.scope() == Scope.PLATFORM && policy.tenantId() == null)
                || (policy.scope() == Scope.COMPANY && policy.tenantId() != null && policy.tenantId().equals(request.tenantId()));
    }

    private boolean targetMatches(Map<String, String> targets, Request request) {
        return targets != null && equalsOrAbsent(targets.get("resourceType"), request.resourceType())
                && equalsOrAbsent(targets.get("action"), request.action());
    }

    private boolean conditionsMatch(List<Condition> conditions, Map<String, String> attributes) {
        return evaluateConditions(conditions, attributes) == ConditionResult.MATCHED;
    }

    private ConditionResult evaluateConditions(List<Condition> conditions, Map<String, String> attributes) {
        if (conditions == null || conditions.isEmpty()) return ConditionResult.MATCHED;
        for (Condition condition : conditions) {
            if (condition == null || condition.operator() == null) return ConditionResult.UNSUPPORTED;
            String actual = attributes == null ? null : attributes.get(condition.attribute());
            ConditionResult result = switch (condition.operator()) {
                case "exists" -> actual != null ? ConditionResult.MATCHED : ConditionResult.NOT_MATCHED;
                case "equals" -> Objects.equals(actual, condition.value()) ? ConditionResult.MATCHED : ConditionResult.NOT_MATCHED;
                case "not_equals" -> (actual != null && !Objects.equals(actual, condition.value()))
                        ? ConditionResult.MATCHED : ConditionResult.NOT_MATCHED;
                case "in" -> (actual != null && splitCsv(condition.value()).contains(actual))
                        ? ConditionResult.MATCHED : ConditionResult.NOT_MATCHED;
                case "not_in" -> (actual != null && !splitCsv(condition.value()).contains(actual))
                        ? ConditionResult.MATCHED : ConditionResult.NOT_MATCHED;
                default -> ConditionResult.UNSUPPORTED;
            };
            if (result != ConditionResult.MATCHED) return result;
        }
        return ConditionResult.MATCHED;
    }

    private Set<String> splitCsv(String value) {
        if (value == null || value.isBlank()) return Set.of();
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isBlank())
                .collect(java.util.stream.Collectors.toSet());
    }

    private Decision denied(String reason, List<Trace> traces, Instant now) {
        return new Decision(Outcome.DENY, Outcome.DENY, reason, List.copyOf(traces), now);
    }

    private boolean equalsOrAbsent(String target, String actual) {
        return target == null || target.equals(actual);
    }
}
