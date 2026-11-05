package com.hyrrapp.search.governance;

import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.index.ProvisioningResult;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.index.multitenant.IndexFamilyMetadata;
import com.hyrrapp.search.index.multitenant.IndexLifecycleState;
import com.hyrrapp.search.index.multitenant.SearchIndexLifecycleManager;
import com.hyrrapp.search.observability.OpenSearchHealthIndicator;
import com.hyrrapp.search.ranking.config.SearchRankingConfigurationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.health.contributor.Health;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Enterprise service coordinating HUSP platform administration, index governance,
 * operational policy inspection, and auditable configuration changes (Module 41).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchGovernanceService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int DEFAULT_MAX_PAGE_SIZE = 50;
    public static final int MAX_QUERY_LENGTH = 200;
    public static final int MAX_RESULT_WINDOW = 10_000;

    private final OpenSearchHealthIndicator healthIndicator;
    private final CanonicalIndexRegistry indexRegistry;
    private final SearchIndexLifecycleManager lifecycleManager;
    private final OpenSearchProperties openSearchProperties;
    private final SearchRankingConfigurationService rankingConfigurationService;
    private final SearchGovernanceAuditService auditService;

    private final AtomicInteger effectiveDefaultPageSize = new AtomicInteger(DEFAULT_PAGE_SIZE);
    private final AtomicInteger effectiveMaxPageSize = new AtomicInteger(DEFAULT_MAX_PAGE_SIZE);
    private volatile Instant lastUpdated = Instant.now();
    private volatile String lastUpdatedBy = "system-initialization";

    /**
     * Inspect high-level search platform status, active cluster engine, index registry stats, and query limits.
     */
    public SearchGovernanceOverviewDto getOverview() {
        Health health = healthIndicator.health();
        Map<String, Object> details = health.getDetails();

        String clusterStatus = details.containsKey("status") ? String.valueOf(details.get("status")) : health.getStatus().getCode();
        String clusterEngine = details.containsKey("engine") ? String.valueOf(details.get("engine")) : (openSearchProperties.isEnabled() ? "OpenSearch" : "LocalProjectionSearchEngine");
        String message = details.containsKey("message") ? String.valueOf(details.get("message")) : "Operational";

        List<String> sanitizedHosts = sanitizeHosts(openSearchProperties.getHosts());

        Collection<IndexFamilyMetadata> allIndices = indexRegistry.getAll();
        int totalIndices = allIndices.size();
        int activeCount = (int) allIndices.stream().filter(m -> m.getLifecycleState() == IndexLifecycleState.ACTIVE).count();
        int plannedCount = (int) allIndices.stream().filter(m -> m.getLifecycleState() == IndexLifecycleState.PLANNED).count();

        List<String> supportedDomains = List.of("JOB", "CANDIDATE", "COMPANY", "DOCUMENT");

        Map<String, Object> queryLimits = new LinkedHashMap<>();
        queryLimits.put("defaultPageSize", effectiveDefaultPageSize.get());
        queryLimits.put("maxPageSize", effectiveMaxPageSize.get());
        queryLimits.put("maxQueryLength", MAX_QUERY_LENGTH);
        queryLimits.put("maxResultWindow", MAX_RESULT_WINDOW);

        Map<String, Boolean> featureFlags = rankingConfigurationService.getFeatureFlags();

        List<SearchGovernanceAuditRecord> recentAudits = auditService.getRecentRecords(1, null, null);
        Instant lastAudit = recentAudits.isEmpty() ? null : recentAudits.get(0).getTimestamp();

        return SearchGovernanceOverviewDto.builder()
                .platformName("Hirr Unified Search Platform (HUSP)")
                .version("1.0.0-M41")
                .clusterEngine(clusterEngine)
                .clusterStatus(clusterStatus)
                .clusterHealthMessage(message)
                .clusterHosts(sanitizedHosts)
                .openSearchEnabled(openSearchProperties.isEnabled())
                .totalManagedIndices(totalIndices)
                .activeIndices(activeCount)
                .plannedIndices(plannedCount)
                .supportedDomains(supportedDomains)
                .destructiveOperationsPermitted(indexRegistry.isDestructiveOperationPermitted())
                .queryLimits(queryLimits)
                .activeFeatureFlags(featureFlags)
                .lastAuditTimestamp(lastAudit)
                .build();
    }

    /**
     * Inspect governance policies, distinguishing configured, effective, and default parameters.
     */
    public SearchGovernancePolicyDto getPolicies() {
        Map<String, Boolean> effectiveFlags = rankingConfigurationService.getFeatureFlags();
        Map<String, Boolean> defaultFlags = new LinkedHashMap<>(effectiveFlags);

        return SearchGovernancePolicyDto.builder()
                .effectiveDefaultPageSize(effectiveDefaultPageSize.get())
                .effectiveMaxPageSize(effectiveMaxPageSize.get())
                .defaultPageSize(DEFAULT_PAGE_SIZE)
                .maxPageSizeLimit(DEFAULT_MAX_PAGE_SIZE)
                .maxQueryLength(MAX_QUERY_LENGTH)
                .maxResultWindow(MAX_RESULT_WINDOW)
                .connectionTimeoutMs(openSearchProperties.getConnectionTimeoutMs())
                .socketTimeoutMs(openSearchProperties.getSocketTimeoutMs())
                .strictDynamicMapping(true)
                .tenantIsolationEnforced(true)
                .destructiveOperationsPermitted(indexRegistry.isDestructiveOperationPermitted())
                .piiSanitizationEnabled(true)
                .effectiveFeatureFlags(effectiveFlags)
                .defaultFeatureFlags(defaultFlags)
                .lastUpdated(lastUpdated)
                .lastUpdatedBy(lastUpdatedBy)
                .build();
    }

    /**
     * List all registered search index families and their current lifecycle states.
     */
    public List<SearchIndexSummaryDto> getIndexSummaries() {
        return indexRegistry.getAll().stream()
                .map(meta -> SearchIndexSummaryDto.builder()
                        .family(meta.getFamily().name())
                        .physicalIndexName(meta.getActivePhysicalIndexName())
                        .readAlias(meta.getReadAlias())
                        .writeAlias(meta.getWriteAlias())
                        .schemaVersion(meta.getSchemaVersion())
                        .lifecycleState(meta.getLifecycleState().name())
                        .shards(meta.getShards())
                        .replicas(meta.getReplicas())
                        .tenantScoped(meta.isTenantScoped())
                        .isolationStrategy(meta.getIsolationStrategy().name())
                        .strictDynamicMapping(meta.isStrictDynamicMapping())
                        .updatedAt(meta.getUpdatedAt())
                        .lastProvisioningMessage(meta.getLastProvisioningMessage())
                        .build())
                .collect(Collectors.toList());
    }

    /**
     * Safely update search governance settings and feature flags with validation and audit logging.
     */
    public SearchGovernancePolicyDto updatePolicies(SearchGovernanceUpdateCommand command, String actor, String correlationId) {
        Objects.requireNonNull(command, "Command must not be null");

        // Validate page size invariants
        Integer newDefaultSize = command.getDefaultPageSize();
        Integer newMaxSize = command.getMaxPageSize();

        int targetDefault = newDefaultSize != null ? newDefaultSize : effectiveDefaultPageSize.get();
        int targetMax = newMaxSize != null ? newMaxSize : effectiveMaxPageSize.get();

        if (targetDefault > targetMax) {
            String err = String.format("Validation error: defaultPageSize (%d) cannot exceed maxPageSize (%d)", targetDefault, targetMax);
            auditService.recordRejected(actor, "UPDATE_GOVERNANCE_POLICIES", "query-limits", command.toString(), err, correlationId);
            throw new IllegalArgumentException(err);
        }

        if (newDefaultSize != null) {
            int prev = effectiveDefaultPageSize.getAndSet(newDefaultSize);
            auditService.recordSuccess(actor, "UPDATE_DEFAULT_PAGE_SIZE", "effectiveDefaultPageSize", String.valueOf(prev), String.valueOf(newDefaultSize), "Updated default page size", correlationId);
        }

        if (newMaxSize != null) {
            int prev = effectiveMaxPageSize.getAndSet(newMaxSize);
            auditService.recordSuccess(actor, "UPDATE_MAX_PAGE_SIZE", "effectiveMaxPageSize", String.valueOf(prev), String.valueOf(newMaxSize), "Updated max page size limit", correlationId);
        }

        if (command.getDestructiveOperationsPermitted() != null) {
            boolean prev = indexRegistry.isDestructiveOperationPermitted();
            boolean next = command.getDestructiveOperationsPermitted();
            indexRegistry.setDestructiveOperationPermitted(next);
            auditService.recordSuccess(actor, "UPDATE_DESTRUCTIVE_SAFEGUARD", "destructiveOperationsPermitted", String.valueOf(prev), String.valueOf(next), "Updated destructive operations safeguard", correlationId);
        }

        if (command.getFeatureFlags() != null && !command.getFeatureFlags().isEmpty()) {
            for (Map.Entry<String, Boolean> entry : command.getFeatureFlags().entrySet()) {
                String flag = entry.getKey();
                Boolean val = entry.getValue();
                if (flag != null && val != null) {
                    rankingConfigurationService.toggleFeatureFlag(flag, val, actor);
                    auditService.recordSuccess(actor, "TOGGLE_GOVERNANCE_FLAG", "flag:" + flag, null, String.valueOf(val), "Updated feature flag", correlationId);
                }
            }
        }

        this.lastUpdated = Instant.now();
        this.lastUpdatedBy = actor;

        return getPolicies();
    }

    /**
     * Trigger safe, idempotent index provisioning for a specific family or all registered families.
     */
    public Map<String, Object> triggerIndexProvisioning(String familyTarget, String actor, String correlationId) {
        Map<String, Object> response = new LinkedHashMap<>();

        try {
            if (familyTarget == null || familyTarget.isBlank() || familyTarget.equalsIgnoreCase("ALL")) {
                Map<IndexFamily, ProvisioningResult> results = lifecycleManager.provisionAll();
                Map<String, String> summary = new LinkedHashMap<>();
                results.forEach((k, v) -> summary.put(k.name(), v.message()));

                auditService.recordSuccess(actor, "TRIGGER_INDEX_PROVISIONING", "all_families", "PLANNED", "PROVISIONED", "Cluster-wide provisioning executed", correlationId);
                response.put("target", "ALL");
                response.put("status", "SUCCESS");
                response.put("results", summary);
            } else {
                IndexFamily family = resolveFamily(familyTarget);
                ProvisioningResult res = lifecycleManager.provisionFamily(family);

                auditService.recordSuccess(actor, "TRIGGER_INDEX_PROVISIONING", family.name(), null, res.status().name(), res.message(), correlationId);
                response.put("target", family.name());
                response.put("status", res.status().name());
                response.put("message", res.message());
            }
        } catch (Exception ex) {
            log.error("Index provisioning failed: {}", ex.getMessage());
            auditService.recordFailure(actor, "TRIGGER_INDEX_PROVISIONING", String.valueOf(familyTarget), null, ex.getMessage(), correlationId);
            throw ex;
        }

        return response;
    }

    /**
     * Reset all search governance policies and flags back to system defaults.
     */
    public SearchGovernancePolicyDto resetPoliciesToDefaults(String actor, String correlationId) {
        int prevDefault = effectiveDefaultPageSize.getAndSet(DEFAULT_PAGE_SIZE);
        int prevMax = effectiveMaxPageSize.getAndSet(DEFAULT_MAX_PAGE_SIZE);
        indexRegistry.setDestructiveOperationPermitted(false);

        rankingConfigurationService.resetToDefaults(actor);

        auditService.recordSuccess(actor, "RESET_GOVERNANCE_DEFAULTS", "all_policies",
                String.format("default=%d, max=%d", prevDefault, prevMax),
                String.format("default=%d, max=%d", DEFAULT_PAGE_SIZE, DEFAULT_MAX_PAGE_SIZE),
                "Reset all governance settings to defaults", correlationId);

        this.lastUpdated = Instant.now();
        this.lastUpdatedBy = actor;

        return getPolicies();
    }

    /**
     * Retrieve recent governance audit log entries.
     */
    public List<SearchGovernanceAuditRecord> getAuditLog(Integer limit, String action, String status) {
        return auditService.getRecentRecords(limit, action, status);
    }

    private IndexFamily resolveFamily(String target) {
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("Target index family cannot be null or blank");
        }
        try {
            return IndexFamily.fromCode(target);
        } catch (IllegalArgumentException e) {
            return indexRegistry.resolveTarget(target);
        }
    }

    private List<String> sanitizeHosts(String rawHosts) {
        if (rawHosts == null || rawHosts.isBlank()) {
            return List.of("http://localhost:9200");
        }
        return Arrays.stream(rawHosts.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(this::maskHostCredentials)
                .collect(Collectors.toList());
    }

    private String maskHostCredentials(String host) {
        if (host.contains("@")) {
            // e.g. http://user:pass@localhost:9200 -> http://***:***@localhost:9200
            int atIdx = host.indexOf('@');
            int protoIdx = host.indexOf("://");
            String proto = protoIdx != -1 ? host.substring(0, protoIdx + 3) : "";
            String hostPart = host.substring(atIdx + 1);
            return proto + "***:***@" + hostPart;
        }
        return host;
    }
}
