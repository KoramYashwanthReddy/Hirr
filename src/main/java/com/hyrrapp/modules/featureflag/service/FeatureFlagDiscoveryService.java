package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.billing.catalog.SubscriptionFeatureCatalogService;
import com.hyrrapp.modules.billing.catalog.dto.FeatureCatalogDto;
import com.hyrrapp.modules.featureflag.dto.FeatureCatalogDiscoveryResponse;
import com.hyrrapp.modules.featureflag.dto.FeatureCatalogDiscoveryResponse.DiscoveredFeatureItem;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class FeatureFlagDiscoveryService {

    private final SubscriptionFeatureCatalogService subscriptionFeatureCatalogService;
    private final FeatureFlagRepository featureFlagRepository;

    @Transactional(readOnly = true)
    public FeatureCatalogDiscoveryResponse discoverCatalog() {
        List<FeatureFlag> registeredFlags = featureFlagRepository.findAll();
        Set<String> registeredKeys = new HashSet<>();
        Set<String> categories = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> modules = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> owners = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> scopes = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        Map<String, DiscoveredFeatureItem> itemsByKey = new LinkedHashMap<>();

        for (FeatureFlag flag : registeredFlags) {
            String key = flag.getFlagKey() != null ? flag.getFlagKey().trim().toUpperCase() : "";
            if (!key.isBlank()) {
                registeredKeys.add(key);
                itemsByKey.putIfAbsent(key, DiscoveredFeatureItem.builder()
                        .flagKey(key)
                        .sourceKey(key)
                        .name(flag.getName())
                        .description(flag.getDescription())
                        .category(flag.getCategory())
                        .moduleName(flag.getModuleName())
                        .targetingScope(flag.getTargetingScope())
                        .alreadyRegistered(true)
                        .source("FEATURE_REGISTRY")
                        .build());
            }
            addIfPresent(categories, flag.getCategory());
            addIfPresent(modules, flag.getModuleName());
            addIfPresent(owners, flag.getOwner());
            addIfPresent(scopes, flag.getTargetingScope());
        }

        List<FeatureCatalogDto> catalogEntries = subscriptionFeatureCatalogService.listFeatures(null, null, null, null, null);
        for (FeatureCatalogDto entry : catalogEntries) {
            String normalizedKey = normalizeFlagKey(entry.getFeatureKey());
            if (normalizedKey.length() < 3) continue;

            String categoryName = entry.getCategory() != null ? entry.getCategory().name() : null;
            String audienceScope = entry.getAudience() != null ? entry.getAudience().name() : null;
            addIfPresent(categories, categoryName);
            addIfPresent(scopes, audienceScope);

            itemsByKey.putIfAbsent(normalizedKey, DiscoveredFeatureItem.builder()
                    .flagKey(normalizedKey)
                    .sourceKey(entry.getFeatureKey())
                    .name(entry.getDisplayName() != null ? entry.getDisplayName() : normalizedKey)
                    .description(entry.getDescription())
                    .category(categoryName)
                    .moduleName(extractModuleFromKey(entry.getFeatureKey()))
                    .targetingScope(audienceScope)
                    .alreadyRegistered(registeredKeys.contains(normalizedKey))
                    .source("PLATFORM_CATALOG")
                    .build());
        }

        List<DiscoveredFeatureItem> sortedItems = new ArrayList<>(itemsByKey.values());
        sortedItems.sort(Comparator.comparing(DiscoveredFeatureItem::isAlreadyRegistered)
                .thenComparing(DiscoveredFeatureItem::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));

        return FeatureCatalogDiscoveryResponse.builder()
                .implementedFeatures(sortedItems)
                .categories(new ArrayList<>(categories))
                .modules(new ArrayList<>(modules))
                .owners(new ArrayList<>(owners))
                .targetingScopes(new ArrayList<>(scopes))
                .build();
    }

    private String normalizeFlagKey(String raw) {
        if (raw == null) return "";
        String normalized = raw.trim().toUpperCase().replaceAll("[^A-Z0-9_]+", "_").replaceAll("^_+|_+$", "");
        return normalized.length() > 100 ? normalized.substring(0, 100) : normalized;
    }

    private String extractModuleFromKey(String raw) {
        if (raw == null || !raw.contains(".")) return null;
        return raw.substring(0, raw.indexOf('.')).trim();
    }

    private void addIfPresent(Set<String> target, String value) {
        if (value != null && !value.isBlank()) {
            target.add(value.trim());
        }
    }
}
