package com.hyrrapp.common.policy.governance;

import com.hyrrapp.common.policy.PolicyRegistryModels.Condition;
import com.hyrrapp.common.policy.PolicyRegistryModels.Definition;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Canonical, complete representation used to bind validations, approvals and releases. */
public final class PolicyCanonicalizer {
    private PolicyCanonicalizer() { }

    public static String digest(Definition definition) {
        return sha256(serialize(definition));
    }

    public static String serialize(Definition definition) {
        if (definition == null) throw new IllegalArgumentException("POLICY_REQUIRED");
        return join(definition.policyId(), definition.namespace(), definition.code(), definition.scope(), definition.tenantId(),
                definition.classification(), definition.effect(), map(definition.targets()), conditions(definition.conditions()),
                list(definition.obligations()), definition.lifecycle(), definition.revision());
    }

    public static String manifestDigest(List<PolicyGovernanceModels.PolicyVersion> versions) {
        String manifest = versions.stream().sorted(Comparator.comparing(PolicyGovernanceModels.PolicyVersion::id))
                .map(version -> join(version.id(), version.digest(), version.number())).reduce("", (left, right) -> left + right);
        return sha256(manifest);
    }

    private static String conditions(List<Condition> values) {
        if (values == null) return "[]";
        return values.stream().map(value -> join(value.attribute(), value.operator(), value.value())).sorted().toList().toString();
    }

    private static String map(Map<String, String> values) {
        if (values == null) return "{}";
        return values.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> join(entry.getKey(), entry.getValue())).toList().toString();
    }

    private static String list(List<String> values) {
        return values == null ? "[]" : values.stream().sorted().toList().toString();
    }

    private static String join(Object... values) {
        return java.util.Arrays.stream(values).map(String::valueOf).map(value -> value.length() + ":" + value)
                .reduce("", (left, right) -> left + right);
    }

    private static String sha256(String value) {
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
}
