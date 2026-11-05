package com.hyrrapp.search.index.multitenant;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe Canonical Index Registry for HUSP managed index families.
 * Tracks lifecycle states, naming validation, alias resolutions, and destructive-operation safeguards.
 */
@Slf4j
@Component
public class CanonicalIndexRegistry {

    private final Map<IndexFamily, IndexFamilyMetadata> registry = new ConcurrentHashMap<>();
    private volatile boolean destructiveOperationsPermitted = false;

    public CanonicalIndexRegistry() {
        initializeDefaultFamilies();
    }

    private void initializeDefaultFamilies() {
        for (IndexFamily family : IndexFamily.values()) {
            IndexFamilyMetadata meta = IndexFamilyMetadata.builder()
                    .family(family)
                    .lifecycleState(IndexLifecycleState.PLANNED)
                    .shards(1)
                    .replicas(0)
                    .schemaVersion(family.getSchemaVersion())
                    .strictDynamicMapping(true)
                    .readAlias(family.getReadAlias())
                    .writeAlias(family.getWriteAlias())
                    .tenantScoped(family.isTenantScoped())
                    .isolationStrategy(family.getIsolationStrategy())
                    .updatedAt(LocalDateTime.now())
                    .lastProvisioningMessage("Initialized in PLANNED state")
                    .build();

            registry.put(family, meta);
        }
        log.info("Initialized CanonicalIndexRegistry with {} managed index families: {}",
                registry.size(), Arrays.toString(IndexFamily.values()));
    }

    public IndexFamilyMetadata get(IndexFamily family) {
        Objects.requireNonNull(family, "IndexFamily must not be null");
        IndexFamilyMetadata meta = registry.get(family);
        if (meta == null) {
            throw new IllegalArgumentException("Index family not registered: " + family);
        }
        return meta;
    }

    public Optional<IndexFamilyMetadata> findByPhysicalIndex(String physicalName) {
        if (physicalName == null || physicalName.isBlank()) return Optional.empty();
        return registry.values().stream()
                .filter(m -> m.getActivePhysicalIndexName().equalsIgnoreCase(physicalName.trim()) ||
                             m.getFamily().getPhysicalIndexName().equalsIgnoreCase(physicalName.trim()))
                .findFirst();
    }

    public Optional<IndexFamilyMetadata> findByAlias(String alias) {
        if (alias == null || alias.isBlank()) return Optional.empty();
        return registry.values().stream()
                .filter(m -> m.getFamily().getReadAlias().equalsIgnoreCase(alias.trim()) ||
                             m.getFamily().getWriteAlias().equalsIgnoreCase(alias.trim()))
                .findFirst();
    }

    public IndexFamily resolveTarget(String target) {
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("Index target name must not be blank");
        }
        String trimmed = target.trim();
        for (IndexFamily family : IndexFamily.values()) {
            if (family.matchesTarget(trimmed)) {
                return family;
            }
        }
        throw new IllegalArgumentException("Unapproved or unregistered search index target: '" + target + "'");
    }

    public synchronized void updateLifecycleState(IndexFamily family, IndexLifecycleState newState, String message) {
        IndexFamilyMetadata meta = get(family);
        IndexLifecycleState current = meta.getLifecycleState();

        if (!current.canTransitionTo(newState)) {
            throw new IllegalStateException(String.format(
                    "Illegal index lifecycle transition for family [%s]: cannot transition from [%s] to [%s]",
                    family.name(), current, newState
            ));
        }

        meta.setLifecycleState(newState);
        meta.setLastProvisioningMessage(message != null ? message : "State transitioned to " + newState);
        meta.setUpdatedAt(LocalDateTime.now());
        log.info("Index family [{}] transitioned from [{}] to [{}] - Reason: {}",
                family.name(), current, newState, message);
    }

    public synchronized void updateActiveIndex(IndexFamily family, String physicalIndex, int schemaVersion, String message) {
        IndexFamilyMetadata meta = get(family);
        String oldIndex = meta.getActivePhysicalIndexName();
        meta.setActivePhysicalIndex(physicalIndex);
        meta.setSchemaVersion(schemaVersion);
        meta.setUpdatedAt(LocalDateTime.now());
        meta.setLastProvisioningMessage(message != null ? message : "Active physical index updated to " + physicalIndex);
        log.info("Index family [{}] active physical index updated from [{}] to [{}] (schema v{}) - Reason: {}",
                family.name(), oldIndex, physicalIndex, schemaVersion, message);
    }

    public Collection<IndexFamilyMetadata> getAll() {
        return Collections.unmodifiableCollection(registry.values());
    }

    public int size() {
        return registry.size();
    }

    public boolean isDestructiveOperationPermitted() {
        return destructiveOperationsPermitted;
    }

    public synchronized void setDestructiveOperationPermitted(boolean permitted) {
        if (permitted) {
            log.warn("SECURITY ALERT: Destructive index operations have been enabled on CanonicalIndexRegistry!");
        } else {
            log.info("Destructive index operations have been disabled on CanonicalIndexRegistry.");
        }
        this.destructiveOperationsPermitted = permitted;
    }
}

