package com.hyrrapp.modules.integration.adapter.registry.impl;

import com.hyrrapp.modules.integration.adapter.core.AdapterMetadata;
import com.hyrrapp.modules.integration.adapter.core.IntegrationAdapter;
import com.hyrrapp.modules.integration.adapter.core.ProviderNotSupportedException;
import com.hyrrapp.modules.integration.adapter.registry.IntegrationAdapterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spring-managed runtime registry for integration adapters.
 * Discovers all IntegrationAdapter beans automatically upon application startup,
 * enforces provider ID uniqueness, and provides thread-safe resolution.
 */
@Slf4j
@Component
public class IntegrationAdapterRegistryImpl implements IntegrationAdapterRegistry {

    private final Map<String, IntegrationAdapter> adapters = new ConcurrentHashMap<>();

    public IntegrationAdapterRegistryImpl(List<IntegrationAdapter> adapterBeans) {
        if (adapterBeans != null) {
            for (IntegrationAdapter adapter : adapterBeans) {
                registerAdapter(adapter);
            }
        }
    }

    @PostConstruct
    public void init() {
        log.info("IntegrationAdapterRegistry initialized with {} executable adapters: {}",
                adapters.size(), adapters.keySet());
    }

    /**
     * Programmatically registers an adapter. Useful for dynamic extension or testing.
     */
    public synchronized void registerAdapter(IntegrationAdapter adapter) {
        Objects.requireNonNull(adapter, "Adapter cannot be null");
        String providerId = normalizeProviderId(adapter.getProviderId());

        if (providerId == null || providerId.isBlank()) {
            throw new IllegalArgumentException("Adapter providerId cannot be null or blank: " + adapter.getClass().getName());
        }

        if (adapters.containsKey(providerId)) {
            IntegrationAdapter existing = adapters.get(providerId);
            throw new IllegalStateException(String.format(
                    "Duplicate provider adapter registration detected for '%s': existing %s, conflicting %s",
                    providerId, existing.getClass().getName(), adapter.getClass().getName()));
        }

        adapters.put(providerId, adapter);
        log.info("Registered provider adapter: id='{}', class={}", providerId, adapter.getClass().getSimpleName());
    }

    @Override
    public Optional<IntegrationAdapter> getAdapter(String providerId) {
        if (providerId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(adapters.get(normalizeProviderId(providerId)));
    }

    @Override
    public IntegrationAdapter getRequiredAdapter(String providerId) {
        return getAdapter(providerId)
                .orElseThrow(() -> new ProviderNotSupportedException(providerId));
    }

    @Override
    public boolean hasAdapter(String providerId) {
        if (providerId == null) {
            return false;
        }
        return adapters.containsKey(normalizeProviderId(providerId));
    }

    @Override
    public Collection<IntegrationAdapter> getAllAdapters() {
        return Collections.unmodifiableCollection(adapters.values());
    }

    @Override
    public Set<String> getRegisteredProviderIds() {
        return Collections.unmodifiableSet(adapters.keySet());
    }

    @Override
    public AdapterMetadata getAdapterMetadata(String providerId) {
        return getRequiredAdapter(providerId).getMetadata();
    }

    private String normalizeProviderId(String id) {
        return id != null ? id.trim().toLowerCase() : null;
    }
}
