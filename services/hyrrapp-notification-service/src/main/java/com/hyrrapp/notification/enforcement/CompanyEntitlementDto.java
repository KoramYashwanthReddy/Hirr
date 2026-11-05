package com.hyrrapp.notification.enforcement;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * Module 28: Company Subscription Entitlement Contract DTO.
 * Received from authoritative Billing Service or read from verified entitlement cache.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyEntitlementDto {

    private Long companyId;
    private String activePlan;
    private boolean subscriptionActive;
    private Set<String> entitledFeatures;
    private Map<String, Integer> featureQuotas;
    private Instant cachedAt;

    public boolean isFeatureEntitled(String entitlementId) {
        if (entitlementId == null || entitlementId.isBlank()) {
            return true;
        }
        if (!subscriptionActive) {
            return false;
        }
        return entitledFeatures != null && entitledFeatures.contains(entitlementId.trim());
    }

    public int getQuotaLimit(String featureKey, int defaultQuota) {
        if (featureQuotas != null && featureQuotas.containsKey(featureKey)) {
            return featureQuotas.get(featureKey);
        }
        return defaultQuota;
    }

    public Set<String> getEntitledFeatures() {
        return entitledFeatures != null ? Collections.unmodifiableSet(entitledFeatures) : Collections.emptySet();
    }
}

