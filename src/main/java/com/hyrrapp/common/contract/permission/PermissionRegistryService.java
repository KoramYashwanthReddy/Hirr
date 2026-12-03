package com.hyrrapp.common.contract.permission;

import com.hyrrapp.modules.integration.permission.model.IntegrationPermission;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import com.hyrrapp.modules.company.security.VerificationPermission;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.support.authorization.entity.SupportPermission;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PermissionRegistryService {
    private final PermissionIdentifierNormalizer normalizer;

    public PermissionRegistryModels.Policy policy() {
        return new PermissionRegistryModels.Policy("1.0", "READ_ONLY_DISCOVERY_AND_VALIDATION", false, false,
                List.of("default deny", "unknown definitions never grant authority", "registration never assigns permissions",
                        "legacy catalogs remain unchanged", "wildcards are rejected"),
                List.of("canonical persistence and single-writer ownership are not verified",
                        "domain catalog consolidation is deferred to Module 17", "role-permission mapping is deferred to Module 18",
                        "previous modules 05-15 contain IMPLEMENTED_UNVERIFIED dependencies"));
    }

    public List<PermissionRegistryModels.PermissionDefinition> definitions() {
        Map<String, PermissionRegistryModels.PermissionDefinition> unique = new LinkedHashMap<>();
        addBoundaryIssuancePermissions(unique);
        for (SupportPermission permission : SupportPermission.values()) {
            add(unique, definition("support", permission.getPermissionId(), "SUPPORT", permission.name(),
                    "src/main/java/com/hyrrapp/modules/support/authorization/entity/SupportPermission.java"));
        }
        for (IntegrationPermission permission : IntegrationPermission.values()) {
            add(unique, definition("integration", sourceKey("integration", permission.name()), "INTEGRATION", permission.name(),
                    "src/main/java/com/hyrrapp/modules/integration/permission/model/IntegrationPermission.java"));
        }
        for (ReferralPermission permission : ReferralPermission.values()) {
            add(unique, definition("referral", sourceKey("referral", permission.name()), "REFERRAL", permission.name(),
                    "src/main/java/com/hyrrapp/modules/referral/model/ReferralPermission.java"));
        }
        for (BillingPermission permission : BillingPermission.values()) {
            add(unique, definition("billing", sourceKey("billing", permission.name()), "BILLING", permission.name(),
                    "src/main/java/com/hyrrapp/modules/billing/permission/BillingPermission.java"));
        }
        for (String permission : VerificationPermission.getAllPermissions()) {
            add(unique, definition("verification", permission, "VERIFICATION", permission,
                    "src/main/java/com/hyrrapp/modules/company/security/VerificationPermission.java"));
        }
        return unique.values().stream().sorted(Comparator.comparing(PermissionRegistryModels.PermissionDefinition::key)).toList();
    }

    /** AR-12 approved protected workflow permissions. Registration never assigns authority. */
    private void addBoundaryIssuancePermissions(Map<String, PermissionRegistryModels.PermissionDefinition> target) {
        for (String action : List.of("request", "approve", "issue", "activate", "revoke")) {
            String key = "iam.boundary." + action;
            add(target, new PermissionRegistryModels.PermissionDefinition(
                    "permission:" + key, key, "iam", "boundary", action, "IAM",
                    "POLICY-V1.0.0-proposed AR-12", PermissionRegistryModels.SourceType.VERIFIED_PERMISSION,
                    List.of(PermissionRegistryModels.ScopeType.PLATFORM, PermissionRegistryModels.ScopeType.COMPANY),
                    List.of(PermissionRegistryModels.PrincipalType.HUMAN),
                    PermissionRegistryModels.Sensitivity.PROTECTED, false, false,
                    PermissionRegistryModels.Status.REGISTERED,
                    "docs/modules/identity/08-authorization-policy/03-grant-boundary-authority-matrix.md"));
        }
    }

    public List<PermissionRegistryModels.PermissionDefinition> search(String query) {
        String needle = normalizer.normalize(query);
        return definitions().stream().filter(item -> needle.isBlank() || item.key().contains(needle)
                || item.namespace().contains(needle) || item.resource().contains(needle)
                || item.action().contains(needle)).toList();
    }

    public PermissionRegistryModels.ValidationResult validate(String key) {
        var result = normalizer.validate(key);
        if (!result.valid()) return result;
        long collisions = definitions().stream().filter(item -> item.key().equals(result.normalizedKey())).count();
        if (collisions > 1) {
            List<String> errors = new ArrayList<>(result.errors());
            errors.add("Normalized permission key collides with multiple source definitions");
            return new PermissionRegistryModels.ValidationResult(false, result.normalizedKey(), List.copyOf(errors), result.warnings());
        }
        return result;
    }

    public PermissionRegistryModels.Readiness readiness() {
        List<PermissionRegistryModels.PermissionDefinition> items = definitions();
        return new PermissionRegistryModels.Readiness("NO_GO", items.size(),
                Math.toIntExact(items.stream().map(PermissionRegistryModels.PermissionDefinition::namespace).distinct().count()),
                Math.toIntExact(items.stream().map(PermissionRegistryModels.PermissionDefinition::resource).distinct().count()),
                Math.toIntExact(items.stream().map(PermissionRegistryModels.PermissionDefinition::action).distinct().count()),
                List.of("existing source catalogs are discoverable", "normalization rejects malformed and wildcard keys",
                        "discovery does not mutate role assignments"),
                List.of("no authoritative persistence", "source semantics remain unverified", "no namespace ownership authority",
                        "no cross-domain canonical mapping", "no PostgreSQL or Redis verification for this registry"));
    }

    private void add(Map<String, PermissionRegistryModels.PermissionDefinition> target, PermissionRegistryModels.PermissionDefinition definition) {
        target.putIfAbsent(definition.key(), definition);
    }

    private String sourceKey(String namespace, String sourceName) {
        String prefix = namespace.toUpperCase(Locale.ROOT) + "_";
        String semanticName = sourceName.startsWith(prefix) ? sourceName.substring(prefix.length()) : sourceName;
        return namespace + "." + semanticName.toLowerCase(Locale.ROOT).replace('_', '.');
    }

    private PermissionRegistryModels.PermissionDefinition definition(String namespace, String key, String domain, String sourceName, String provenance) {
        String normalized = normalizer.normalize(key);
        String[] segments = normalized.split("\\.");
        String resource = segments.length > 1 ? segments[segments.length - 2] : "unknown";
        String action = segments.length > 0 ? segments[segments.length - 1] : "unknown";
        return new PermissionRegistryModels.PermissionDefinition("permission:" + normalized, normalized, namespace,
                resource, action, domain, sourceName, PermissionRegistryModels.SourceType.VERIFIED_PERMISSION,
                List.of(PermissionRegistryModels.ScopeType.PLATFORM, PermissionRegistryModels.ScopeType.COMPANY),
                List.of(PermissionRegistryModels.PrincipalType.HUMAN), PermissionRegistryModels.Sensitivity.STANDARD,
                false, false, PermissionRegistryModels.Status.DISCOVERED_UNVERIFIED, provenance);
    }
}
