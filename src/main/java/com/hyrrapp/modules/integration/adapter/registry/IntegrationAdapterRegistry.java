package com.hyrrapp.modules.integration.adapter.registry;

import com.hyrrapp.modules.integration.adapter.core.AdapterMetadata;
import com.hyrrapp.modules.integration.adapter.core.IntegrationAdapter;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

/**
 * Runtime registry for discovering and resolving executable integration adapters.
 */
public interface IntegrationAdapterRegistry {

    /**
     * Retrieves an adapter by its provider identifier.
     */
    Optional<IntegrationAdapter> getAdapter(String providerId);

    /**
     * Retrieves an adapter or throws ProviderNotSupportedException if absent.
     */
    IntegrationAdapter getRequiredAdapter(String providerId);

    /**
     * Checks whether an executable adapter is currently registered for the provider.
     */
    boolean hasAdapter(String providerId);

    /**
     * Returns all registered executable adapters.
     */
    Collection<IntegrationAdapter> getAllAdapters();

    /**
     * Returns the set of all registered provider IDs.
     */
    Set<String> getRegisteredProviderIds();

    /**
     * Retrieves metadata for a specific adapter.
     */
    AdapterMetadata getAdapterMetadata(String providerId);
}
