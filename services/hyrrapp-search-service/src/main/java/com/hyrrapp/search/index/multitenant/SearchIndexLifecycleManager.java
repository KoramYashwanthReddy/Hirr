package com.hyrrapp.search.index.multitenant;

import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.index.ProvisioningResult;
import com.hyrrapp.search.index.candidate.CandidateIndexProvisioner;
import com.hyrrapp.search.index.company.CompanyIndexProvisioner;
import com.hyrrapp.search.index.document.DocumentIndexProvisioner;
import com.hyrrapp.search.index.job.JobIndexProvisioner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Production-grade lifecycle manager for HUSP multi-tenant search indices.
 * Coordinates multi-family provisioning, lifecycle transitions, cluster compatibility,
 * and destructive-operation protection.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchIndexLifecycleManager {

    private final CanonicalIndexRegistry indexRegistry;
    private final TenantContextValidator tenantValidator;
    private final CandidateIndexProvisioner candidateProvisioner;
    private final JobIndexProvisioner jobProvisioner;
    private final CompanyIndexProvisioner companyProvisioner;
    private final DocumentIndexProvisioner documentProvisioner;
    private final OpenSearchProperties properties;
    private final ObjectProvider<OpenSearchClient> openSearchClientProvider;

    /**
     * Executes safe, idempotent provisioning across all canonical index families.
     */
    public Map<IndexFamily, ProvisioningResult> provisionAll() {
        log.info("Starting cluster-wide search index provisioning across all managed index families...");
        Map<IndexFamily, ProvisioningResult> results = new LinkedHashMap<>();

        for (IndexFamily family : IndexFamily.values()) {
            results.put(family, provisionFamily(family));
        }

        log.info("Cluster-wide search index provisioning completed. Results: {}", results);
        return Collections.unmodifiableMap(results);
    }

    /**
     * Provisions a single index family safely and updates its lifecycle state in the canonical registry.
     */
    public ProvisioningResult provisionFamily(IndexFamily family) {
        Objects.requireNonNull(family, "IndexFamily must not be null");

        // Transition to PROVISIONING
        try {
            indexRegistry.updateLifecycleState(family, IndexLifecycleState.PROVISIONING, "Provisioning initiated");
        } catch (IllegalStateException e) {
            log.warn("Family [{}] could not transition to PROVISIONING directly: {}", family.name(), e.getMessage());
        }

        ProvisioningResult result = switch (family) {
            case CANDIDATE -> candidateProvisioner.provisionIndex();
            case JOB -> jobProvisioner.provisionIndex();
            case COMPANY -> companyProvisioner.provisionIndex();
            case DOCUMENT -> documentProvisioner.provisionIndex();
        };

        if (result.success()) {
            indexRegistry.updateLifecycleState(family, IndexLifecycleState.ACTIVE, result.message());
        } else {
            indexRegistry.updateLifecycleState(family, IndexLifecycleState.FAILED, result.message());
        }

        return result;
    }

    /**
     * Updates an index family's lifecycle state with audit reason.
     */
    public void transitionState(IndexFamily family, IndexLifecycleState targetState, String reason) {
        indexRegistry.updateLifecycleState(family, targetState, reason);
    }

    /**
     * Destructive index deletion guard: Rejects index deletion unless destructive operations
     * are explicitly permitted in the registry.
     */
    public void deleteIndexProtected(IndexFamily family) {
        Objects.requireNonNull(family, "IndexFamily must not be null");

        if (!indexRegistry.isDestructiveOperationPermitted()) {
            String msg = String.format(
                    "SECURITY REJECTION: Destructive index deletion for [%s] (%s) is strictly forbidden by HUSP lifecycle safety governance.",
                    family.name(), family.getPhysicalIndexName()
            );
            log.error(msg);
            throw new UnsupportedOperationException(msg);
        }

        OpenSearchClient client = openSearchClientProvider.getIfAvailable();
        if (client == null) {
            throw new IllegalStateException("OpenSearchClient is not available to execute deletion.");
        }

        try {
            log.warn("SECURITY OVERRIDE ACTIVE: Deleting physical index [{}]...", family.getPhysicalIndexName());
            client.indices().delete(d -> d.index(family.getPhysicalIndexName()));
            indexRegistry.updateLifecycleState(family, IndexLifecycleState.RETIRED, "Physical index deleted under authorized override");
            log.warn("Physical index [{}] has been deleted and retired.", family.getPhysicalIndexName());
        } catch (Exception e) {
            throw new RuntimeException("Failed to delete physical index: " + family.getPhysicalIndexName(), e);
        }
    }

    /**
     * Checks if a target index or alias exists on the cluster.
     */
    public boolean checkTargetExists(String target) {
        IndexFamily family = indexRegistry.resolveTarget(target);
        if (!properties.isEnabled()) {
            return false;
        }
        OpenSearchClient client = openSearchClientProvider.getIfAvailable();
        if (client == null) {
            return false;
        }
        try {
            return client.indices().exists(e -> e.index(family.getPhysicalIndexName())).value();
        } catch (Exception e) {
            log.error("Failed to check index existence for target [{}]", target, e);
            return false;
        }
    }
}

