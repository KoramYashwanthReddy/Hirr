package com.hyrrapp.common.fieldauth;

import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static com.hyrrapp.common.fieldauth.FieldAuthorizationModels.*;

/** Pure, fail-closed evaluator used by response, mutation, and export adapters. */
public final class FieldAuthorizationEvaluator {
    private final Map<String, FieldDefinition> definitions;

    public FieldAuthorizationEvaluator(Map<String, FieldDefinition> definitions) {
        this.definitions = Map.copyOf(definitions);
    }

    public FieldAuthorizationDecision evaluate(FieldAuthorizationRequest request) {
        FieldDefinition field = Optional.ofNullable(request)
                .map(item -> definitions.get(item.resourceType() + "." + item.fieldPath())).orElse(null);
        if (request == null || field == null) return denied("UNKNOWN_FIELD", field, request);
        if (!request.resourceAuthorized()) return denied("RESOURCE_ACCESS_DENIED", field, request);
        if (request.permissionOutcome() != CanonicalSecurityContracts.DecisionOutcome.ALLOW) {
            return denied("CANONICAL_PERMISSION_DENIED", field, request);
        }
        if (!field.supports(request.operation())) return denied("FIELD_OPERATION_DENIED", field, request);
        if (request.operation() == Operation.READ || request.operation() == Operation.EXPORT || request.operation() == Operation.DOWNLOAD) {
            if (field.sensitivity() == Sensitivity.SECRET) return denied("SECRET_FIELD_OMITTED", field, request);
            if (field.sensitivity() == Sensitivity.RESTRICTED && !request.rawRevelationApproved()) {
                return decision(true, Disclosure.MASK, "MASKING_REQUIRED", field, request);
            }
            return decision(true, Disclosure.DISCLOSE, "FIELD_ALLOWED", field, request);
        }
        return decision(true, Disclosure.DISCLOSE, "FIELD_ALLOWED", field, request);
    }

    public Map<String, Object> project(Map<String, ?> source, String resourceType, Map<String, FieldAuthorizationDecision> decisions) {
        java.util.LinkedHashMap<String, Object> target = new java.util.LinkedHashMap<>();
        if (source == null || decisions == null) return target;
        source.forEach((path, value) -> {
            FieldAuthorizationDecision decision = decisions.get(path);
            if (decision == null || decision.field() == null || !Objects.equals(resourceType, decision.field().resourceType())) return;
            if (!decision.permitted() || decision.disclosure() == Disclosure.OMIT) return;
            target.put(path, decision.disclosure() == Disclosure.MASK
                    ? SensitiveDataMasker.mask(value, decision.field().maskingProfile()) : value);
        });
        return Map.copyOf(target);
    }

    public void assertMutable(Map<String, ?> payload, String resourceType, Map<String, FieldAuthorizationDecision> decisions) {
        if (payload == null) return;
        payload.forEach((path, value) -> {
            FieldAuthorizationDecision decision = decisions == null ? null : decisions.get(path);
            if (decision == null || decision.field() == null || !Objects.equals(resourceType, decision.field().resourceType())
                    || !decision.permitted() || decision.disclosure() != Disclosure.DISCLOSE) {
                throw new FieldAuthorizationViolation("FIELD_MUTATION_DENIED:" + path);
            }
            if (value == null && !decision.field().supports(Operation.CLEAR)) {
                throw new FieldAuthorizationViolation("FIELD_CLEAR_DENIED:" + path);
            }
        });
    }

    private FieldAuthorizationDecision denied(String reason, FieldDefinition field, FieldAuthorizationRequest request) {
        return decision(false, Disclosure.OMIT, reason, field, request);
    }

    private FieldAuthorizationDecision decision(boolean permitted, Disclosure disclosure, String reason, FieldDefinition field, FieldAuthorizationRequest request) {
        return new FieldAuthorizationDecision(permitted, disclosure, reason, field,
                request == null ? null : request.correlationId(), Instant.now());
    }
}
