package com.hyrrapp.modules.billing.cache;

import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class SubscriptionCacheKeyGenerator {

    public String getPublishedCatalogKey(String audience) {
        String aud = (audience != null && !audience.isBlank())
                ? audience.trim().toLowerCase(Locale.ROOT)
                : "all";
        return CacheCategory.PLAN_CATALOG.getKeyPrefix() + ":published:" + aud;
    }

    public String getPlanPriceKey(Long planVersionId, String currency) {
        String curr = (currency != null && !currency.isBlank())
                ? currency.trim().toUpperCase(Locale.ROOT)
                : "INR";
        return CacheCategory.PLAN_PRICING.getKeyPrefix() + ":" + planVersionId + ":" + curr;
    }

    public String getSubscriptionSummaryKey(Long subscriptionId) {
        return CacheCategory.SUBSCRIPTION_SUMMARY.getKeyPrefix() + ":" + subscriptionId;
    }

    public String getEntitlementKey(Long accountId, String featureKey) {
        String feat = (featureKey != null) ? featureKey.trim().toLowerCase(Locale.ROOT) : "default";
        return CacheCategory.ENTITLEMENTS.getKeyPrefix() + ":" + accountId + ":" + feat;
    }

    public String getUsageSummaryKey(Long accountId, String periodId, String metricKey) {
        return CacheCategory.USAGE_SUMMARY.getKeyPrefix() + ":" + accountId + ":" + periodId + ":" + metricKey.toLowerCase(Locale.ROOT);
    }

    public String getOrganizationBillingKey(Long organizationId) {
        return CacheCategory.ORGANIZATION_BILLING.getKeyPrefix() + ":" + organizationId;
    }

    public String getSuperAdminSettingsKey(String version) {
        String ver = (version != null && !version.isBlank()) ? version.trim() : "active";
        return CacheCategory.SUPER_ADMIN_SETTINGS.getKeyPrefix() + ":" + ver;
    }

    public String getGenerationTokenKey(CacheCategory category) {
        return "hirr:billing:gen:v1:" + category.name().toLowerCase(Locale.ROOT);
    }
}
