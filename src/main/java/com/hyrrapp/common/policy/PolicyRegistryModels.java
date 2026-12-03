package com.hyrrapp.common.policy;

import java.util.List;
import java.util.Map;

/** Canonical policy metadata, deliberately non-enforcing until deployment governance exists. */
public final class PolicyRegistryModels {
    private PolicyRegistryModels() { }

    public enum Scope { PLATFORM, COMPANY }
    public enum Classification { AUTHORIZATION, TENANT_ISOLATION, DATA_PROTECTION, FIELD, CONTEXTUAL, EXPORT, INTEGRATION }
    public enum Effect { PERMIT, DENY, REQUIRE_ASSURANCE, RESTRICT }
    public enum Lifecycle { DRAFT, VALIDATED, INVALID, DEPRECATED, ARCHIVED }

    public record Definition(
            String policyId,
            String namespace,
            String code,
            Scope scope,
            Long tenantId,
            Classification classification,
            Effect effect,
            Map<String, String> targets,
            List<Condition> conditions,
            List<String> obligations,
            Lifecycle lifecycle,
            long revision) { }

    public record Condition(String attribute, String operator, String value) { }
    public record Validation(boolean valid, List<String> errors) { }
}
