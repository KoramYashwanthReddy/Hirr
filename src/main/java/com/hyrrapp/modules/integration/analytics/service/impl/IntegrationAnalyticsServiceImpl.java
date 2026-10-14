package com.hyrrapp.modules.integration.analytics.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.hyrrapp.modules.integration.analytics.dto.*;
import com.hyrrapp.modules.integration.analytics.model.AnalyticsTimeInterval;
import com.hyrrapp.modules.integration.analytics.model.OperationCategory;
import com.hyrrapp.modules.integration.analytics.service.IntegrationAnalyticsService;
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDelivery;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryStatus;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetter;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntegrationAnalyticsServiceImpl implements IntegrationAnalyticsService {

    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationActivityLogRepository activityLogRepository;
    private final WebhookConfigRepository webhookConfigRepository;
    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final WebhookDeadLetterRepository webhookDeadLetterRepository;
    private final AutomationRuleRepository automationRuleRepository;
    private final AutomationExecutionRepository automationExecutionRepository;
    private final OutboxEventRepository outboxEventRepository;

    private static final int MAX_WINDOW_DAYS = 90;
    private static final String DEFAULT_TIMEZONE = "UTC";

    @Override
    @Transactional(readOnly = true)
    public AnalyticsOverviewResponse getOverview(UserPrincipal principal, LocalDateTime from, LocalDateTime to, AnalyticsTimeInterval interval) {
        requirePrincipal(principal);
        TimeWindow window = normalizeWindow(from, to);
        AnalyticsTimeInterval selectedInterval = interval != null ? interval : AnalyticsTimeInterval.DAILY;

        // Current period metrics
        List<WebhookDelivery> deliveries = getDeliveriesForUser(principal.getId(), window.from(), window.to());
        List<AutomationExecution> executions = getExecutionsForUser(principal.getId(), window.from(), window.to());
        List<OutboxEvent> outboxEvents = outboxEventRepository.findByUserIdAndCreatedAtBetween(principal.getId(), window.from(), window.to());
        List<IntegrationActivityLog> activities = getActivitiesForUser(principal.getId(), window.from(), window.to());

        SubsystemMetricsDto webhookMetrics = calculateWebhookMetrics(deliveries);
        SubsystemMetricsDto workflowMetrics = calculateWorkflowMetrics(executions);
        SubsystemMetricsDto eventBusMetrics = calculateEventBusMetrics(outboxEvents);
        SubsystemMetricsDto activityMetrics = calculateActivityMetrics(activities);

        long totalOps = webhookMetrics.totalCount() + workflowMetrics.totalCount() + eventBusMetrics.totalCount() + activityMetrics.totalCount();
        long successOps = webhookMetrics.successCount() + workflowMetrics.successCount() + eventBusMetrics.successCount() + activityMetrics.successCount();
        long failedOps = webhookMetrics.failureCount() + workflowMetrics.failureCount() + eventBusMetrics.failureCount() + activityMetrics.failureCount();
        double overallSuccessRate = totalOps > 0 ? roundDouble((double) successOps * 100.0 / totalOps) : 100.0;

        List<Double> latencies = new ArrayList<>();
        if (webhookMetrics.avgLatencyMs() != null) latencies.add(webhookMetrics.avgLatencyMs());
        if (workflowMetrics.avgLatencyMs() != null) latencies.add(workflowMetrics.avgLatencyMs());
        if (eventBusMetrics.avgLatencyMs() != null) latencies.add(eventBusMetrics.avgLatencyMs());
        Double overallAvgLatency = latencies.isEmpty() ? null : roundDouble(latencies.stream().mapToDouble(Double::doubleValue).average().orElse(0.0));

        // Previous period comparison
        Duration periodLength = Duration.between(window.from(), window.to());
        LocalDateTime prevFrom = window.from().minus(periodLength);
        LocalDateTime prevTo = window.from();

        List<WebhookDelivery> prevDeliveries = getDeliveriesForUser(principal.getId(), prevFrom, prevTo);
        List<AutomationExecution> prevExecutions = getExecutionsForUser(principal.getId(), prevFrom, prevTo);
        List<OutboxEvent> prevOutbox = outboxEventRepository.findByUserIdAndCreatedAtBetween(principal.getId(), prevFrom, prevTo);
        List<IntegrationActivityLog> prevActivities = getActivitiesForUser(principal.getId(), prevFrom, prevTo);

        long prevTotalOps = prevDeliveries.size() + prevExecutions.size() + prevOutbox.size() + prevActivities.size();
        long prevSuccessOps = countSuccessfulDeliveries(prevDeliveries) + countSuccessfulExecutions(prevExecutions)
                + countSuccessfulEvents(prevOutbox) + prevActivities.size();
        double prevSuccessRate = prevTotalOps > 0 ? roundDouble((double) prevSuccessOps * 100.0 / prevTotalOps) : 100.0;

        Double opsDelta = prevTotalOps > 0 ? roundDouble(((double) (totalOps - prevTotalOps) / prevTotalOps) * 100.0) : null;
        Double rateDelta = prevTotalOps > 0 ? roundDouble(overallSuccessRate - prevSuccessRate) : null;

        PeriodComparisonDto comparison = PeriodComparisonDto.builder()
                .previousPeriodFrom(prevFrom)
                .previousPeriodTo(prevTo)
                .previousTotalOperations(prevTotalOps)
                .previousSuccessRate(prevSuccessRate)
                .operationsDeltaPercentage(opsDelta)
                .successRateDeltaPercentage(rateDelta)
                .build();

        return AnalyticsOverviewResponse.builder()
                .from(window.from())
                .to(window.to())
                .interval(selectedInterval)
                .timezone(DEFAULT_TIMEZONE)
                .totalOperations(totalOps)
                .successfulOperations(successOps)
                .failedOperations(failedOps)
                .overallSuccessRate(overallSuccessRate)
                .overallAvgLatencyMs(overallAvgLatency)
                .comparison(comparison)
                .webhooks(webhookMetrics)
                .workflows(workflowMetrics)
                .eventBus(eventBusMetrics)
                .providerActivities(activityMetrics)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public TimeseriesAnalyticsResponse getTimeseries(UserPrincipal principal, LocalDateTime from, LocalDateTime to, AnalyticsTimeInterval interval) {
        requirePrincipal(principal);
        TimeWindow window = normalizeWindow(from, to);
        AnalyticsTimeInterval selectedInterval = interval != null ? interval : AnalyticsTimeInterval.DAILY;

        List<WebhookDelivery> deliveries = getDeliveriesForUser(principal.getId(), window.from(), window.to());
        List<AutomationExecution> executions = getExecutionsForUser(principal.getId(), window.from(), window.to());
        List<OutboxEvent> outboxEvents = outboxEventRepository.findByUserIdAndCreatedAtBetween(principal.getId(), window.from(), window.to());
        List<IntegrationActivityLog> activities = getActivitiesForUser(principal.getId(), window.from(), window.to());

        List<TimeseriesDataPointDto> dataPoints = generateBuckets(window.from(), window.to(), selectedInterval).stream()
                .map(bucket -> {
                    List<WebhookDelivery> bDeliveries = deliveries.stream()
                            .filter(d -> !d.getCreatedAt().isBefore(bucket.start()) && d.getCreatedAt().isBefore(bucket.end()))
                            .toList();
                    List<AutomationExecution> bExecutions = executions.stream()
                            .filter(e -> !e.getCreatedAt().isBefore(bucket.start()) && e.getCreatedAt().isBefore(bucket.end()))
                            .toList();
                    List<OutboxEvent> bEvents = outboxEvents.stream()
                            .filter(e -> !e.getCreatedAt().isBefore(bucket.start()) && e.getCreatedAt().isBefore(bucket.end()))
                            .toList();
                    List<IntegrationActivityLog> bActivities = activities.stream()
                            .filter(a -> !a.getCreatedAt().isBefore(bucket.start()) && a.getCreatedAt().isBefore(bucket.end()))
                            .toList();

                    long bWhSuccess = countSuccessfulDeliveries(bDeliveries);
                    long bWhFail = countFailedDeliveries(bDeliveries);

                    long bWfSuccess = countSuccessfulExecutions(bExecutions);
                    long bWfFail = countFailedExecutions(bExecutions);

                    long bEbSuccess = countSuccessfulEvents(bEvents);
                    long bEbFail = countFailedEvents(bEvents);

                    long bTotalOps = bDeliveries.size() + bExecutions.size() + bEvents.size() + bActivities.size();
                    long bSuccessOps = bWhSuccess + bWfSuccess + bEbSuccess + bActivities.size();
                    long bFailOps = bWhFail + bWfFail + bEbFail;
                    double bSuccessRate = bTotalOps > 0 ? roundDouble((double) bSuccessOps * 100.0 / bTotalOps) : 100.0;

                    List<Long> latencies = new ArrayList<>();
                    bDeliveries.stream()
                            .filter(d -> d.getCompletedAt() != null)
                            .forEach(d -> latencies.add(Duration.between(d.getCreatedAt(), d.getCompletedAt()).toMillis()));
                    bExecutions.stream()
                            .filter(e -> e.getStartedAt() != null && e.getCompletedAt() != null)
                            .forEach(e -> latencies.add(Duration.between(e.getStartedAt(), e.getCompletedAt()).toMillis()));
                    bEvents.stream()
                            .filter(e -> e.getProcessedAt() != null)
                            .forEach(e -> latencies.add(Duration.between(e.getOccurredAt(), e.getProcessedAt()).toMillis()));

                    Double avgLatency = latencies.isEmpty() ? null : roundDouble(latencies.stream().mapToLong(Long::longValue).average().orElse(0.0));

                    return TimeseriesDataPointDto.builder()
                            .bucketLabel(bucket.label())
                            .bucketStart(bucket.start().toString())
                            .bucketEnd(bucket.end().toString())
                            .totalOperations(bTotalOps)
                            .successfulOperations(bSuccessOps)
                            .failedOperations(bFailOps)
                            .successRate(bSuccessRate)
                            .webhookDeliveries(bDeliveries.size())
                            .workflowExecutions(bExecutions.size())
                            .eventBusEvents(bEvents.size())
                            .providerActivities(bActivities.size())
                            .avgLatencyMs(avgLatency)
                            .build();
                })
                .toList();

        return TimeseriesAnalyticsResponse.builder()
                .from(window.from())
                .to(window.to())
                .interval(selectedInterval)
                .timezone(DEFAULT_TIMEZONE)
                .dataPoints(dataPoints)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public WebhookAnalyticsResponse getWebhookAnalytics(UserPrincipal principal, LocalDateTime from, LocalDateTime to, Long endpointId) {
        requirePrincipal(principal);
        TimeWindow window = normalizeWindow(from, to);

        List<WebhookConfig> userEndpoints = webhookConfigRepository.findByOwnerUserId(principal.getId());
        Map<Long, WebhookConfig> endpointMap = userEndpoints.stream().collect(Collectors.toMap(WebhookConfig::getId, e -> e));

        List<WebhookDelivery> deliveries;
        List<WebhookDeadLetter> deadLetters;

        if (endpointId != null) {
            if (!endpointMap.containsKey(endpointId)) {
                throw new ResourceNotFoundException("Webhook endpoint with ID " + endpointId + " not found or unauthorized");
            }
            deliveries = webhookDeliveryRepository.findByEndpointIdAndCreatedAtBetween(endpointId, window.from(), window.to());
            deadLetters = webhookDeadLetterRepository.findByOwnerUserIdAndEndpointIdAndDeadLetteredAtBetween(principal.getId(), endpointId, window.from(), window.to());
        } else {
            List<Long> endpointIds = new ArrayList<>(endpointMap.keySet());
            deliveries = endpointIds.isEmpty() ? List.of() : webhookDeliveryRepository.findByEndpointIdInAndCreatedAtBetween(endpointIds, window.from(), window.to());
            deadLetters = webhookDeadLetterRepository.findByOwnerUserIdAndDeadLetteredAtBetween(principal.getId(), window.from(), window.to());
        }

        long uniqueDeliveries = deliveries.size();
        long totalAttempts = deliveries.stream().mapToLong(d -> d.getAttemptCount() != null ? d.getAttemptCount() : 1L).sum();
        long retryAttempts = deliveries.stream().mapToLong(d -> {
            long att = d.getAttemptCount() != null ? d.getAttemptCount() : 1L;
            long rep = d.getReplayCount() != null ? d.getReplayCount() : 0L;
            return Math.max(0L, att - 1L) + rep;
        }).sum();

        long successful = deliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.SUCCEEDED).count();
        long failed = deliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.FAILED || d.getStatus() == WebhookDeliveryStatus.DEAD_LETTERED).count();
        long pending = deliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.PENDING || d.getStatus() == WebhookDeliveryStatus.DELIVERING || d.getStatus() == WebhookDeliveryStatus.RETRY_SCHEDULED).count();

        double successRate = uniqueDeliveries > 0 ? roundDouble((double) successful * 100.0 / uniqueDeliveries) : 100.0;

        List<Long> latencies = deliveries.stream()
                .filter(d -> d.getCompletedAt() != null)
                .map(d -> Duration.between(d.getCreatedAt(), d.getCompletedAt()).toMillis())
                .sorted()
                .toList();

        Double avgLatency = latencies.isEmpty() ? null : roundDouble(latencies.stream().mapToLong(Long::longValue).average().orElse(0.0));
        Long minLatency = latencies.isEmpty() ? null : latencies.getFirst();
        Long maxLatency = latencies.isEmpty() ? null : latencies.getLast();
        Double p50 = calculatePercentile(latencies, 0.50);
        Double p90 = calculatePercentile(latencies, 0.90);
        Double p95 = calculatePercentile(latencies, 0.95);

        // Destination breakdown
        Map<Long, List<WebhookDelivery>> byEndpoint = deliveries.stream().collect(Collectors.groupingBy(WebhookDelivery::getEndpointId));
        Map<Long, List<WebhookDeadLetter>> deadLettersByEndpoint = deadLetters.stream().collect(Collectors.groupingBy(WebhookDeadLetter::getEndpointId));

        List<WebhookConfig> targetEndpoints = endpointId != null ? List.of(endpointMap.get(endpointId)) : userEndpoints;
        List<WebhookDestinationMetricsDto> destinationBreakdown = targetEndpoints.stream()
                .map(ep -> {
                    List<WebhookDelivery> epDeliveries = byEndpoint.getOrDefault(ep.getId(), List.of());
                    long epUnique = epDeliveries.size();
                    long epAttempts = epDeliveries.stream().mapToLong(d -> d.getAttemptCount() != null ? d.getAttemptCount() : 1L).sum();
                    long epSuccess = epDeliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.SUCCEEDED).count();
                    long epFailed = epDeliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.FAILED || d.getStatus() == WebhookDeliveryStatus.DEAD_LETTERED).count();
                    long epPending = epDeliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.PENDING || d.getStatus() == WebhookDeliveryStatus.DELIVERING || d.getStatus() == WebhookDeliveryStatus.RETRY_SCHEDULED).count();
                    long epDeadLetters = deadLettersByEndpoint.getOrDefault(ep.getId(), List.of()).size();
                    double epRate = epUnique > 0 ? roundDouble((double) epSuccess * 100.0 / epUnique) : 100.0;

                    List<Long> epLatencies = epDeliveries.stream()
                            .filter(d -> d.getCompletedAt() != null)
                            .map(d -> Duration.between(d.getCreatedAt(), d.getCompletedAt()).toMillis())
                            .toList();
                    Double epAvgLatency = epLatencies.isEmpty() ? null : roundDouble(epLatencies.stream().mapToLong(Long::longValue).average().orElse(0.0));

                    return WebhookDestinationMetricsDto.builder()
                            .endpointId(ep.getId())
                            .endpointName(ep.getName())
                            .targetUrl(ep.getUrl())
                            .active(Boolean.TRUE.equals(ep.getActive()))
                            .totalAttempts(epAttempts)
                            .uniqueDeliveries(epUnique)
                            .successfulDeliveries(epSuccess)
                            .failedDeliveries(epFailed)
                            .pendingDeliveries(epPending)
                            .deadLetters(epDeadLetters)
                            .successRate(epRate)
                            .avgLatencyMs(epAvgLatency)
                            .build();
                })
                .sorted(Comparator.comparing(WebhookDestinationMetricsDto::uniqueDeliveries).reversed())
                .toList();

        // Failure code breakdown
        Map<String, Long> failureCodes = deliveries.stream()
                .filter(d -> d.getFailureCode() != null && !d.getFailureCode().isBlank())
                .collect(Collectors.groupingBy(WebhookDelivery::getFailureCode, Collectors.counting()));

        return WebhookAnalyticsResponse.builder()
                .from(window.from())
                .to(window.to())
                .totalAttempts(totalAttempts)
                .uniqueDeliveries(uniqueDeliveries)
                .successfulDeliveries(successful)
                .failedDeliveries(failed)
                .pendingDeliveries(pending)
                .retryAttempts(retryAttempts)
                .deadLetterCount(deadLetters.size())
                .deliverySuccessRate(successRate)
                .avgLatencyMs(avgLatency)
                .minLatencyMs(minLatency)
                .maxLatencyMs(maxLatency)
                .p50LatencyMs(p50)
                .p90LatencyMs(p90)
                .p95LatencyMs(p95)
                .destinationBreakdown(destinationBreakdown)
                .failureCodeBreakdown(failureCodes)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowAnalyticsResponse getWorkflowAnalytics(UserPrincipal principal, LocalDateTime from, LocalDateTime to, Long ruleId) {
        requirePrincipal(principal);
        TimeWindow window = normalizeWindow(from, to);

        List<AutomationRule> userRules = automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(principal.getId());
        Map<Long, AutomationRule> ruleMap = userRules.stream().collect(Collectors.toMap(AutomationRule::getId, r -> r));

        List<AutomationExecution> executions;
        if (ruleId != null) {
            if (!ruleMap.containsKey(ruleId)) {
                throw new ResourceNotFoundException("Workflow rule with ID " + ruleId + " not found or unauthorized");
            }
            executions = automationExecutionRepository.findByRuleIdAndCreatedAtBetween(ruleId, window.from(), window.to());
        } else {
            List<Long> ruleIds = new ArrayList<>(ruleMap.keySet());
            executions = ruleIds.isEmpty() ? List.of() : automationExecutionRepository.findByRuleIdInAndCreatedAtBetween(ruleIds, window.from(), window.to());
        }

        long totalExecutions = executions.size();
        long successful = executions.stream().filter(e -> e.getStatus() == ExecutionStatus.SUCCESS).count();
        long failed = executions.stream().filter(e -> e.getStatus() == ExecutionStatus.FAILED).count();
        long pending = executions.stream().filter(e -> e.getStatus() == ExecutionStatus.PENDING || e.getStatus() == ExecutionStatus.RUNNING || e.getStatus() == ExecutionStatus.RETRYING).count();
        long retries = executions.stream().mapToLong(e -> Math.max(0, e.getAttemptCount() - 1)).sum();
        double successRate = totalExecutions > 0 ? roundDouble((double) successful * 100.0 / totalExecutions) : 100.0;

        List<Long> durations = executions.stream()
                .filter(e -> e.getStartedAt() != null && e.getCompletedAt() != null)
                .map(e -> Duration.between(e.getStartedAt(), e.getCompletedAt()).toMillis())
                .sorted()
                .toList();

        Double avgDuration = durations.isEmpty() ? null : roundDouble(durations.stream().mapToLong(Long::longValue).average().orElse(0.0));
        Long minDuration = durations.isEmpty() ? null : durations.getFirst();
        Long maxDuration = durations.isEmpty() ? null : durations.getLast();

        Map<Long, List<AutomationExecution>> byRule = executions.stream().collect(Collectors.groupingBy(AutomationExecution::getRuleId));

        List<AutomationRule> targetRules = ruleId != null ? List.of(ruleMap.get(ruleId)) : userRules;
        List<WorkflowRuleMetricsDto> ruleBreakdown = targetRules.stream()
                .map(r -> {
                    List<AutomationExecution> rExecs = byRule.getOrDefault(r.getId(), List.of());
                    long rTotal = rExecs.size();
                    long rSuccess = rExecs.stream().filter(e -> e.getStatus() == ExecutionStatus.SUCCESS).count();
                    long rFailed = rExecs.stream().filter(e -> e.getStatus() == ExecutionStatus.FAILED).count();
                    long rRetries = rExecs.stream().mapToLong(e -> Math.max(0, e.getAttemptCount() - 1)).sum();
                    double rRate = rTotal > 0 ? roundDouble((double) rSuccess * 100.0 / rTotal) : 100.0;

                    List<Long> rDurations = rExecs.stream()
                            .filter(e -> e.getStartedAt() != null && e.getCompletedAt() != null)
                            .map(e -> Duration.between(e.getStartedAt(), e.getCompletedAt()).toMillis())
                            .toList();
                    Double rAvgDuration = rDurations.isEmpty() ? null : roundDouble(rDurations.stream().mapToLong(Long::longValue).average().orElse(0.0));

                    return WorkflowRuleMetricsDto.builder()
                            .ruleId(r.getId())
                            .ruleName(r.getName())
                            .eventType(r.getEventType() != null ? r.getEventType().name() : null)
                            .actionType(r.getActionType() != null ? r.getActionType().name() : null)
                            .enabled(r.isEnabled())
                            .totalExecutions(rTotal)
                            .successfulExecutions(rSuccess)
                            .failedExecutions(rFailed)
                            .retryAttempts(rRetries)
                            .successRate(rRate)
                            .avgDurationMs(rAvgDuration)
                            .build();
                })
                .sorted(Comparator.comparing(WorkflowRuleMetricsDto::totalExecutions).reversed())
                .toList();

        Map<String, Long> actionTypeBreakdown = executions.stream()
                .collect(Collectors.groupingBy(e -> e.getActionType() != null ? e.getActionType().name() : "UNKNOWN", Collectors.counting()));

        Map<String, Long> statusBreakdown = executions.stream()
                .collect(Collectors.groupingBy(e -> e.getStatus() != null ? e.getStatus().name() : "UNKNOWN", Collectors.counting()));

        return WorkflowAnalyticsResponse.builder()
                .from(window.from())
                .to(window.to())
                .totalExecutions(totalExecutions)
                .successfulExecutions(successful)
                .failedExecutions(failed)
                .pendingExecutions(pending)
                .totalRetryAttempts(retries)
                .successRate(successRate)
                .avgDurationMs(avgDuration)
                .minDurationMs(minDuration)
                .maxDurationMs(maxDuration)
                .workflowBreakdown(ruleBreakdown)
                .actionTypeBreakdown(actionTypeBreakdown)
                .statusBreakdown(statusBreakdown)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public EventBusAnalyticsResponse getEventBusAnalytics(UserPrincipal principal, LocalDateTime from, LocalDateTime to, com.hyrrapp.modules.automation.enums.EventType eventType) {
        requirePrincipal(principal);
        TimeWindow window = normalizeWindow(from, to);

        List<OutboxEvent> events;
        if (eventType != null) {
            events = outboxEventRepository.findByUserIdAndEventTypeAndCreatedAtBetween(principal.getId(), eventType, window.from(), window.to());
        } else {
            events = outboxEventRepository.findByUserIdAndCreatedAtBetween(principal.getId(), window.from(), window.to());
        }

        long totalPublished = events.size();
        long processed = events.stream().filter(e -> e.getStatus() == OutboxStatus.PROCESSED).count();
        long pending = events.stream().filter(e -> e.getStatus() == OutboxStatus.PENDING || e.getStatus() == OutboxStatus.PROCESSING).count();
        long failed = events.stream().filter(e -> e.getStatus() == OutboxStatus.FAILED).count();
        long retries = events.stream().mapToLong(e -> Math.max(0, e.getAttemptCount() - 1)).sum();
        double successRate = totalPublished > 0 ? roundDouble((double) processed * 100.0 / totalPublished) : 100.0;

        List<Long> delays = events.stream()
                .filter(e -> e.getProcessedAt() != null)
                .map(e -> Duration.between(e.getOccurredAt(), e.getProcessedAt()).toMillis())
                .sorted()
                .toList();

        Double avgDelay = delays.isEmpty() ? null : roundDouble(delays.stream().mapToLong(Long::longValue).average().orElse(0.0));
        Long minDelay = delays.isEmpty() ? null : delays.getFirst();
        Long maxDelay = delays.isEmpty() ? null : delays.getLast();

        Map<String, Long> eventTypeBreakdown = events.stream()
                .collect(Collectors.groupingBy(e -> e.getEventType() != null ? e.getEventType().name() : "UNKNOWN", Collectors.counting()));

        Map<String, Long> aggregateTypeBreakdown = events.stream()
                .collect(Collectors.groupingBy(e -> e.getAggregateType() != null ? e.getAggregateType() : "UNKNOWN", Collectors.counting()));

        Map<String, Long> statusBreakdown = events.stream()
                .collect(Collectors.groupingBy(e -> e.getStatus() != null ? e.getStatus().name() : "UNKNOWN", Collectors.counting()));

        return EventBusAnalyticsResponse.builder()
                .from(window.from())
                .to(window.to())
                .totalPublished(totalPublished)
                .totalProcessed(processed)
                .totalPending(pending)
                .totalFailed(failed)
                .totalRetryAttempts(retries)
                .processingSuccessRate(successRate)
                .avgProcessingDelayMs(avgDelay)
                .minProcessingDelayMs(minDelay)
                .maxProcessingDelayMs(maxDelay)
                .eventTypeBreakdown(eventTypeBreakdown)
                .aggregateTypeBreakdown(aggregateTypeBreakdown)
                .statusBreakdown(statusBreakdown)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ProviderUsageAnalyticsResponse getProviderUsage(UserPrincipal principal, LocalDateTime from, LocalDateTime to) {
        requirePrincipal(principal);
        TimeWindow window = normalizeWindow(from, to);

        List<IntegrationInstance> instances = instanceRepository.findByUserId(principal.getId());
        List<Long> instanceIds = instances.stream().map(IntegrationInstance::getId).toList();

        List<IntegrationActivityLog> activities = instanceIds.isEmpty() ? List.of() :
                activityLogRepository.findByInstanceIdInAndCreatedAtBetween(instanceIds, window.from(), window.to());

        Map<Long, List<IntegrationActivityLog>> activitiesByInstance = activities.stream()
                .collect(Collectors.groupingBy(IntegrationActivityLog::getInstanceId));

        int activeCount = (int) instances.stream().filter(IntegrationInstance::isEnabled).count();

        List<ProviderUsageDto> providers = instances.stream()
                .map(inst -> {
                    List<IntegrationActivityLog> instActivities = activitiesByInstance.getOrDefault(inst.getId(), List.of());
                    LocalDateTime lastActivity = instActivities.stream()
                            .map(IntegrationActivityLog::getCreatedAt)
                            .max(LocalDateTime::compareTo)
                            .orElse(inst.getUpdatedAt());

                    return ProviderUsageDto.builder()
                            .instanceId(inst.getId())
                            .instanceName(inst.getName())
                            .providerId(inst.getProviderId())
                            .providerName(inst.getName())
                            .category(inst.getScope() != null ? inst.getScope().name() : "SYSTEM")
                            .lifecycleState(inst.getStatus() != null ? inst.getStatus().name() : "UNKNOWN")
                            .enabled(inst.isEnabled())
                            .totalActivities(instActivities.size())
                            .lastActivityAt(lastActivity)
                            .build();
                })
                .sorted(Comparator.comparing(ProviderUsageDto::totalActivities).reversed())
                .toList();

        Optional<IntegrationInstance> openAiInstance = instances.stream()
                .filter(i -> "openai-screening".equalsIgnoreCase(i.getProviderId()))
                .findFirst();

        AiUsageSummaryDto aiSummary;
        if (openAiInstance.isPresent()) {
            IntegrationInstance aiInst = openAiInstance.get();
            List<IntegrationActivityLog> aiActivities = activitiesByInstance.getOrDefault(aiInst.getId(), List.of());
            aiSummary = AiUsageSummaryDto.builder()
                    .providerId(aiInst.getProviderId())
                    .configured(true)
                    .enabled(aiInst.isEnabled())
                    .totalRequests(aiActivities.size())
                    .tokenTrackingAvailable(false)
                    .tokensUsed(null)
                    .estimatedCostUsd(null)
                    .measurementNotice("Token counts and provider costs are not tracked by the stateless OpenAI screening adapter.")
                    .build();
        } else {
            aiSummary = AiUsageSummaryDto.builder()
                    .providerId("openai-screening")
                    .configured(false)
                    .enabled(false)
                    .totalRequests(0L)
                    .tokenTrackingAvailable(false)
                    .tokensUsed(null)
                    .estimatedCostUsd(null)
                    .measurementNotice("OpenAI screening integration is not configured for this account.")
                    .build();
        }

        return ProviderUsageAnalyticsResponse.builder()
                .from(window.from())
                .to(window.to())
                .totalConfiguredInstances(instances.size())
                .activeInstances(activeCount)
                .totalActivities(activities.size())
                .providers(providers)
                .aiUsageSummary(aiSummary)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportCsv(UserPrincipal principal, LocalDateTime from, LocalDateTime to) {
        requirePrincipal(principal);
        TimeWindow window = normalizeWindow(from, to);

        List<AnalyticsExportItemDto> items = new ArrayList<>();

        // Webhooks
        List<WebhookDelivery> deliveries = getDeliveriesForUser(principal.getId(), window.from(), window.to());
        for (WebhookDelivery d : deliveries) {
            Double duration = d.getCompletedAt() != null ? (double) Duration.between(d.getCreatedAt(), d.getCompletedAt()).toMillis() : null;
            items.add(AnalyticsExportItemDto.builder()
                    .timestamp(d.getCreatedAt())
                    .category(OperationCategory.WEBHOOK_DELIVERY.name())
                    .operation(d.getEventType())
                    .resourceIdentifier(d.getDeliveryId())
                    .status(d.getStatus().name())
                    .durationMs(duration)
                    .attemptCount(d.getAttemptCount())
                    .failureReason(d.getFailureMessage())
                    .build());
        }

        // Workflows
        List<AutomationExecution> executions = getExecutionsForUser(principal.getId(), window.from(), window.to());
        for (AutomationExecution e : executions) {
            Double duration = (e.getStartedAt() != null && e.getCompletedAt() != null) ?
                    (double) Duration.between(e.getStartedAt(), e.getCompletedAt()).toMillis() : null;
            items.add(AnalyticsExportItemDto.builder()
                    .timestamp(e.getCreatedAt())
                    .category(OperationCategory.WORKFLOW_EXECUTION.name())
                    .operation(e.getActionType() != null ? e.getActionType().name() : "ACTION")
                    .resourceIdentifier("rule-" + e.getRuleId() + "-event-" + e.getEventId())
                    .status(e.getStatus().name())
                    .durationMs(duration)
                    .attemptCount(e.getAttemptCount())
                    .failureReason(e.getFailureReason())
                    .build());
        }

        // Event Bus
        List<OutboxEvent> outbox = outboxEventRepository.findByUserIdAndCreatedAtBetween(principal.getId(), window.from(), window.to());
        for (OutboxEvent ev : outbox) {
            Double delay = ev.getProcessedAt() != null ? (double) Duration.between(ev.getOccurredAt(), ev.getProcessedAt()).toMillis() : null;
            items.add(AnalyticsExportItemDto.builder()
                    .timestamp(ev.getCreatedAt())
                    .category(OperationCategory.EVENT_BUS.name())
                    .operation(ev.getEventType() != null ? ev.getEventType().name() : "EVENT")
                    .resourceIdentifier(ev.getEventId())
                    .status(ev.getStatus().name())
                    .durationMs(delay)
                    .attemptCount(ev.getAttemptCount())
                    .failureReason(ev.getFailureReason())
                    .build());
        }

        // External provider activities
        List<IntegrationActivityLog> activities = getActivitiesForUser(principal.getId(), window.from(), window.to());
        for (IntegrationActivityLog a : activities) {
            items.add(AnalyticsExportItemDto.builder()
                    .timestamp(a.getCreatedAt())
                    .category(OperationCategory.EXTERNAL_API.name())
                    .operation(a.getEventType() != null ? a.getEventType().name() : "ACTIVITY")
                    .resourceIdentifier("instance-" + a.getInstanceId())
                    .status(a.getNewStatus() != null ? a.getNewStatus().name() : "LOGGED")
                    .durationMs(null)
                    .attemptCount(1)
                    .failureReason(null)
                    .build());
        }

        // Sort descending by timestamp
        items.sort(Comparator.comparing(AnalyticsExportItemDto::timestamp).reversed());

        StringBuilder csv = new StringBuilder();
        csv.append("Timestamp,Category,Operation,ResourceIdentifier,Status,DurationMs,AttemptCount,FailureReason\r\n");
        DateTimeFormatter formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

        for (AnalyticsExportItemDto item : items) {
            csv.append(escapeCsv(item.timestamp() != null ? item.timestamp().format(formatter) : "")).append(",");
            csv.append(escapeCsv(item.category())).append(",");
            csv.append(escapeCsv(item.operation())).append(",");
            csv.append(escapeCsv(item.resourceIdentifier())).append(",");
            csv.append(escapeCsv(item.status())).append(",");
            csv.append(item.durationMs() != null ? String.format(Locale.US, "%.1f", item.durationMs()) : "").append(",");
            csv.append(item.attemptCount() != null ? item.attemptCount().toString() : "1").append(",");
            csv.append(escapeCsv(item.failureReason())).append("\r\n");
        }

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    // --- Private Helper Methods ---

    private void requirePrincipal(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authenticated user required for integration analytics");
        }
    }

    private record TimeWindow(LocalDateTime from, LocalDateTime to) {}

    private TimeWindow normalizeWindow(LocalDateTime from, LocalDateTime to) {
        LocalDateTime effectiveTo = to != null ? to : LocalDateTime.now();
        LocalDateTime effectiveFrom = from != null ? from : effectiveTo.minusDays(7);

        if (effectiveFrom.isAfter(effectiveTo)) {
            effectiveFrom = effectiveTo.minusDays(7);
        }

        if (ChronoUnit.DAYS.between(effectiveFrom, effectiveTo) > MAX_WINDOW_DAYS) {
            effectiveFrom = effectiveTo.minusDays(MAX_WINDOW_DAYS);
        }

        return new TimeWindow(effectiveFrom, effectiveTo);
    }

    private List<WebhookDelivery> getDeliveriesForUser(Long userId, LocalDateTime from, LocalDateTime to) {
        List<WebhookConfig> endpoints = webhookConfigRepository.findByOwnerUserId(userId);
        if (endpoints.isEmpty()) return List.of();
        List<Long> ids = endpoints.stream().map(WebhookConfig::getId).toList();
        return webhookDeliveryRepository.findByEndpointIdInAndCreatedAtBetween(ids, from, to);
    }

    private List<AutomationExecution> getExecutionsForUser(Long userId, LocalDateTime from, LocalDateTime to) {
        List<AutomationRule> rules = automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(userId);
        if (rules.isEmpty()) return List.of();
        List<Long> ruleIds = rules.stream().map(AutomationRule::getId).toList();
        return automationExecutionRepository.findByRuleIdInAndCreatedAtBetween(ruleIds, from, to);
    }

    private List<IntegrationActivityLog> getActivitiesForUser(Long userId, LocalDateTime from, LocalDateTime to) {
        List<IntegrationInstance> instances = instanceRepository.findByUserId(userId);
        if (instances.isEmpty()) return List.of();
        List<Long> instanceIds = instances.stream().map(IntegrationInstance::getId).toList();
        return activityLogRepository.findByInstanceIdInAndCreatedAtBetween(instanceIds, from, to);
    }

    private SubsystemMetricsDto calculateWebhookMetrics(List<WebhookDelivery> deliveries) {
        long total = deliveries.size();
        long success = countSuccessfulDeliveries(deliveries);
        long fail = countFailedDeliveries(deliveries);
        double rate = total > 0 ? roundDouble((double) success * 100.0 / total) : 100.0;

        List<Long> latencies = deliveries.stream()
                .filter(d -> d.getCompletedAt() != null)
                .map(d -> Duration.between(d.getCreatedAt(), d.getCompletedAt()).toMillis())
                .toList();
        Double avgLatency = latencies.isEmpty() ? null : roundDouble(latencies.stream().mapToLong(Long::longValue).average().orElse(0.0));

        return SubsystemMetricsDto.builder()
                .totalCount(total)
                .successCount(success)
                .failureCount(fail)
                .successRate(rate)
                .avgLatencyMs(avgLatency)
                .build();
    }

    private SubsystemMetricsDto calculateWorkflowMetrics(List<AutomationExecution> executions) {
        long total = executions.size();
        long success = countSuccessfulExecutions(executions);
        long fail = countFailedExecutions(executions);
        double rate = total > 0 ? roundDouble((double) success * 100.0 / total) : 100.0;

        List<Long> durations = executions.stream()
                .filter(e -> e.getStartedAt() != null && e.getCompletedAt() != null)
                .map(e -> Duration.between(e.getStartedAt(), e.getCompletedAt()).toMillis())
                .toList();
        Double avgDuration = durations.isEmpty() ? null : roundDouble(durations.stream().mapToLong(Long::longValue).average().orElse(0.0));

        return SubsystemMetricsDto.builder()
                .totalCount(total)
                .successCount(success)
                .failureCount(fail)
                .successRate(rate)
                .avgLatencyMs(avgDuration)
                .build();
    }

    private SubsystemMetricsDto calculateEventBusMetrics(List<OutboxEvent> events) {
        long total = events.size();
        long success = countSuccessfulEvents(events);
        long fail = countFailedEvents(events);
        double rate = total > 0 ? roundDouble((double) success * 100.0 / total) : 100.0;

        List<Long> delays = events.stream()
                .filter(e -> e.getProcessedAt() != null)
                .map(e -> Duration.between(e.getOccurredAt(), e.getProcessedAt()).toMillis())
                .toList();
        Double avgDelay = delays.isEmpty() ? null : roundDouble(delays.stream().mapToLong(Long::longValue).average().orElse(0.0));

        return SubsystemMetricsDto.builder()
                .totalCount(total)
                .successCount(success)
                .failureCount(fail)
                .successRate(rate)
                .avgLatencyMs(avgDelay)
                .build();
    }

    private SubsystemMetricsDto calculateActivityMetrics(List<IntegrationActivityLog> activities) {
        long total = activities.size();
        return SubsystemMetricsDto.builder()
                .totalCount(total)
                .successCount(total)
                .failureCount(0L)
                .successRate(100.0)
                .avgLatencyMs(null)
                .build();
    }

    private long countSuccessfulDeliveries(List<WebhookDelivery> deliveries) {
        return deliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.SUCCEEDED).count();
    }

    private long countFailedDeliveries(List<WebhookDelivery> deliveries) {
        return deliveries.stream().filter(d -> d.getStatus() == WebhookDeliveryStatus.FAILED || d.getStatus() == WebhookDeliveryStatus.DEAD_LETTERED).count();
    }

    private long countSuccessfulExecutions(List<AutomationExecution> executions) {
        return executions.stream().filter(e -> e.getStatus() == ExecutionStatus.SUCCESS).count();
    }

    private long countFailedExecutions(List<AutomationExecution> executions) {
        return executions.stream().filter(e -> e.getStatus() == ExecutionStatus.FAILED).count();
    }

    private long countSuccessfulEvents(List<OutboxEvent> events) {
        return events.stream().filter(e -> e.getStatus() == OutboxStatus.PROCESSED).count();
    }

    private long countFailedEvents(List<OutboxEvent> events) {
        return events.stream().filter(e -> e.getStatus() == OutboxStatus.FAILED).count();
    }

    private record Bucket(LocalDateTime start, LocalDateTime end, String label) {}

    private List<Bucket> generateBuckets(LocalDateTime from, LocalDateTime to, AnalyticsTimeInterval interval) {
        List<Bucket> buckets = new ArrayList<>();
        LocalDateTime cursor = from;

        DateTimeFormatter hourlyFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:00");
        DateTimeFormatter dailyFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        DateTimeFormatter monthlyFmt = DateTimeFormatter.ofPattern("yyyy-MM");

        while (cursor.isBefore(to)) {
            LocalDateTime next = switch (interval) {
                case HOURLY -> cursor.plusHours(1);
                case WEEKLY -> cursor.plusWeeks(1);
                case MONTHLY -> cursor.plusMonths(1);
                case DAILY -> cursor.plusDays(1);
            };
            String label = switch (interval) {
                case HOURLY -> cursor.format(hourlyFmt);
                case WEEKLY -> "Wk of " + cursor.format(dailyFmt);
                case MONTHLY -> cursor.format(monthlyFmt);
                case DAILY -> cursor.format(dailyFmt);
            };
            if (next.isAfter(to)) next = to;
            buckets.add(new Bucket(cursor, next, label));
            cursor = next;
        }

        return buckets;
    }

    private Double calculatePercentile(List<Long> sortedValues, double percentile) {
        if (sortedValues == null || sortedValues.isEmpty()) return null;
        int index = (int) Math.round(percentile * (sortedValues.size() - 1));
        index = Math.max(0, Math.min(index, sortedValues.size() - 1));
        return (double) sortedValues.get(index);
    }

    private double roundDouble(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n") || escaped.contains("\r")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }
}
