package com.hyrrapp.modules.support.monitoring.service.impl;

import com.hyrrapp.modules.support.monitoring.adapter.AutomationSourceAdapter;
import com.hyrrapp.modules.support.monitoring.dto.*;
import com.hyrrapp.modules.support.monitoring.repository.AutomationInvestigationRepository;
import com.hyrrapp.modules.support.monitoring.service.AutomationMonitoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AutomationMonitoringServiceImpl implements AutomationMonitoringService {

    private final List<AutomationSourceAdapter> sourceAdapters;
    private final AutomationInvestigationRepository investigationRepository;

    @Override
    @Transactional(readOnly = true)
    public MonitoringDashboardMetricsDto getDashboardMetrics(MonitoringQueryFilter filter) {
        List<UnifiedExecutionDto> executions = getUnifiedExecutions(filter);

        long total = executions.size();
        long successful = executions.stream().filter(e -> "SUCCEEDED".equalsIgnoreCase(e.getNormalizedStatus())).count();
        long failed = executions.stream().filter(e -> "FAILED".equalsIgnoreCase(e.getNormalizedStatus())).count();
        long running = executions.stream().filter(e -> "RUNNING".equalsIgnoreCase(e.getNormalizedStatus())).count();
        long pending = executions.stream().filter(e -> "PENDING".equalsIgnoreCase(e.getNormalizedStatus())).count();
        long retrying = executions.stream().filter(e -> "RETRYING".equalsIgnoreCase(e.getNormalizedStatus())).count();
        long deadLettered = executions.stream().filter(e -> "DEAD_LETTERED".equalsIgnoreCase(e.getNormalizedStatus())).count();

        double failureRate = total > 0 ? ((double) (failed + deadLettered) / total) * 100.0 : 0.0;

        List<Long> durations = executions.stream()
                .map(UnifiedExecutionDto::getDurationMs)
                .filter(Objects::nonNull)
                .sorted()
                .collect(Collectors.toList());

        long medianDuration = 0;
        if (!durations.isEmpty()) {
            medianDuration = durations.get(durations.size() / 2);
        }

        Map<String, Long> mostCommonFailures = new HashMap<>();
        Map<String, Long> executionsBySource = new HashMap<>();
        Map<String, Long> executionsByStatus = new HashMap<>();

        for (UnifiedExecutionDto e : executions) {
            executionsBySource.merge(e.getSourceModule(), 1L, Long::sum);
            executionsByStatus.merge(e.getNormalizedStatus(), 1L, Long::sum);
            if (e.getFailureCategory() != null && !"NONE".equalsIgnoreCase(e.getFailureCategory())) {
                mostCommonFailures.merge(e.getFailureCategory(), 1L, Long::sum);
            }
        }

        long activeInvestigations = investigationRepository.countByStatus("OPEN")
                + investigationRepository.countByStatus("INVESTIGATING")
                + investigationRepository.countByStatus("MITIGATION_IN_PROGRESS");

        Map<String, Boolean> sourceAvailability = new HashMap<>();
        for (AutomationSourceAdapter adapter : sourceAdapters) {
            sourceAvailability.put(adapter.getSource().name(), true);
        }

        return MonitoringDashboardMetricsDto.builder()
                .totalExecutions(total)
                .successfulExecutions(successful)
                .failedExecutions(failed)
                .runningExecutions(running)
                .pendingExecutions(pending)
                .retryWaitingExecutions(retrying)
                .deadLetteredExecutions(deadLettered)
                .failureRatePercent(Math.round(failureRate * 10.0) / 10.0)
                .medianDurationMs(medianDuration)
                .mostCommonFailures(mostCommonFailures)
                .executionsBySource(executionsBySource)
                .executionsByStatus(executionsByStatus)
                .activeInvestigationsCount(activeInvestigations)
                .sourceAvailability(sourceAvailability)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UnifiedExecutionDto> getUnifiedExecutions(MonitoringQueryFilter filter) {
        List<UnifiedExecutionDto> results = new ArrayList<>();

        for (AutomationSourceAdapter adapter : sourceAdapters) {
            if (filter.getSource() != null && !filter.getSource().isBlank()) {
                if (!adapter.getSource().name().equalsIgnoreCase(filter.getSource())) {
                    continue;
                }
            }
            try {
                results.addAll(adapter.findExecutions(filter));
            } catch (Exception ex) {
                log.warn("Failed to retrieve executions from adapter {}: {}", adapter.getSource(), ex.getMessage());
            }
        }

        // Sort descending by start time
        results.sort((a, b) -> {
            if (a.getStartTime() == null && b.getStartTime() == null) return 0;
            if (a.getStartTime() == null) return 1;
            if (b.getStartTime() == null) return -1;
            return b.getStartTime().compareTo(a.getStartTime());
        });

        int limit = filter.getSize() != null ? filter.getSize() : 50;
        if (results.size() > limit) {
            return results.subList(0, limit);
        }
        return results;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UnifiedExecutionDto> getExecutionById(String sourceModule, String recordId) {
        for (AutomationSourceAdapter adapter : sourceAdapters) {
            if (sourceModule == null || adapter.getSource().name().equalsIgnoreCase(sourceModule)) {
                Optional<UnifiedExecutionDto> found = adapter.findExecutionById(recordId);
                if (found.isPresent()) return found;
            }
        }
        return Optional.empty();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ExecutionTimelineEventDto> getExecutionTimeline(String correlationId, String sourceModule, String recordId) {
        List<ExecutionTimelineEventDto> timeline = new ArrayList<>();

        for (AutomationSourceAdapter adapter : sourceAdapters) {
            try {
                timeline.addAll(adapter.getTimelineEvents(correlationId, recordId));
            } catch (Exception ex) {
                log.warn("Failed to retrieve timeline events from adapter {}: {}", adapter.getSource(), ex.getMessage());
            }
        }

        // Sort chronologically ascending
        timeline.sort((a, b) -> {
            if (a.getTimestamp() == null && b.getTimestamp() == null) return 0;
            if (a.getTimestamp() == null) return -1;
            if (b.getTimestamp() == null) return 1;
            return a.getTimestamp().compareTo(b.getTimestamp());
        });

        return timeline;
    }
}

