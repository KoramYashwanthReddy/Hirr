package com.hyrrapp.search.cache;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Deterministic, collision-resistant search cache key builder (Module 43).
 *
 * <p>Enforces strict partition isolation across operations, tenant scopes, authorization tiers,
 * and canonical normalized query/filter parameters. Prevents credentials, JWTs, and PII from
 * appearing in cache keys.</p>
 */
@Component
@RequiredArgsConstructor
public class SearchCacheKeyBuilder {

    private final SearchCacheProperties properties;
    private final SearchAuthorizationService authorizationService;

    public String buildUnifiedSearchKey(ValidatedSearchCriteria criteria) {
        String operation = "unified";
        String tenantScope = resolveTenantScope(criteria.getEffectiveTenantId());
        String authTier = resolveAuthTier(criteria.getPrincipal());
        String domainScope = (criteria.getEntityTypes() != null && !criteria.getEntityTypes().isEmpty())
                ? criteria.getEntityTypes().stream().map(SearchEntityType::getCode).sorted().collect(Collectors.joining(","))
                : "all";

        String normQuery = (criteria.getNormalizedQuery() != null && criteria.getNormalizedQuery().getNormalizedMatchingQuery() != null)
                ? criteria.getNormalizedQuery().getNormalizedMatchingQuery().trim().toLowerCase(Locale.ROOT)
                : (criteria.getSanitizedQuery() != null ? criteria.getSanitizedQuery().trim().toLowerCase(Locale.ROOT) : "_all_");

        String filterFingerprint = computeFilterFingerprint(
                criteria.getNormalizedFilterMap(),
                criteria.getSort(),
                criteria.getPage(),
                criteria.getSize()
        );

        return properties.getKeyPrefix() + operation + ":" + tenantScope + ":" + authTier + ":" + domainScope + ":" + normQuery + ":" + filterFingerprint;
    }

    public String buildAutocompleteKey(String normQuery, String domainFilter, Long effectiveTenantId, SearchPrincipal principal) {
        String operation = "ac";
        String tenantScope = resolveTenantScope(effectiveTenantId);
        String authTier = resolveAuthTier(principal);
        String domain = (domainFilter != null && !domainFilter.isBlank()) ? domainFilter.trim().toLowerCase(Locale.ROOT) : "all";
        String q = (normQuery != null && !normQuery.isBlank()) ? normQuery.trim().toLowerCase(Locale.ROOT) : "_empty_";

        return properties.getKeyPrefix() + operation + ":" + tenantScope + ":" + authTier + ":" + domain + ":" + q;
    }

    public String buildTypeaheadKey(String normQuery, String domainFilter, Long effectiveTenantId, SearchPrincipal principal) {
        String operation = "typeahead";
        String tenantScope = resolveTenantScope(effectiveTenantId);
        String authTier = resolveAuthTier(principal);
        String domain = (domainFilter != null && !domainFilter.isBlank()) ? domainFilter.trim().toLowerCase(Locale.ROOT) : "all";
        String q = (normQuery != null && !normQuery.isBlank()) ? normQuery.trim().toLowerCase(Locale.ROOT) : "_empty_";

        return properties.getKeyPrefix() + operation + ":" + tenantScope + ":" + authTier + ":" + domain + ":" + q;
    }

    public String buildSuggestionKey(String normQuery, Long effectiveTenantId, SearchPrincipal principal) {
        String operation = "suggest";
        String tenantScope = resolveTenantScope(effectiveTenantId);
        String authTier = resolveAuthTier(principal);
        String q = (normQuery != null && !normQuery.isBlank()) ? normQuery.trim().toLowerCase(Locale.ROOT) : "_empty_";

        return properties.getKeyPrefix() + operation + ":" + tenantScope + ":" + authTier + ":all:" + q;
    }

    public String buildFacetKey(Long companyId, SearchPrincipal principal) {
        String operation = "facets";
        String tenantScope = resolveTenantScope(companyId);
        String authTier = resolveAuthTier(principal);

        return properties.getKeyPrefix() + operation + ":" + tenantScope + ":" + authTier;
    }

    public String buildFacetKey(Long companyId, String authTier) {
        String operation = "facets";
        String tenantScope = resolveTenantScope(companyId);
        String tier = (authTier != null && !authTier.isBlank()) ? authTier : "PUBLIC";

        return properties.getKeyPrefix() + operation + ":" + tenantScope + ":" + tier;
    }

    public String resolveAuthTier(SearchPrincipal principal) {
        if (principal == null) {
            return "PUBLIC";
        }
        if (authorizationService.isPlatformAdmin(principal)) {
            return "ADMIN";
        }
        if (authorizationService.isRecruiterOrAdmin(principal)) {
            return "RECRUITER";
        }
        return "USER";
    }

    public String resolveTenantScope(Long tenantId) {
        return (tenantId != null && tenantId > 0) ? "t" + tenantId : "global";
    }

    private String computeFilterFingerprint(Map<String, Object> filterMap, String sort, int page, int size) {
        StringBuilder sb = new StringBuilder();
        sb.append("s=").append(sort != null ? sort : "relevance").append("&");
        sb.append("p=").append(page).append("&");
        sb.append("sz=").append(size).append("&");

        if (filterMap != null && !filterMap.isEmpty()) {
            List<String> sortedKeys = new ArrayList<>(filterMap.keySet());
            Collections.sort(sortedKeys);
            for (String key : sortedKeys) {
                sb.append(key).append("=").append(String.valueOf(filterMap.get(key))).append(";");
            }
        }

        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (int i = 0; i < Math.min(8, digest.length); i++) {
                String hex = Integer.toHexString(0xff & digest[i]);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            return String.valueOf(sb.toString().hashCode());
        }
    }
}
