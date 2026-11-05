package com.hyrrapp.search.migration;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory repository for storing and querying active and completed migration plans.
 */
@Repository
public class SearchIndexMigrationPlanRepository {

    private final Map<String, SearchIndexMigrationPlan> plans = new ConcurrentHashMap<>();

    public SearchIndexMigrationPlan save(SearchIndexMigrationPlan plan) {
        Objects.requireNonNull(plan, "Migration plan must not be null");
        Objects.requireNonNull(plan.getMigrationId(), "MigrationId must not be null");
        plans.put(plan.getMigrationId(), plan);
        return plan;
    }

    public Optional<SearchIndexMigrationPlan> findById(String migrationId) {
        if (migrationId == null || migrationId.isBlank()) return Optional.empty();
        return Optional.ofNullable(plans.get(migrationId.trim()));
    }

    public List<SearchIndexMigrationPlan> findAll() {
        return new ArrayList<>(plans.values());
    }

    public Optional<SearchIndexMigrationPlan> findActiveByFamily(IndexFamily family) {
        if (family == null) return Optional.empty();
        return plans.values().stream()
                .filter(p -> p.getFamily() == family && !p.getStatus().isTerminal())
                .findFirst();
    }

    public void clear() {
        plans.clear();
    }
}

