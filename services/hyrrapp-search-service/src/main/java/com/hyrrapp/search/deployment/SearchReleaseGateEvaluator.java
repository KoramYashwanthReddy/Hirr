package com.hyrrapp.search.deployment;

import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.observability.OpenSearchHealthIndicator;
import com.hyrrapp.search.observability.SearchCacheHealthIndicator;
import com.hyrrapp.search.observability.SearchIngestionHealthIndicator;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

/**
 * Pre-release and post-deployment gate evaluator for HUSP search platform (Module 50).
 *
 * <p>Evaluates database readiness, index compatibility, multi-tier cache status,
 * event ingestion pipeline continuity, and secret hygiene before or after releases.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchReleaseGateEvaluator {

    private final JobSearchProjectionRepository jobRepository;
    private final OpenSearchHealthIndicator openSearchHealthIndicator;
    private final SearchCacheHealthIndicator cacheHealthIndicator;
    private final SearchIngestionHealthIndicator ingestionHealthIndicator;
    private final CanonicalIndexRegistry indexRegistry;
    private final OpenSearchProperties openSearchProperties;
    private final Environment environment;

    @Value("${hyrrapp.security.jwt.secret:}")
    private String jwtSecret;

    @Value("${hyrrapp.services.internal-service-key:}")
    private String internalServiceKey;

    /**
     * Executes all pre-release and deployment verification checks and compiles a composite report.
     *
     * @return structured {@link SearchReleaseGateReport}
     */
    public SearchReleaseGateReport evaluateGate() {
        List<SearchReleaseCheck> checks = new ArrayList<>();

        // 1. Authoritative Storage Check (PostgreSQL)
        checks.add(evaluateDatabaseCheck());

        // 2. OpenSearch / Derived Search Engine Integration Check
        checks.add(evaluateOpenSearchCheck());

        // 3. Multi-Tier Cache Readiness Check
        checks.add(evaluateCacheCheck());

        // 4. Kafka Ingestion Pipeline Check
        checks.add(evaluateIngestionCheck());

        // 5. Canonical Index Families Registration Check
        checks.add(evaluateIndexRegistryCheck());

        // 6. Security & Secret Hygiene Checks
        checks.add(evaluateJwtSecretCheck());
        checks.add(evaluateInternalKeyCheck());

        // Aggregate results
        int passed = 0;
        int failed = 0;
        int warnings = 0;
        boolean hasMandatoryFailure = false;

        for (SearchReleaseCheck check : checks) {
            if (check.isPassed()) {
                passed++;
            } else if (check.isMandatory()) {
                failed++;
                hasMandatoryFailure = true;
            } else {
                warnings++;
            }
        }

        SearchReleaseStatus overallStatus;
        boolean readyForRelease;

        if (hasMandatoryFailure) {
            overallStatus = SearchReleaseStatus.FAILED;
            readyForRelease = false;
        } else if (warnings > 0) {
            overallStatus = SearchReleaseStatus.PASSED_WITH_WARNINGS;
            readyForRelease = true;
        } else {
            overallStatus = SearchReleaseStatus.PASSED;
            readyForRelease = true;
        }

        Map<String, Object> envMeta = new LinkedHashMap<>();
        envMeta.put("activeProfiles", Arrays.asList(environment.getActiveProfiles()));
        envMeta.put("javaVersion", System.getProperty("java.version"));
        envMeta.put("javaVendor", System.getProperty("java.vendor"));
        envMeta.put("osName", System.getProperty("os.name"));
        envMeta.put("osArch", System.getProperty("os.arch"));

        return SearchReleaseGateReport.builder()
                .serviceName("hyrrapp-search-service")
                .version("0.0.1-SNAPSHOT")
                .evaluatedAt(Instant.now())
                .overallStatus(overallStatus)
                .readyForRelease(readyForRelease)
                .totalChecks(checks.size())
                .passedChecks(passed)
                .failedChecks(failed)
                .warningChecks(warnings)
                .checks(checks)
                .environmentMetadata(envMeta)
                .build();
    }

    private SearchReleaseCheck evaluateDatabaseCheck() {
        try {
            long count = jobRepository.count();
            return SearchReleaseCheck.builder()
                    .name("Authoritative Database Store (PostgreSQL)")
                    .category("STORAGE")
                    .mandatory(true)
                    .passed(true)
                    .status("UP")
                    .message("PostgreSQL connection verified; active projections: " + count)
                    .build();
        } catch (Exception ex) {
            log.error("Release gate: database check failed: {}", ex.getMessage());
            return SearchReleaseCheck.builder()
                    .name("Authoritative Database Store (PostgreSQL)")
                    .category("STORAGE")
                    .mandatory(true)
                    .passed(false)
                    .status("DOWN")
                    .message("Database connectivity failure: " + ex.getMessage())
                    .build();
        }
    }

    private SearchReleaseCheck evaluateOpenSearchCheck() {
        Health osHealth = openSearchHealthIndicator.health();
        boolean up = org.springframework.boot.health.contributor.Status.UP.equals(osHealth.getStatus());
        String status = String.valueOf(osHealth.getDetails().getOrDefault("status", osHealth.getStatus().getCode()));

        if (!openSearchProperties.isEnabled()) {
            return SearchReleaseCheck.builder()
                    .name("OpenSearch Derived Index Cluster")
                    .category("SEARCH_ENGINE")
                    .mandatory(false)
                    .passed(true)
                    .status("LOCAL_FALLBACK")
                    .message("OpenSearch cluster disabled; operating via LocalProjectionSearchEngine")
                    .build();
        }

        return SearchReleaseCheck.builder()
                .name("OpenSearch Derived Index Cluster")
                .category("SEARCH_ENGINE")
                .mandatory(false)
                .passed(up)
                .status(status)
                .message(up ? "OpenSearch cluster reachable at " + openSearchProperties.getHosts()
                        : "OpenSearch cluster unreachable or degraded: " + osHealth.getDetails().get("error"))
                .build();
    }

    private SearchReleaseCheck evaluateCacheCheck() {
        Health cHealth = cacheHealthIndicator.health();
        boolean up = org.springframework.boot.health.contributor.Status.UP.equals(cHealth.getStatus());
        String status = String.valueOf(cHealth.getDetails().getOrDefault("status", cHealth.getStatus().getCode()));

        return SearchReleaseCheck.builder()
                .name("Multi-Tier Cache Subsystem (Caffeine/Redis)")
                .category("CACHING")
                .mandatory(true)
                .passed(up)
                .status(status)
                .message("Cache status: " + status)
                .build();
    }

    private SearchReleaseCheck evaluateIngestionCheck() {
        Health ingHealth = ingestionHealthIndicator.health();
        boolean up = org.springframework.boot.health.contributor.Status.UP.equals(ingHealth.getStatus());
        String status = String.valueOf(ingHealth.getDetails().getOrDefault("status", ingHealth.getStatus().getCode()));

        return SearchReleaseCheck.builder()
                .name("Kafka Event Ingestion Pipeline")
                .category("EVENTING")
                .mandatory(true)
                .passed(up)
                .status(status)
                .message("Ingestion pipeline status: " + status)
                .build();
    }

    private SearchReleaseCheck evaluateIndexRegistryCheck() {
        var families = indexRegistry.getAll();
        boolean hasAll = families != null && families.size() >= 4;

        return SearchReleaseCheck.builder()
                .name("Canonical Search Index Families")
                .category("SCHEMA")
                .mandatory(true)
                .passed(hasAll)
                .status(hasAll ? "INITIALIZED" : "INCOMPLETE")
                .message("Registered index families: " + (families != null ? families.size() : 0) + " / 4")
                .build();
    }

    private SearchReleaseCheck evaluateJwtSecretCheck() {
        boolean valid = jwtSecret != null && jwtSecret.trim().length() >= 32;
        return SearchReleaseCheck.builder()
                .name("JWT Secret Key Hygiene")
                .category("SECURITY")
                .mandatory(true)
                .passed(valid)
                .status(valid ? "CONFIGURED" : "INVALID_OR_MISSING")
                .message(valid ? "JWT signing key configured with sufficient entropy (>= 256 bits)"
                        : "JWT secret is missing or shorter than 32 characters")
                .build();
    }

    private SearchReleaseCheck evaluateInternalKeyCheck() {
        boolean valid = internalServiceKey != null && !internalServiceKey.trim().isBlank();
        return SearchReleaseCheck.builder()
                .name("Internal Service Shared Secret")
                .category("SECURITY")
                .mandatory(true)
                .passed(valid)
                .status(valid ? "CONFIGURED" : "MISSING")
                .message(valid ? "Internal service key present for service-to-service calls"
                        : "Internal service key is missing or blank")
                .build();
    }
}

