package com.hyrrapp.search.index.multitenant;

/**
 * Multi-tenant data isolation strategy for HUSP search indices.
 */
public enum TenantIsolationStrategy {

    /**
     * Multiple tenants share the physical index, with tenant identity (companyId)
     * tagged onto each document and strictly enforced via server-side query filters.
     * Prevents shard explosion and scales to thousands of enterprise tenants.
     */
    SHARED_TENANT_AWARE,

    /**
     * Dedicated virtual namespace using filtered index aliases for enterprise
     * customers requiring virtual isolation.
     */
    DEDICATED_VIRTUAL_NAMESPACE,

    /**
     * Dedicated physical index and shard set for exceptional compliance requirements
     * (e.g. FedRAMP / strict single-tenant air-gapped instances).
     */
    ISOLATED_PHYSICAL_INDEX
}

