package com.hyrrapp.search.recovery;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe repository managing active and completed disaster recovery plans (Module 52).
 */
@Repository
public class SearchRecoveryPlanRepository {

    private final Map<String, SearchRecoveryPlan> plans = new ConcurrentHashMap<>();

    public SearchRecoveryPlan save(SearchRecoveryPlan plan) {
        Objects.requireNonNull(plan, "Recovery plan must not be null");
        Objects.requireNonNull(plan.getRecoveryId(), "RecoveryId must not be null");
        plans.put(plan.getRecoveryId(), plan);
        return plan;
    }

    public Optional<SearchRecoveryPlan> findById(String recoveryId) {
        if (recoveryId == null || recoveryId.isBlank()) return Optional.empty();
        return Optional.ofNullable(plans.get(recoveryId.trim()));
    }

    public List<SearchRecoveryPlan> findAll() {
        return new ArrayList<>(plans.values());
    }

    public Optional<SearchRecoveryPlan> findActiveByFamily(IndexFamily family) {
        if (family == null) return Optional.empty();
        return plans.values().stream()
                .filter(p -> p.getFamily() == family && !p.getStatus().isTerminal())
                .findFirst();
    }

    public void clear() {
        plans.clear();
    }
}

