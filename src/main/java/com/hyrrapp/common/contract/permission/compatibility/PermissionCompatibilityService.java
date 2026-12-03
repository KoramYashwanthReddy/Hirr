package com.hyrrapp.common.contract.permission.compatibility;

import com.hyrrapp.common.contract.permission.PermissionRegistryModels;
import com.hyrrapp.common.contract.permission.PermissionRegistryService;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import com.hyrrapp.modules.company.security.VerificationPermission;
import com.hyrrapp.modules.integration.permission.model.IntegrationPermission;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.support.authorization.entity.SupportPermission;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PermissionCompatibilityService {
    private final PermissionRegistryService registry;

    public PermissionCompatibilityModels.Policy policy() {
        return new PermissionCompatibilityModels.Policy("1.0", false,
                List.of("exact key agreement is not semantic equivalence", "unknown mappings fail closed",
                        "mapping never grants roles or permissions", "legacy catalogs remain unchanged"),
                List.of("Module 16 is NO-GO", "semantic equivalence review is incomplete",
                        "no persisted mapping approval or history", "no active compatibility adapter"));
    }

    public List<PermissionCompatibilityModels.CatalogEntry> entries() {
        Set<String> canonical = registry.definitions().stream()
                .map(PermissionRegistryModels.PermissionDefinition::key).collect(java.util.stream.Collectors.toSet());
        List<PermissionCompatibilityModels.CatalogEntry> result = new ArrayList<>();
        for (SupportPermission value : SupportPermission.values()) result.add(entry("SUPPORT", value.name(), value.getPermissionId(), canonical, "src/main/java/com/hyrrapp/modules/support/authorization/entity/SupportPermission.java"));
        for (IntegrationPermission value : IntegrationPermission.values()) result.add(entry("INTEGRATION", value.name(), sourceKey("integration", value.name()), canonical, "src/main/java/com/hyrrapp/modules/integration/permission/model/IntegrationPermission.java"));
        for (ReferralPermission value : ReferralPermission.values()) result.add(entry("REFERRAL", value.name(), sourceKey("referral", value.name()), canonical, "src/main/java/com/hyrrapp/modules/referral/model/ReferralPermission.java"));
        for (BillingPermission value : BillingPermission.values()) result.add(entry("BILLING", value.name(), sourceKey("billing", value.name()), canonical, "src/main/java/com/hyrrapp/modules/billing/permission/BillingPermission.java"));
        for (String value : VerificationPermission.getAllPermissions()) result.add(entry("VERIFICATION", value, value, canonical, "src/main/java/com/hyrrapp/modules/company/security/VerificationPermission.java"));
        return result.stream().sorted(Comparator.comparing(PermissionCompatibilityModels.CatalogEntry::sourceCatalog)
                .thenComparing(PermissionCompatibilityModels.CatalogEntry::sourceIdentifier)).toList();
    }

    public List<PermissionCompatibilityModels.CatalogEntry> search(String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        return entries().stream().filter(item -> needle.isBlank()
                || item.sourceIdentifier().toLowerCase(Locale.ROOT).contains(needle)
                || item.proposedCanonicalKey().contains(needle)
                || item.sourceCatalog().toLowerCase(Locale.ROOT).contains(needle)).toList();
    }

    public PermissionCompatibilityModels.Readiness readiness() {
        List<PermissionCompatibilityModels.CatalogEntry> all = entries();
        return new PermissionCompatibilityModels.Readiness("NO_GO", 5, all.size(),
                count(all, PermissionCompatibilityModels.Classification.CANONICAL_EXACT_PENDING_REVIEW),
                count(all, PermissionCompatibilityModels.Classification.UNMAPPED),
                count(all, PermissionCompatibilityModels.Classification.AMBIGUOUS),
                List.of("five domain catalogs are discoverable", "source provenance is retained",
                        "no adapter is active", "mapping projection is read-only"),
                List.of("Module 16 canonical authority is not ready", "semantic equivalence is not verified",
                        "mapping approval/history persistence is absent", "authorization parity is unverified"));
    }

    private PermissionCompatibilityModels.CatalogEntry entry(String catalog, String source, String proposed,
                                                               Set<String> canonical, String provenance) {
        var classification = canonical.contains(proposed)
                ? PermissionCompatibilityModels.Classification.CANONICAL_EXACT_PENDING_REVIEW
                : PermissionCompatibilityModels.Classification.UNMAPPED;
        return new PermissionCompatibilityModels.CatalogEntry(catalog, source, proposed, provenance, classification, false);
    }

    private int count(List<PermissionCompatibilityModels.CatalogEntry> entries, PermissionCompatibilityModels.Classification classification) {
        return (int) entries.stream().filter(entry -> entry.classification() == classification).count();
    }

    private String sourceKey(String namespace, String sourceName) {
        String prefix = namespace.toUpperCase(Locale.ROOT) + "_";
        String semantic = sourceName.startsWith(prefix) ? sourceName.substring(prefix.length()) : sourceName;
        return namespace + "." + semantic.toLowerCase(Locale.ROOT).replace('_', '.');
    }
}
