package com.hyrrapp.common.policy;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static com.hyrrapp.common.policy.PolicyRegistryModels.*;

/** Structural validation only. It neither evaluates nor activates policies. */
public final class PolicyDefinitionValidator {
    private static final Pattern IDENTIFIER = Pattern.compile("[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*");
    private static final Set<String> OPERATORS = Set.of("equals", "not_equals", "in", "not_in", "exists");

    public Validation validate(Definition definition) {
        List<String> errors = new ArrayList<>();
        if (definition == null) return new Validation(false, List.of("POLICY_REQUIRED"));
        if (!validIdentifier(definition.namespace())) errors.add("INVALID_NAMESPACE");
        if (!validIdentifier(definition.code())) errors.add("INVALID_CODE");
        if (definition.scope() == null || definition.classification() == null || definition.effect() == null) errors.add("MISSING_REQUIRED_METADATA");
        if (definition.scope() == Scope.COMPANY && definition.tenantId() == null) errors.add("COMPANY_SCOPE_REQUIRES_TENANT");
        if (definition.scope() == Scope.PLATFORM && definition.tenantId() != null) errors.add("PLATFORM_SCOPE_FORBIDS_TENANT");
        if (definition.revision() < 0) errors.add("INVALID_REVISION");
        if (definition.targets() == null || definition.targets().isEmpty()) errors.add("POLICY_TARGET_REQUIRED");
        if (definition.conditions() != null && definition.conditions().size() > 32) errors.add("CONDITION_LIMIT_EXCEEDED");
        if (definition.conditions() != null) definition.conditions().forEach(condition -> validateCondition(condition, errors));
        if (definition.lifecycle() != null && !Set.of(Lifecycle.DRAFT, Lifecycle.VALIDATED, Lifecycle.INVALID,
                Lifecycle.DEPRECATED, Lifecycle.ARCHIVED).contains(definition.lifecycle())) errors.add("UNSUPPORTED_LIFECYCLE");
        return new Validation(errors.isEmpty(), List.copyOf(errors));
    }

    public Lifecycle validatedLifecycle(Definition definition) {
        return validate(definition).valid() ? Lifecycle.VALIDATED : Lifecycle.INVALID;
    }

    private void validateCondition(Condition condition, List<String> errors) {
        if (condition == null || !validIdentifier(condition.attribute()) || !OPERATORS.contains(condition.operator())) {
            errors.add("INVALID_CONDITION");
        }
        if (condition != null && !"exists".equals(condition.operator()) && (condition.value() == null || condition.value().isBlank())) {
            errors.add("CONDITION_VALUE_REQUIRED");
        }
    }

    private boolean validIdentifier(String value) {
        return value != null && value.length() <= 120 && IDENTIFIER.matcher(value).matches();
    }
}
