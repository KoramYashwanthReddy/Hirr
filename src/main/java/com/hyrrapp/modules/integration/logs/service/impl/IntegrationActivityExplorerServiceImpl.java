package com.hyrrapp.modules.integration.logs.service.impl;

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
import com.hyrrapp.modules.integration.entity.IntegrationActivityLog;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.logs.dto.*;
import com.hyrrapp.modules.integration.logs.model.ActivityCategory;
import com.hyrrapp.modules.integration.logs.model.ActivityOutcome;
import com.hyrrapp.modules.integration.logs.service.IntegrationActivityExplorerService;
import com.hyrrapp.modules.integration.logs.util.IntegrationLogSanitizer;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDelivery;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryStatus;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetter;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetterRepository;
import com.hyrrapp.modules.webhook.recovery.WebhookRecoveryAudit;
import com.hyrrapp.modules.webhook.recovery.WebhookRecoveryAuditRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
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
public class IntegrationActivityExplorerServiceImpl implements IntegrationActivityExplorerService {

    private final WebhookConfigRepository webhookConfigRepository;
    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final WebhookDeadLetterRepository webhookDeadLetterRepository;
    private final WebhookRecoveryAuditRepository webhookRecoveryAuditRepository;
    private final AutomationRuleRepository automationRuleRepository;
    private final AutomationExecutionRepository automationExecutionRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final IntegrationInstanceRepository instanceRepository;
    private final IntegrationActivityLogRepository activityLogRepository;

    private static final int MAX_WINDOW_DAYS = 90;

