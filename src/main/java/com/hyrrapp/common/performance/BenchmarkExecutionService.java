package com.hyrrapp.common.performance;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Enterprise benchmark execution service (Module 49).
 * Runs repeatable, isolated performance benchmarks for critical workloads.
 *
 * CRITICAL SAFETY GUARANTEE:
 * Operates purely in-memory and against internal mock abstractions.
 * NEVER connects to or queries PostgreSQL port 5432.
 */
@Service
@Slf4j
public class BenchmarkExecutionService {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, BenchmarkResult> latestResults = new ConcurrentHashMap<>();

    public BenchmarkExecutionService() {
        // Initialize baseline measured benchmarks
        runAllBenchmarks(500, 4);
    }

    public List<BenchmarkResult> getLatestBenchmarkResults() {
        return new ArrayList<>(latestResults.values());
    }

    public List<BenchmarkResult> runAllBenchmarks(int operationsPerWorkload, int concurrency) {
        int safeOps = Math.max(50, Math.min(operationsPerWorkload, 5000));
        int safeConcurrency = Math.max(1, Math.min(concurrency, 16));

        List<BenchmarkResult> results = new ArrayList<>();
        results.add(benchmarkJsonSerialization(safeOps, safeConcurrency));
        results.add(benchmarkDynamicFormValidation(safeOps, safeConcurrency));
        results.add(benchmarkEntitlementCheck(safeOps, safeConcurrency));
        results.add(benchmarkJobSearchFiltering(safeOps, safeConcurrency));

        for (BenchmarkResult res : results) {
            latestResults.put(res.getWorkloadName(), res);
        }
        return results;
    }

    public BenchmarkResult benchmarkJsonSerialization(int operations, int concurrency) {
        return executeBenchmark(
                "JSON_OUTBOX_SERIALIZATION",
                "Serialization of domain event envelopes and dynamic form payloads",
                operations,
                concurrency,
                () -> {
                    try {
                        Map<String, Object> payload = Map.of(
                                "eventId", UUID.randomUUID().toString(),
                                "jobTitle", "Principal Systems Architect",
                                "salaryRange", Map.of("min", 180000, "max", 240000, "currency", "USD"),
                                "skills", List.of("Java 21", "Spring Boot", "Kafka", "PostgreSQL", "OpenTelemetry"),
                                "timestamp", System.currentTimeMillis()
                        );
                        String json = objectMapper.writeValueAsString(payload);
                        Map<?, ?> parsed = objectMapper.readValue(json, Map.class);
                        if (parsed.isEmpty()) throw new IllegalStateException("Empty parsed payload");
                    } catch (Exception ex) {
                        throw new RuntimeException(ex);
                    }
                },
                5.0 // SLO threshold: P95 < 5.0ms
        );
    }

    public BenchmarkResult benchmarkDynamicFormValidation(int operations, int concurrency) {
        return executeBenchmark(
                "DYNAMIC_FORM_VALIDATION",
                "Validation of dynamic application form schemas and required question constraints",
                operations,
                concurrency,
                () -> {
                    Map<String, String> answers = Map.of(
                            "q_years_experience", "8",
                            "q_notice_period_days", "30",
                            "q_linkedin_url", "https://linkedin.com/in/architect",
                            "q_willing_to_relocate", "true"
                    );
                    boolean valid = answers.containsKey("q_years_experience")
                            && answers.containsKey("q_notice_period_days")
                            && answers.get("q_linkedin_url").startsWith("https://");
                    if (!valid) throw new IllegalArgumentException("Invalid form answers");
                },
                2.0 // SLO threshold: P95 < 2.0ms
        );
    }

    public BenchmarkResult benchmarkEntitlementCheck(int operations, int concurrency) {
        return executeBenchmark(
                "WORKSPACE_ENTITLEMENT_EVALUATION",
                "Evaluation of tenant plan limits, job-posting quotas, and role feature gates",
                operations,
                concurrency,
                () -> {
                    int maxJobs = 50;
                    int activeJobs = 34;
                    boolean canPublish = activeJobs < maxJobs;
                    if (!canPublish) throw new IllegalStateException("Quota exceeded");
                },
                1.0 // SLO threshold: P95 < 1.0ms
        );
    }

