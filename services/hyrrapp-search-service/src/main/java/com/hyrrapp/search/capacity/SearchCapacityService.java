package com.hyrrapp.search.capacity;

import com.hyrrapp.search.reliability.SearchBulkhead;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Service orchestrating capacity evaluation, resource telemetry collection,
 * and horizontal scaling assessments across HUSP.
 */
@Slf4j
@Service
public class SearchCapacityService {

    private final SearchCapacityThresholds thresholds;
    private final SearchCapacityGovernor governor;
    private final ObjectProvider<SearchBulkhead> bulkheadProvider;

    public SearchCapacityService(
            SearchCapacityGovernor governor,
            ObjectProvider<SearchBulkhead> bulkheadProvider) {
        this.thresholds = new SearchCapacityThresholds();
        this.governor = governor != null ? governor : new SearchCapacityGovernor();
        this.bulkheadProvider = bulkheadProvider;
    }

    public SearchCapacityThresholds getThresholds() {
        return thresholds;
    }

    /**
     * Conducts a real-time capacity assessment of the local application pod.
     */
    public SearchCapacityAssessmentReport assessCapacity() {
        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;
        long maxMemory = runtime.maxMemory();
        double heapUsageRatio = maxMemory > 0 ? (double) usedMemory / (double) maxMemory : 0.0;

        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        int activeThreads = threadBean.getThreadCount();
        int peakThreads = threadBean.getPeakThreadCount();

        SearchBulkhead bulkhead = bulkheadProvider != null ? bulkheadProvider.getIfAvailable() : null;
        int maxPermits = governor.getMaxConcurrentSearches();
        int availablePermits = maxPermits - governor.getActiveSearches();
        double saturationRatio = governor.getSaturationRatio();

        if (bulkhead != null) {
            availablePermits = bulkhead.getAvailablePermits();
            // Bulkhead default max permits: 50
            saturationRatio = (50 - availablePermits) / 50.0;
        }

        List<String> bottlenecks = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();
        SearchCapacityStatus status = SearchCapacityStatus.HEALTHY;

        if (heapUsageRatio >= thresholds.getCriticalHeapUsageRatio()) {
            status = SearchCapacityStatus.CRITICAL_SATURATION;
            bottlenecks.add("JVM Heap critical saturation: " + String.format("%.1f%%", heapUsageRatio * 100));
            recommendations.add("Scale out horizontally to distribute heap pressure across more pods");
        } else if (heapUsageRatio >= thresholds.getWarningHeapUsageRatio()) {
            status = SearchCapacityStatus.WARN_MEMORY_PRESSURE;
            bottlenecks.add("JVM Heap elevated: " + String.format("%.1f%%", heapUsageRatio * 100));
        }

        if (saturationRatio >= thresholds.getCriticalBulkheadSaturationRatio()) {
            status = SearchCapacityStatus.CRITICAL_SATURATION;
            bottlenecks.add("Bulkhead concurrency saturated: " + String.format("%.1f%%", saturationRatio * 100));
            recommendations.add("Increase instance replica count behind load balancer to absorb burst traffic");
        } else if (saturationRatio >= thresholds.getWarningBulkheadSaturationRatio()) {
            if (status == SearchCapacityStatus.HEALTHY) {
                status = SearchCapacityStatus.WARN_BULKHEAD_SATURATED;
            }
            bottlenecks.add("Bulkhead concurrency elevated: " + String.format("%.1f%%", saturationRatio * 100));
        }

        if (recommendations.isEmpty()) {
            recommendations.add("Current capacity is healthy. Horizontal scaling ready up to " +
                    thresholds.getMaxRecommendedInstances() + " instances.");
        }

        return SearchCapacityAssessmentReport.builder()
                .jvmTotalMemoryBytes(totalMemory)
                .jvmFreeMemoryBytes(freeMemory)
                .jvmUsedMemoryBytes(usedMemory)
                .jvmMaxMemoryBytes(maxMemory)
                .jvmHeapUsageRatio(heapUsageRatio)
                .activeThreadCount(activeThreads)
                .peakThreadCount(peakThreads)
                .bulkheadAvailablePermits(availablePermits)
                .bulkheadMaxPermits(maxPermits)
                .bulkheadSaturationRatio(saturationRatio)
                .kafkaIngestionConcurrency(1)
                .maxRecommendedInstances(thresholds.getMaxRecommendedInstances())
                .overallStatus(status)
                .identifiedBottlenecks(bottlenecks)
                .scalingRecommendations(recommendations)
                .evaluatedAt(Instant.now())
                .build();
    }
}