    @Override
    @Transactional(readOnly = true)
    public Page<UnifiedActivityItemDto> searchActivities(
            UserPrincipal principal,
            LocalDateTime from,
            LocalDateTime to,
            ActivityCategory category,
            ActivityOutcome outcome,
            String eventId,
            String query,
            Pageable pageable
    ) {
        requirePrincipal(principal);
        TimeWindow window = normalizeWindow(from, to);

        List<UnifiedActivityItemDto> items = fetchActivities(principal.getId(), window.from(), window.to(), category, eventId);

        // Apply outcome filter
        if (outcome != null) {
            items = items.stream().filter(item -> item.outcome() == outcome).toList();
        }

        // Apply text query filter
        if (query != null && !query.isBlank()) {
            String lowerQ = query.trim().toLowerCase();
            items = items.stream().filter(item ->
                    (item.identifier() != null && item.identifier().toLowerCase().contains(lowerQ)) ||
                    (item.resourceName() != null && item.resourceName().toLowerCase().contains(lowerQ)) ||
                    (item.eventType() != null && item.eventType().toLowerCase().contains(lowerQ)) ||
                    (item.summary() != null && item.summary().toLowerCase().contains(lowerQ))
            ).toList();
        }

        // Stable sort: occurredAt DESC, then activityId ASC
        items = new ArrayList<>(items);
        items.sort(Comparator.comparing(UnifiedActivityItemDto::occurredAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(UnifiedActivityItemDto::activityId));

        if (pageable == null || pageable.isUnpaged()) {
            return new PageImpl<>(items, Pageable.unpaged(), items.size());
        }

        int pageSize = pageable.getPageSize();
        int pageNumber = pageable.getPageNumber();
        int start = Math.min(pageNumber * pageSize, items.size());
        int end = Math.min(start + pageSize, items.size());

        List<UnifiedActivityItemDto> pageContent = items.subList(start, end);
        return new PageImpl<>(pageContent, pageable, items.size());
    }

    @Override
    @Transactional(readOnly = true)
    public UnifiedActivityDetailResponse getActivityDetail(UserPrincipal principal, String activityId) {
        requirePrincipal(principal);
        if (activityId == null || activityId.isBlank()) {
            throw new ResourceNotFoundException("Activity identifier is required");
        }

        if (activityId.startsWith("wh_del_")) {
            String deliveryId = activityId.substring("wh_del_".length());
            List<WebhookConfig> userEndpoints = webhookConfigRepository.findByOwnerUserId(principal.getId());
            List<Long> epIds = userEndpoints.stream().map(WebhookConfig::getId).toList();
            WebhookDelivery delivery = webhookDeliveryRepository.findByDeliveryIdAndEndpointIdIn(deliveryId, epIds)
                    .orElseThrow(() -> new ResourceNotFoundException("Webhook delivery activity not found: " + activityId));

            Map<Long, String> epNames = userEndpoints.stream().collect(Collectors.toMap(WebhookConfig::getId, WebhookConfig::getName));
            UnifiedActivityItemDto item = mapWebhookDelivery(delivery, epNames);

            String failureReason = IntegrationLogSanitizer.sanitize(delivery.getFailureMessage());
            String failureCode = delivery.getFailureCode();
            String details = "Endpoint: " + epNames.getOrDefault(delivery.getEndpointId(), "Endpoint #" + delivery.getEndpointId())
                    + ", Last HTTP: " + delivery.getLastHttpStatus() + ", Replays: " + delivery.getReplayCount();

            int relDeliveries = 1;
            int relExecs = 0;
            if (delivery.getEventId() != null) {
                relExecs = automationExecutionRepository.findByEventIdAndRuleIdIn(delivery.getEventId(), getUserRuleIds(principal.getId())).size();
            }

            return UnifiedActivityDetailResponse.builder()
                    .item(item)
                    .failureCode(failureCode)
                    .failureReason(failureReason)
                    .details(details)
                    .hasCorrelationTrace(delivery.getEventId() != null && !delivery.getEventId().isBlank())
                    .relatedDeliveriesCount(relDeliveries)
                    .relatedExecutionsCount(relExecs)
                    .build();
        }

        if (activityId.startsWith("wf_exec_")) {
            long execId;
            try {
                execId = Long.parseLong(activityId.substring("wf_exec_".length()));
            } catch (NumberFormatException e) {
                throw new ResourceNotFoundException("Invalid workflow execution ID in: " + activityId);
            }
            List<Long> userRuleIds = getUserRuleIds(principal.getId());
            AutomationExecution exec = automationExecutionRepository.findByIdAndRuleIdIn(execId, userRuleIds)
                    .orElseThrow(() -> new ResourceNotFoundException("Workflow execution activity not found: " + activityId));

            List<AutomationRule> rules = automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(principal.getId());
            Map<Long, String> ruleNames = rules.stream().collect(Collectors.toMap(AutomationRule::getId, AutomationRule::getName));
            UnifiedActivityItemDto item = mapWorkflowExecution(exec, ruleNames);

            String failureReason = IntegrationLogSanitizer.sanitize(exec.getFailureReason());
            String details = "Rule: " + ruleNames.getOrDefault(exec.getRuleId(), "Rule #" + exec.getRuleId())
                    + ", Action: " + exec.getActionType() + ", Attempt: " + exec.getAttemptCount();

            int relDeliveries = 0;
            int relExecs = 1;
            if (exec.getEventId() != null) {
                List<Long> epIds = webhookConfigRepository.findByOwnerUserId(principal.getId()).stream().map(WebhookConfig::getId).toList();
                relDeliveries = webhookDeliveryRepository.findByEventIdAndEndpointIdIn(exec.getEventId(), epIds).size();
            }

            return UnifiedActivityDetailResponse.builder()
                    .item(item)
                    .failureCode(null)
                    .failureReason(failureReason)
                    .details(details)
                    .hasCorrelationTrace(exec.getEventId() != null && !exec.getEventId().isBlank())
                    .relatedDeliveriesCount(relDeliveries)
                    .relatedExecutionsCount(relExecs)
                    .build();
        }

        if (activityId.startsWith("eb_evt_")) {
            String eventId = activityId.substring("eb_evt_".length());
            OutboxEvent event = outboxEventRepository.findByEventIdAndUserId(eventId, principal.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Event bus activity not found: " + activityId));

            UnifiedActivityItemDto item = mapOutboxEvent(event);
            String failureReason = IntegrationLogSanitizer.sanitize(event.getFailureReason());
            String details = "Aggregate: " + event.getAggregateType() + " #" + event.getAggregateId() + ", Status: " + event.getStatus();

            List<Long> epIds = webhookConfigRepository.findByOwnerUserId(principal.getId()).stream().map(WebhookConfig::getId).toList();
            int relDeliveries = webhookDeliveryRepository.findByEventIdAndEndpointIdIn(event.getEventId(), epIds).size();
            int relExecs = automationExecutionRepository.findByEventIdAndRuleIdIn(event.getEventId(), getUserRuleIds(principal.getId())).size();

            return UnifiedActivityDetailResponse.builder()
                    .item(item)
                    .failureCode(null)
                    .failureReason(failureReason)
                    .details(details)
                    .hasCorrelationTrace(true)
                    .relatedDeliveriesCount(relDeliveries)
                    .relatedExecutionsCount(relExecs)
                    .build();
        }

        if (activityId.startsWith("prov_act_")) {
            long actId;
            try {
                actId = Long.parseLong(activityId.substring("prov_act_".length()));
            } catch (NumberFormatException e) {
                throw new ResourceNotFoundException("Invalid provider activity ID in: " + activityId);
            }
            List<IntegrationInstance> instances = instanceRepository.findByUserId(principal.getId());
            List<Long> instanceIds = instances.stream().map(IntegrationInstance::getId).toList();
            IntegrationActivityLog act = activityLogRepository.findById(actId)
                    .filter(a -> instanceIds.contains(a.getInstanceId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Provider activity not found: " + activityId));

            Map<Long, String> instNames = instances.stream().collect(Collectors.toMap(IntegrationInstance::getId, IntegrationInstance::getName));
            UnifiedActivityItemDto item = mapActivityLog(act, instNames);

            return UnifiedActivityDetailResponse.builder()
                    .item(item)
                    .failureCode(null)
                    .failureReason(null)
                    .details(IntegrationLogSanitizer.sanitize(act.getDetails()))
                    .hasCorrelationTrace(false)
                    .relatedDeliveriesCount(0)
                    .relatedExecutionsCount(0)
                    .build();
        }

        throw new ResourceNotFoundException("Unknown activity ID scheme: " + activityId);
    }

    @Override
    @Transactional(readOnly = true)
    public IntegrationTraceGraphResponse getTraceGraph(UserPrincipal principal, String eventId) {
        requirePrincipal(principal);
        if (eventId == null || eventId.isBlank()) {
            throw new ResourceNotFoundException("Event ID is required for trace graph");
        }

        // 1. Root Event
        Optional<OutboxEvent> optEvent = outboxEventRepository.findByEventIdAndUserId(eventId, principal.getId());

        // 2. Downstream Workflows
        List<Long> userRuleIds = getUserRuleIds(principal.getId());
        List<AutomationExecution> executions = userRuleIds.isEmpty() ? List.of() :
                automationExecutionRepository.findByEventIdAndRuleIdIn(eventId, userRuleIds);

        // 3. Downstream Webhook Deliveries
        List<WebhookConfig> userEndpoints = webhookConfigRepository.findByOwnerUserId(principal.getId());
        List<Long> epIds = userEndpoints.stream().map(WebhookConfig::getId).toList();
        List<WebhookDelivery> deliveries = epIds.isEmpty() ? List.of() :
                webhookDeliveryRepository.findByEventIdAndEndpointIdIn(eventId, epIds);

        // If no records in any category match this user, throw 404
        if (optEvent.isEmpty() && executions.isEmpty() && deliveries.isEmpty()) {
            throw new ResourceNotFoundException("No trace records found for event ID: " + eventId);
        }

        Map<Long, String> ruleNames = automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(principal.getId()).stream()
                .collect(Collectors.toMap(AutomationRule::getId, AutomationRule::getName));
        Map<Long, String> epNames = userEndpoints.stream().collect(Collectors.toMap(WebhookConfig::getId, WebhookConfig::getName));

        TraceNodeDto rootNode = null;
        if (optEvent.isPresent()) {
            OutboxEvent ev = optEvent.get();
            Long duration = ev.getProcessedAt() != null ? Duration.between(ev.getOccurredAt(), ev.getProcessedAt()).toMillis() : null;
            rootNode = TraceNodeDto.builder()
                    .nodeId("eb_evt_" + ev.getEventId())
                    .nodeType("EVENT")
                    .title("Event: " + ev.getEventType())
                    .identifier(ev.getEventId())
                    .status(ev.getStatus().name())
                    .timestamp(ev.getOccurredAt())
                    .durationMs(duration)
                    .detail("Aggregate: " + ev.getAggregateType() + " #" + ev.getAggregateId())
                    .children(new ArrayList<>())
                    .build();
        }

        List<TraceNodeDto> wfNodes = new ArrayList<>();
        for (AutomationExecution ex : executions) {
            Long duration = (ex.getStartedAt() != null && ex.getCompletedAt() != null) ?
                    Duration.between(ex.getStartedAt(), ex.getCompletedAt()).toMillis() : null;
            TraceNodeDto wfNode = TraceNodeDto.builder()
                    .nodeId("wf_exec_" + ex.getId())
                    .nodeType("WORKFLOW")
                    .title("Workflow: " + ruleNames.getOrDefault(ex.getRuleId(), "Rule #" + ex.getRuleId()))
                    .identifier("Rule #" + ex.getRuleId() + " (" + ex.getActionType() + ")")
                    .status(ex.getStatus().name())
                    .timestamp(ex.getCreatedAt())
                    .durationMs(duration)
                    .detail("Action: " + ex.getActionType() + ", Attempt: " + ex.getAttemptCount())
                    .children(new ArrayList<>())
                    .build();
            wfNodes.add(wfNode);
            if (rootNode != null) rootNode.children().add(wfNode);
        }

        List<TraceNodeDto> whNodes = new ArrayList<>();
        List<TraceNodeDto> recNodes = new ArrayList<>();

        for (WebhookDelivery d : deliveries) {
            Long duration = d.getCompletedAt() != null ? Duration.between(d.getCreatedAt(), d.getCompletedAt()).toMillis() : null;
            TraceNodeDto whNode = TraceNodeDto.builder()
                    .nodeId("wh_del_" + d.getDeliveryId())
                    .nodeType("WEBHOOK")
                    .title("Webhook: " + epNames.getOrDefault(d.getEndpointId(), "Endpoint #" + d.getEndpointId()))
                    .identifier(d.getDeliveryId())
                    .status(d.getStatus().name())
                    .timestamp(d.getCreatedAt())
                    .durationMs(duration)
                    .detail("HTTP Status: " + d.getLastHttpStatus() + ", Attempts: " + d.getAttemptCount())
                    .children(new ArrayList<>())
                    .build();

            // Check recovery actions and dead letters
            Optional<WebhookDeadLetter> deadLetter = webhookDeadLetterRepository.findByDeliveryIdAndOwnerUserId(d.getDeliveryId(), principal.getId());
            if (deadLetter.isPresent()) {
                TraceNodeDto dlNode = TraceNodeDto.builder()
                        .nodeId("wh_dl_" + deadLetter.get().getId())
                        .nodeType("DEAD_LETTER")
                        .title("Dead Letter: " + d.getDeliveryId())
                        .identifier(d.getDeliveryId())
                        .status("DEAD_LETTERED")
                        .timestamp(deadLetter.get().getDeadLetteredAt())
                        .durationMs(null)
                        .detail(IntegrationLogSanitizer.sanitize(deadLetter.get().getFailureMessage()))
                        .children(new ArrayList<>())
                        .build();
                whNode.children().add(dlNode);
                recNodes.add(dlNode);
            }

            List<WebhookRecoveryAudit> recoveryAudits = webhookRecoveryAuditRepository.findByDeliveryIdAndOwnerUserIdOrderByCreatedAtDesc(d.getDeliveryId(), principal.getId());
            for (WebhookRecoveryAudit audit : recoveryAudits) {
                TraceNodeDto recNode = TraceNodeDto.builder()
                        .nodeId("wh_rec_" + audit.getId())
                        .nodeType("RECOVERY")
                        .title("Recovery Action: " + audit.getAction())
                        .identifier(audit.getDeliveryId())
                        .status(audit.getOutcome())
                        .timestamp(audit.getCreatedAt())
                        .durationMs(null)
                        .detail(IntegrationLogSanitizer.sanitize(audit.getDetail()))
                        .children(new ArrayList<>())
                        .build();
                whNode.children().add(recNode);
                recNodes.add(recNode);
            }

            whNodes.add(whNode);
            if (rootNode != null) rootNode.children().add(whNode);
        }

        int total = (rootNode != null ? 1 : 0) + wfNodes.size() + whNodes.size() + recNodes.size();

        return IntegrationTraceGraphResponse.builder()
                .eventId(eventId)
                .rootEvent(rootNode)
                .workflowNodes(wfNodes)
                .webhookNodes(whNodes)
                .recoveryNodes(recNodes)
                .totalNodes(total)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ActivityFilterOptionsDto getFilterOptions(UserPrincipal principal) {
        requirePrincipal(principal);

        List<String> categories = Arrays.stream(ActivityCategory.values()).map(Enum::name).toList();
        List<String> outcomes = Arrays.stream(ActivityOutcome.values()).map(Enum::name).toList();

        List<Map<String, Object>> endpoints = webhookConfigRepository.findByOwnerUserId(principal.getId()).stream()
                .map(e -> Map.<String, Object>of("id", e.getId(), "name", e.getName()))
                .toList();

        List<Map<String, Object>> rules = automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(principal.getId()).stream()
                .map(r -> Map.<String, Object>of("id", r.getId(), "name", r.getName()))
                .toList();

        List<Map<String, Object>> instances = instanceRepository.findByUserId(principal.getId()).stream()
                .map(i -> Map.<String, Object>of("id", i.getId(), "name", i.getName()))
                .toList();

        return ActivityFilterOptionsDto.builder()
                .categories(categories)
                .outcomes(outcomes)
                .endpoints(endpoints)
                .rules(rules)
                .instances(instances)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportCsv(
            UserPrincipal principal,
            LocalDateTime from,
            LocalDateTime to,
            ActivityCategory category,
            ActivityOutcome outcome,
            String eventId,
            String query
    ) {
        Page<UnifiedActivityItemDto> page = searchActivities(principal, from, to, category, outcome, eventId, query, Pageable.unpaged());
        List<UnifiedActivityItemDto> items = page.getContent();

        StringBuilder csv = new StringBuilder();
        csv.append("ActivityId,Category,EventType,Identifier,ResourceName,Outcome,Status,OccurredAt,CompletedAt,DurationMs,AttemptCount,Summary,EventId\r\n");
        DateTimeFormatter formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

        for (UnifiedActivityItemDto it : items) {
            csv.append(escapeCsv(it.activityId())).append(",");
            csv.append(escapeCsv(it.category() != null ? it.category().name() : "")).append(",");
            csv.append(escapeCsv(it.eventType())).append(",");
            csv.append(escapeCsv(it.identifier())).append(",");
            csv.append(escapeCsv(it.resourceName())).append(",");
            csv.append(escapeCsv(it.outcome() != null ? it.outcome().name() : "")).append(",");
            csv.append(escapeCsv(it.status())).append(",");
            csv.append(it.occurredAt() != null ? it.occurredAt().format(formatter) : "").append(",");
            csv.append(it.completedAt() != null ? it.completedAt().format(formatter) : "").append(",");
            csv.append(it.durationMs() != null ? it.durationMs().toString() : "").append(",");
            csv.append(it.attemptCount() != null ? it.attemptCount().toString() : "1").append(",");
            csv.append(escapeCsv(it.summary())).append(",");
            csv.append(escapeCsv(it.eventId())).append("\r\n");
        }

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    // --- Private Helper Methods ---

    private void requirePrincipal(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authenticated user required for integration activity explorer");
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

    private List<Long> getUserRuleIds(Long userId) {
        return automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(userId).stream()
                .map(AutomationRule::getId)
                .toList();
    }

    private List<UnifiedActivityItemDto> fetchActivities(
            Long userId,
            LocalDateTime from,
            LocalDateTime to,
            ActivityCategory category,
            String filterEventId
    ) {
        List<UnifiedActivityItemDto> results = new ArrayList<>();

        // 1. Webhooks
        if (category == null || category == ActivityCategory.WEBHOOK_DELIVERY) {
            List<WebhookConfig> userEndpoints = webhookConfigRepository.findByOwnerUserId(userId);
            if (!userEndpoints.isEmpty()) {
                List<Long> epIds = userEndpoints.stream().map(WebhookConfig::getId).toList();
                Map<Long, String> epNames = userEndpoints.stream().collect(Collectors.toMap(WebhookConfig::getId, WebhookConfig::getName));
                List<WebhookDelivery> deliveries = webhookDeliveryRepository.findByEndpointIdInAndCreatedAtBetween(epIds, from, to);
                for (WebhookDelivery d : deliveries) {
                    if (filterEventId != null && !filterEventId.isBlank() && !filterEventId.equals(d.getEventId())) {
                        continue;
                    }
                    results.add(mapWebhookDelivery(d, epNames));
                }
            }
        }

        // 2. Workflows
        if (category == null || category == ActivityCategory.WORKFLOW_EXECUTION) {
            List<AutomationRule> userRules = automationRuleRepository.findByOwnerUserIdOrderByPriorityAscIdAsc(userId);
            if (!userRules.isEmpty()) {
                List<Long> ruleIds = userRules.stream().map(AutomationRule::getId).toList();
                Map<Long, String> ruleNames = userRules.stream().collect(Collectors.toMap(AutomationRule::getId, AutomationRule::getName));
                List<AutomationExecution> execs = automationExecutionRepository.findByRuleIdInAndCreatedAtBetween(ruleIds, from, to);
                for (AutomationExecution e : execs) {
                    if (filterEventId != null && !filterEventId.isBlank() && !filterEventId.equals(e.getEventId())) {
                        continue;
                    }
                    results.add(mapWorkflowExecution(e, ruleNames));
                }
            }
        }

        // 3. Event Bus
        if (category == null || category == ActivityCategory.EVENT_BUS) {
            List<OutboxEvent> events = outboxEventRepository.findByUserIdAndCreatedAtBetween(userId, from, to);
            for (OutboxEvent ev : events) {
                if (filterEventId != null && !filterEventId.isBlank() && !filterEventId.equals(ev.getEventId())) {
                    continue;
                }
                results.add(mapOutboxEvent(ev));
            }
        }

        // 4. Provider Activities
        if (category == null || category == ActivityCategory.PROVIDER_ACTIVITY) {
            if (filterEventId == null || filterEventId.isBlank()) {
                List<IntegrationInstance> instances = instanceRepository.findByUserId(userId);
                if (!instances.isEmpty()) {
                    List<Long> instIds = instances.stream().map(IntegrationInstance::getId).toList();
                    Map<Long, String> instNames = instances.stream().collect(Collectors.toMap(IntegrationInstance::getId, IntegrationInstance::getName));
                    List<IntegrationActivityLog> logs = activityLogRepository.findByInstanceIdInAndCreatedAtBetween(instIds, from, to);
                    for (IntegrationActivityLog a : logs) {
                        results.add(mapActivityLog(a, instNames));
                    }
                }
            }
        }

        return results;
    }

    private UnifiedActivityItemDto mapWebhookDelivery(WebhookDelivery d, Map<Long, String> epNames) {
        Long duration = d.getCompletedAt() != null ? Duration.between(d.getCreatedAt(), d.getCompletedAt()).toMillis() : null;
        ActivityOutcome outcome = switch (d.getStatus()) {
            case SUCCEEDED -> ActivityOutcome.SUCCESS;
            case FAILED, DEAD_LETTERED -> ActivityOutcome.FAILURE;
            case PENDING, DELIVERING, RETRY_SCHEDULED -> ActivityOutcome.PENDING;
            case CANCELLED -> ActivityOutcome.UNKNOWN;
        };
        String epName = epNames.getOrDefault(d.getEndpointId(), "Endpoint #" + d.getEndpointId());
        String summary = IntegrationLogSanitizer.sanitize("Delivery to " + epName + " (" + d.getStatus() + ")");

        return UnifiedActivityItemDto.builder()
                .activityId("wh_del_" + d.getDeliveryId())
                .category(ActivityCategory.WEBHOOK_DELIVERY)
                .eventType(d.getEventType())
                .identifier(d.getDeliveryId())
                .resourceName(epName)
                .outcome(outcome)
                .status(d.getStatus().name())
                .occurredAt(d.getCreatedAt())
                .completedAt(d.getCompletedAt())
                .durationMs(duration)
                .attemptCount(d.getAttemptCount())
                .summary(summary)
                .eventId(d.getEventId())
                .build();
    }

    private UnifiedActivityItemDto mapWorkflowExecution(AutomationExecution e, Map<Long, String> ruleNames) {
        Long duration = (e.getStartedAt() != null && e.getCompletedAt() != null) ?
                Duration.between(e.getStartedAt(), e.getCompletedAt()).toMillis() : null;
        ActivityOutcome outcome = switch (e.getStatus()) {
            case SUCCESS -> ActivityOutcome.SUCCESS;
            case FAILED -> ActivityOutcome.FAILURE;
            case PENDING, RUNNING, RETRYING -> ActivityOutcome.PENDING;
            case SKIPPED, CANCELLED, BLOCKED -> ActivityOutcome.UNKNOWN;
            default -> ActivityOutcome.UNKNOWN;
        };
        String ruleName = ruleNames.getOrDefault(e.getRuleId(), "Rule #" + e.getRuleId());
        String summary = IntegrationLogSanitizer.sanitize("Workflow '" + ruleName + "' executed " + e.getActionType());

        return UnifiedActivityItemDto.builder()
                .activityId("wf_exec_" + e.getId())
                .category(ActivityCategory.WORKFLOW_EXECUTION)
                .eventType(e.getActionType() != null ? e.getActionType().name() : "ACTION")
                .identifier("rule-" + e.getRuleId() + "-exec-" + e.getId())
                .resourceName(ruleName)
                .outcome(outcome)
                .status(e.getStatus().name())
                .occurredAt(e.getCreatedAt())
                .completedAt(e.getCompletedAt())
                .durationMs(duration)
                .attemptCount(e.getAttemptCount())
                .summary(summary)
                .eventId(e.getEventId())
                .build();
    }

    private UnifiedActivityItemDto mapOutboxEvent(OutboxEvent ev) {
        Long delay = ev.getProcessedAt() != null ? Duration.between(ev.getOccurredAt(), ev.getProcessedAt()).toMillis() : null;
        ActivityOutcome outcome = switch (ev.getStatus()) {
            case PROCESSED -> ActivityOutcome.SUCCESS;
            case FAILED, DEAD_LETTER -> ActivityOutcome.FAILURE;
            case PENDING, PROCESSING -> ActivityOutcome.PENDING;
        };
        String summary = IntegrationLogSanitizer.sanitize("Event " + ev.getEventType() + " (" + ev.getStatus() + ")");

        return UnifiedActivityItemDto.builder()
                .activityId("eb_evt_" + ev.getEventId())
                .category(ActivityCategory.EVENT_BUS)
                .eventType(ev.getEventType() != null ? ev.getEventType().name() : "EVENT")
                .identifier(ev.getEventId())
                .resourceName(ev.getAggregateType() + " #" + ev.getAggregateId())
                .outcome(outcome)
                .status(ev.getStatus().name())
                .occurredAt(ev.getOccurredAt())
                .completedAt(ev.getProcessedAt())
                .durationMs(delay)
                .attemptCount(ev.getAttemptCount())
                .summary(summary)
                .eventId(ev.getEventId())
                .build();
    }

    private UnifiedActivityItemDto mapActivityLog(IntegrationActivityLog a, Map<Long, String> instNames) {
        String instName = instNames.getOrDefault(a.getInstanceId(), "Instance #" + a.getInstanceId());
        String summary = IntegrationLogSanitizer.sanitize("Provider " + a.getProviderId() + ": " + (a.getDetails() != null ? a.getDetails() : a.getEventType().name()));

        return UnifiedActivityItemDto.builder()
                .activityId("prov_act_" + a.getId())
                .category(ActivityCategory.PROVIDER_ACTIVITY)
                .eventType(a.getEventType() != null ? a.getEventType().name() : "ACTIVITY")
                .identifier("inst-" + a.getInstanceId() + "-act-" + a.getId())
                .resourceName(instName)
                .outcome(ActivityOutcome.SUCCESS)
                .status(a.getNewStatus() != null ? a.getNewStatus().name() : "LOGGED")
                .occurredAt(a.getCreatedAt())
                .completedAt(null)
                .durationMs(null)
                .attemptCount(1)
                .summary(summary)
                .eventId(null)
                .build();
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