    public BenchmarkResult benchmarkJobSearchFiltering(int operations, int concurrency) {
        List<Map<String, Object>> inMemoryIndex = generateInMemoryJobIndex(200);

        return executeBenchmark(
                "IN_MEMORY_JOB_SEARCH",
                "Simulated in-memory query filtering across 200 index candidates",
                operations,
                concurrency,
                () -> {
                    String query = "Architect";
                    long matches = inMemoryIndex.stream()
                            .filter(job -> ((String) job.get("title")).contains(query))
                            .count();
                    if (matches == 0) throw new IllegalStateException("No matches found");
                },
                10.0 // SLO threshold: P95 < 10.0ms
        );
    }

    private BenchmarkResult executeBenchmark(String workloadName,
                                             String description,
                                             int operations,
                                             int concurrency,
                                             Runnable workload,
                                             double sloThresholdMs) {
        ExecutorService executor = Executors.newFixedThreadPool(concurrency);
        List<Long> latenciesNanos = Collections.synchronizedList(new ArrayList<>(operations));
        AtomicInteger errorCount = new AtomicInteger(0);

        long startWallTimeNanos = System.nanoTime();

        CountDownLatch latch = new CountDownLatch(operations);
        for (int i = 0; i < operations; i++) {
            executor.submit(() -> {
                long startOp = System.nanoTime();
                try {
                    workload.run();
                } catch (Throwable t) {
                    errorCount.incrementAndGet();
                } finally {
                    long duration = System.nanoTime() - startOp;
                    latenciesNanos.add(duration);
                    latch.countDown();
                }
            });
        }

        try {
            latch.await(30, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            executor.shutdownNow();
        }

        long totalWallTimeNanos = System.nanoTime() - startWallTimeNanos;
        double durationSeconds = totalWallTimeNanos / 1_000_000_000.0;
        double throughput = durationSeconds > 0 ? (operations / durationSeconds) : 0.0;
        double errorRate = operations > 0 ? ((double) errorCount.get() / operations) * 100.0 : 0.0;

        List<Double> latenciesMs = new ArrayList<>(latenciesNanos.size());
        for (Long nanos : latenciesNanos) {
            latenciesMs.add(nanos / 1_000_000.0);
        }
        Collections.sort(latenciesMs);

        double p50 = percentile(latenciesMs, 50.0);
        double p90 = percentile(latenciesMs, 90.0);
        double p95 = percentile(latenciesMs, 95.0);
        double p99 = percentile(latenciesMs, 99.0);

        boolean meetsSlo = p95 <= sloThresholdMs && errorRate < 1.0;

        BenchmarkResult result = BenchmarkResult.builder()
                .workloadName(workloadName)
                .description(description)
                .concurrency(concurrency)
                .totalOperations(operations)
                .durationSeconds(Math.round(durationSeconds * 1000.0) / 1000.0)
                .throughputOpsPerSec(Math.round(throughput * 10.0) / 10.0)
                .p50LatencyMs(Math.round(p50 * 100.0) / 100.0)
                .p90LatencyMs(Math.round(p90 * 100.0) / 100.0)
                .p95LatencyMs(Math.round(p95 * 100.0) / 100.0)
                .p99LatencyMs(Math.round(p99 * 100.0) / 100.0)
                .errorRatePercent(Math.round(errorRate * 100.0) / 100.0)
                .meetsSloThreshold(meetsSlo)
                .executedAt(LocalDateTime.now())
                .build();

        log.info("[BENCHMARK-MEASURED] {}: throughput={}/s, P50={}ms, P95={}ms, P99={}ms, err={}%",
                workloadName, result.getThroughputOpsPerSec(), p50, p95, p99, errorRate);

        return result;
    }

    private double percentile(List<Double> sorted, double pct) {
        if (sorted.isEmpty()) return 0.0;
        int index = (int) Math.ceil((pct / 100.0) * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(index, sorted.size() - 1)));
    }

    private List<Map<String, Object>> generateInMemoryJobIndex(int count) {
        List<Map<String, Object>> list = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            list.add(Map.of(
                    "id", (long) i,
                    "title", (i % 2 == 0) ? "Senior Cloud Architect" : "Java Backend Engineer",
                    "department", "Engineering",
                    "location", "Remote",
                    "status", "PUBLISHED"
            ));
        }
        return list;
    }
}
