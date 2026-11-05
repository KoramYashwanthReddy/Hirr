package com.hyrrapp.search.observability;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("HUSP Module 45: Search Operation Metrics Unit Tests")
class SearchOperationMetricsTest {

    private MeterRegistry meterRegistry;
    private SearchOperationMetrics metrics;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        metrics = new SearchOperationMetrics(meterRegistry);
    }

    @Test
    @DisplayName("Should increment search request counter and timer with bounded tags")
    void shouldRecordSearchRequestWithBoundedTags() {
        metrics.recordSearchRequest("job", "success", "candidate", 15_000_000L, 12);

        // Verify Micrometer counter
        double count = meterRegistry.counter("husp.search.requests",
                "domain", "job",
                "status", "success",
                "auth_tier", "candidate"
        ).count();
        assertThat(count).isEqualTo(1.0);

        // Verify Micrometer timer
        double totalTime = meterRegistry.timer("husp.search.duration",
                "domain", "job",
                "status", "success"
        ).totalTime(java.util.concurrent.TimeUnit.MILLISECONDS);
        assertThat(totalTime).isEqualTo(15.0);

        // Verify local snapshot
        Map<String, Long> snapshot = metrics.getLocalCountersSnapshot();
        assertThat(snapshot.get("requests.job.success")).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should sanitize high-cardinality or invalid tags to default safe fallbacks")
    void shouldSanitizeHighCardinalityTags() {
        // Passing arbitrary user input / SQL injection string / invalid domains
        metrics.recordSearchRequest("malicious_domain; DROP TABLE users;", "invalid_status", "arbitrary_user_id_42", 5_000_000L);

        double count = meterRegistry.counter("husp.search.requests",
                "domain", "all",
                "status", "error",
                "auth_tier", "public"
        ).count();
        assertThat(count).isEqualTo(1.0);

        Map<String, Long> snapshot = metrics.getLocalCountersSnapshot();
        assertThat(snapshot.get("requests.all.error")).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should record retrieval operations at the engine boundary")
    void shouldRecordRetrievalOperations() {
        metrics.recordRetrieval("opensearch", "job", 25_000_000L, true);

        double count = meterRegistry.counter("husp.search.retrieval.requests",
                "engine", "opensearch",
                "domain", "job",
                "status", "success"
        ).count();
        assertThat(count).isEqualTo(1.0);

        Map<String, Long> snapshot = metrics.getLocalCountersSnapshot();
        assertThat(snapshot.get("retrieval.opensearch.success")).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should record cache operations across L1 and L2 tiers")
    void shouldRecordCacheOperations() {
        metrics.recordCacheOperation("l1", "get", "hit", 500_000L);
        metrics.recordCacheOperation("l2", "get", "miss", 2_000_000L);
        metrics.recordCacheOperation("both", "put", "success", 1_500_000L);

        assertThat(meterRegistry.counter("husp.search.cache.operations",
                "tier", "l1", "op", "get", "outcome", "hit").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter("husp.search.cache.operations",
                "tier", "l2", "op", "get", "outcome", "miss").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter("husp.search.cache.operations",
                "tier", "both", "op", "put", "outcome", "success").count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Should record deletion and privacy operations")
    void shouldRecordDeletionOperations() {
        metrics.recordDeletion("delete_entity", 10_000_000L, true);
        metrics.recordDeletion("purge_user", 50_000_000L, true);

        assertThat(meterRegistry.counter("husp.search.deletion.operations",
                "op", "delete_entity", "status", "success").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter("husp.search.deletion.operations",
                "op", "purge_user", "status", "success").count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Should record categorized errors without leaking error messages")
    void shouldRecordErrors() {
        metrics.recordError("timeout", "job");
        metrics.recordError("dependency_unavailable", "candidate");

        assertThat(meterRegistry.counter("husp.search.errors",
                "category", "timeout", "domain", "job").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter("husp.search.errors",
                "category", "dependency_unavailable", "domain", "candidate").count()).isEqualTo(1.0);
    }

    @Test
    @DisplayName("Should reset local counters cleanly on request")
    void shouldResetLocalCounters() {
        metrics.recordSearchRequest("job", "success", "public", 10_000_000L);
        assertThat(metrics.getLocalCountersSnapshot().get("requests.job.success")).isEqualTo(1L);

        metrics.resetLocalCounters();
        assertThat(metrics.getLocalCountersSnapshot()).isEmpty();
    }
}

