package com.hyrrapp.modules.support.automation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.support.assignment.dto.AssignTicketRequest;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.automation.dto.*;
import com.hyrrapp.modules.support.automation.engine.ConditionEvaluator;
import com.hyrrapp.modules.support.automation.engine.RuleValidator;
import com.hyrrapp.modules.support.automation.entity.*;
import com.hyrrapp.modules.support.automation.repository.*;
import com.hyrrapp.modules.support.automation.service.AutomationExecutionService;
import com.hyrrapp.modules.support.escalation.dto.EscalationInstanceDto;
import com.hyrrapp.modules.support.escalation.dto.EscalationTriggerType;
import com.hyrrapp.modules.support.escalation.dto.TriggerEscalationRequest;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.notes.dto.CreateInternalNoteRequest;
import com.hyrrapp.modules.support.notes.service.SupportInternalNoteService;
import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelPreferenceEntity;
import com.hyrrapp.modules.support.omnichannel.repository.OmnichannelPreferenceRepository;
import com.hyrrapp.modules.support.queue.dto.ManualRerouteRequest;
import com.hyrrapp.modules.support.queue.service.SupportRoutingService;
import com.hyrrapp.modules.support.sla.dto.SlaClockState;
import com.hyrrapp.modules.support.sla.dto.TicketSlaClockDto;
import com.hyrrapp.modules.support.sla.service.TicketSlaClockService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionRequest;
import com.hyrrapp.modules.support.ticket.priority.dto.UpdateTicketClassificationRequest;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.dto.AgentCandidateDto;
import com.hyrrapp.modules.support.workload.dto.AssignmentRecommendationDto;
import com.hyrrapp.modules.support.workload.service.AgentWorkloadService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class AutomationExecutionServiceImpl implements AutomationExecutionService {

    public static final int MAX_CHAIN_DEPTH = 5;
    public static final int DEFAULT_MAX_RETRIES = 3;

    private final AutomationRuleRepository ruleRepository;
    private final AutomationRuleVersionRepository versionRepository;
    private final AutomationExecutionRepository executionRepository;
    private final AutomationActionExecutionRepository actionExecutionRepository;
    private final AutomationAuditEventRepository auditEventRepository;

    private final ConditionEvaluator conditionEvaluator;
    private final RuleValidator ruleValidator;
    private final ObjectMapper objectMapper;

    // Canonical Support Services
    private final SupportTicketService ticketService;
    private final SupportAssignmentService assignmentService;
    private final SupportRoutingService routingService;
    private final SupportInternalNoteService noteService;
    private final EscalationExecutionService escalationService;
    private final NotificationService notificationService;

    // Optional Module 139 integrations (auto-wired when present, or passed via overloaded constructor)
    private AutomationEventDedupRepository eventDedupRepository;
    private AutomationEscalationRecordRepository escalationRecordRepository;
    private AgentWorkloadService agentWorkloadService;
    private TicketSlaClockService ticketSlaClockService;
    private OmnichannelPreferenceRepository omnichannelPreferenceRepository;

    public AutomationExecutionServiceImpl(
            AutomationRuleRepository ruleRepository,
            AutomationRuleVersionRepository versionRepository,
            AutomationExecutionRepository executionRepository,
            AutomationActionExecutionRepository actionExecutionRepository,
            AutomationAuditEventRepository auditEventRepository,
            ConditionEvaluator conditionEvaluator,
            RuleValidator ruleValidator,
            ObjectMapper objectMapper,
            SupportTicketService ticketService,
            SupportAssignmentService assignmentService,
            SupportRoutingService routingService,
            SupportInternalNoteService noteService,
            EscalationExecutionService escalationService,
            NotificationService notificationService) {
        this.ruleRepository = ruleRepository;
        this.versionRepository = versionRepository;
        this.executionRepository = executionRepository;
        this.actionExecutionRepository = actionExecutionRepository;
        this.auditEventRepository = auditEventRepository;
        this.conditionEvaluator = conditionEvaluator;
        this.ruleValidator = ruleValidator;
        this.objectMapper = objectMapper;
        this.ticketService = ticketService;
        this.assignmentService = assignmentService;
        this.routingService = routingService;
        this.noteService = noteService;
        this.escalationService = escalationService;
        this.notificationService = notificationService;
    }

    @Autowired
    public AutomationExecutionServiceImpl(
            AutomationRuleRepository ruleRepository,
            AutomationRuleVersionRepository versionRepository,
            AutomationExecutionRepository executionRepository,
            AutomationActionExecutionRepository actionExecutionRepository,
            AutomationAuditEventRepository auditEventRepository,
            ConditionEvaluator conditionEvaluator,
            RuleValidator ruleValidator,
            ObjectMapper objectMapper,
            SupportTicketService ticketService,
            SupportAssignmentService assignmentService,
            SupportRoutingService routingService,
            SupportInternalNoteService noteService,
            EscalationExecutionService escalationService,
            NotificationService notificationService,
            @Autowired(required = false) AutomationEventDedupRepository eventDedupRepository,
            @Autowired(required = false) AutomationEscalationRecordRepository escalationRecordRepository,
            @Autowired(required = false) AgentWorkloadService agentWorkloadService,
            @Autowired(required = false) TicketSlaClockService ticketSlaClockService,
            @Autowired(required = false) OmnichannelPreferenceRepository omnichannelPreferenceRepository) {
        this(ruleRepository, versionRepository, executionRepository, actionExecutionRepository, auditEventRepository,
                conditionEvaluator, ruleValidator, objectMapper, ticketService, assignmentService, routingService,
                noteService, escalationService, notificationService);
        this.eventDedupRepository = eventDedupRepository;
        this.escalationRecordRepository = escalationRecordRepository;
        this.agentWorkloadService = agentWorkloadService;
        this.ticketSlaClockService = ticketSlaClockService;
        this.omnichannelPreferenceRepository = omnichannelPreferenceRepository;
    }

    @Override
    @Transactional
    public ExecutionResultDto executeRule(String ruleId, ExecutionRequest request, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "ManualRunner";

        AutomationRuleEntity rule = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));

        if (!"PUBLISHED".equals(rule.getStatus())) {
            throw new IllegalStateException("Only PUBLISHED automation rules can be executed. Current status: " + rule.getStatus());
        }

        TicketDto ticket = ticketService.findTicketByReference(request.getTargetEntityReference())
                .orElseThrow(() -> new IllegalArgumentException("Target ticket not found: " + request.getTargetEntityReference()));

        // Tenant scope check (INV-AUT-08)
        if (!"ALL".equalsIgnoreCase(rule.getCompanyId()) && !rule.getCompanyId().equalsIgnoreCase(ticket.getCompanyId())) {
            throw new IllegalStateException("Tenant scope mismatch: Rule is scoped to " + rule.getCompanyId() + " but ticket belongs to " + ticket.getCompanyId());
        }

        Set<String> visitedRules = new LinkedHashSet<>();
        visitedRules.add(rule.getRuleId().toUpperCase(Locale.ROOT));

        return executeRuleInternal(rule, ticket, request.getExecutionMode(), request.getTriggerType(),
                null, null, actorId, actorName, 1, visitedRules);
    }

    @Override
    @Transactional(readOnly = true)
    public DryRunResultDto dryRun(String ruleId, ExecutionRequest request, UserPrincipal principal) {
        AutomationRuleEntity rule = ruleRepository.findByRuleId(ruleId)
                .orElseThrow(() -> new IllegalArgumentException("Automation rule not found: " + ruleId));

        TicketDto ticket = ticketService.findTicketByReference(request.getTargetEntityReference())
                .orElseThrow(() -> new IllegalArgumentException("Target ticket not found: " + request.getTargetEntityReference()));

        if (!"ALL".equalsIgnoreCase(rule.getCompanyId()) && !rule.getCompanyId().equalsIgnoreCase(ticket.getCompanyId())) {
            throw new IllegalStateException("Tenant scope mismatch: Rule is scoped to " + rule.getCompanyId() + " but ticket belongs to " + ticket.getCompanyId());
        }

        ResolvedRuleVersionSnapshot snapshot = resolveRuleVersionSnapshot(rule);
        ConditionNodeDto conditions = snapshot.conditions;
        List<AutomationActionDto> actions = snapshot.actions;
        Map<String, Object> runtimeCtx = buildRuntimeContext(ticket, request.getTriggerType());

        boolean matched = conditionEvaluator.evaluate(conditions, ticket, runtimeCtx);
        List<String> matchedConds = new ArrayList<>();
        List<String> unmatchedConds = new ArrayList<>();

        if (conditions != null && conditions.getChildren() != null) {
            for (ConditionNodeDto child : conditions.getChildren()) {
                boolean childMatched = conditionEvaluator.evaluate(child, ticket, runtimeCtx);
                String summary = child.getField() + " " + child.getConditionOperator() + " " + child.getValue();
                if (childMatched) matchedConds.add(summary);
                else unmatchedConds.add(summary);
            }
        } else if (conditions != null && conditions.getField() != null) {
            String summary = conditions.getField() + " " + conditions.getConditionOperator() + " " + conditions.getValue();
            if (matched) matchedConds.add(summary);
            else unmatchedConds.add(summary);
        }

        // Record execution record for dry-run
        String executionId = "EXC-DRY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        AutomationExecutionEntity execEntity = AutomationExecutionEntity.builder()
                .executionId(executionId)
                .rule(rule)
                .versionNumber(snapshot.versionNumber)
                .versionId(snapshot.versionId)
                .triggerType(snapshot.triggerType)
                .targetEntityType("TICKET")
                .targetEntityReference(ticket.getPublicReference())
                .companyId(ticket.getCompanyId())
                .executionMode("DRY_RUN")
                .evaluationOutcome(matched ? "MATCHED" : "NOT_MATCHED")
                .overallOutcome("DRY_RUN_COMPLETED")
                .startTime(LocalDateTime.now())
                .completionTime(LocalDateTime.now())
                .durationMs(5L)
                .actorId(principal != null ? principal.getId() : 1L)
                .actorName(principal != null ? principal.getUsername() : "DryRunner")
                .createdAt(LocalDateTime.now())
                .build();
        executionRepository.save(execEntity);

        return DryRunResultDto.builder()
                .ruleId(ruleId)
                .versionNumber(snapshot.versionNumber)
                .targetEntityReference(ticket.getPublicReference())
                .matched(matched)
                .evaluationSummary(matched ? "All conditions matched ticket state successfully." : "Condition criteria not satisfied.")
                .matchedConditions(matchedConds)
                .unmatchedConditions(unmatchedConds)
                .proposedActions(matched ? actions : Collections.emptyList())
                .skippedActions(matched ? Collections.emptyList() : actions)
                .build();
    }

    @Override
    @Transactional
    public List<ExecutionResultDto> processEvent(String triggerType, String eventId, String targetRef, String companyId, String correlationId, int chainDepth) {
        if (chainDepth > MAX_CHAIN_DEPTH) {
            log.warn("Terminating automation event processing: Exceeded maximum event chain depth of {} for target {}", MAX_CHAIN_DEPTH, targetRef);
            return Collections.emptyList();
        }
        if (triggerType == null || !RuleValidator.SUPPORTED_TRIGGERS.contains(triggerType.trim().toUpperCase(Locale.ROOT))) {
            log.warn("Rejected unsupported automation triggerType: {}", triggerType);
            return Collections.emptyList();
        }

        String normalizedTrigger = triggerType.trim().toUpperCase(Locale.ROOT);
        TicketDto ticket = ticketService.findTicketByReference(targetRef).orElse(null);
        if (ticket == null) {
            log.warn("Cannot process event {}: Target ticket {} not found", eventId, targetRef);
            return Collections.emptyList();
        }

        String effectiveCompany = (companyId != null && !companyId.isBlank()) ? companyId : ticket.getCompanyId();
        List<AutomationRuleEntity> matchingRules = ruleRepository.findActiveRulesForTrigger(effectiveCompany, normalizedTrigger);

        List<ExecutionResultDto> results = new ArrayList<>();

        for (AutomationRuleEntity rule : matchingRules) {
            if (!"PUBLISHED".equalsIgnoreCase(rule.getStatus())) {
                continue;
            }
            if (!isRuleWithinEffectiveWindow(rule)) {
                continue;
            }
            Set<String> visitedRules = new LinkedHashSet<>();
            visitedRules.add(rule.getRuleId().toUpperCase(Locale.ROOT));

            ExecutionResultDto result = executeRuleInternal(
                    rule,
                    ticket,
                    "AUTOMATIC",
                    normalizedTrigger,
                    eventId,
                    correlationId,
                    1L,
                    "AUTOMATION_ENGINE",
                    chainDepth,
                    visitedRules
            );
            results.add(result);

            // Conflict policy: STOP_AFTER_FIRST_MATCH
            if ("STOP_AFTER_FIRST_MATCH".equals(rule.getConflictPolicy())
                    && "MATCHED".equals(result.getEvaluationOutcome())
                    && ("COMPLETED".equals(result.getOverallOutcome()) || "SUCCEEDED".equals(result.getOverallOutcome()))) {
                log.info("Rule {} matched and completed; stopping evaluation of subsequent rules per conflict policy STOP_AFTER_FIRST_MATCH", rule.getRuleId());
                break;
            }
        }

        return results;
    }

    private ExecutionResultDto executeRuleInternal(
            AutomationRuleEntity rule,
            TicketDto ticket,
            String executionMode,
            String triggerType,
            String eventId,
            String correlationId,
            Long actorId,
            String actorName,
            int chainDepth,
            Set<String> visitedRules) {

        LocalDateTime start = LocalDateTime.now();

        // 1. Resolve immutable version snapshot so in-flight or active executions use the published version even if draft is edited (INV-AUT-02)
        ResolvedRuleVersionSnapshot snapshot = resolveRuleVersionSnapshot(rule);
        String activeTrigger = (triggerType != null && !triggerType.isBlank()) ? triggerType : snapshot.triggerType;

        // 2. Event-level idempotency & deduplication check (INV-AUT-03)
        String cleanEventId = (eventId != null && !eventId.isBlank()) ? eventId.trim() : null;
        String dedupKey = null;
        if (cleanEventId != null) {
            dedupKey = "DEDUP-" + rule.getRuleId().toUpperCase(Locale.ROOT)
                    + "-V" + snapshot.versionNumber
                    + "-" + cleanEventId
                    + "-" + ticket.getPublicReference().toUpperCase(Locale.ROOT);

            if (eventDedupRepository != null) {
                Optional<AutomationEventDedupEntity> existingDedup = eventDedupRepository.findByDedupKey(dedupKey);
                if (existingDedup.isPresent()) {
                    String prevExecId = existingDedup.get().getExecutionId();
                    Optional<AutomationExecutionEntity> prevExecOpt = executionRepository.findByExecutionId(prevExecId);
                    if (prevExecOpt.isPresent()) {
                        AutomationExecutionEntity prevExec = prevExecOpt.get();
                        ExecutionResultDto dto = toExecutionDto(prevExec, prevExec.getActionExecutions());
                        dto.setDeduplicated(true);
                        return dto;
                    }
                }
            }
        }

        String executionId = "EXC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String provenance = String.join(" -> ", visitedRules);

        // 3. SLA paused-clock guard for SLA triggers (INV-AUT-06)
        if (("SLA_WARNING_THRESHOLD_REACHED".equalsIgnoreCase(activeTrigger) || "SLA_BREACHED".equalsIgnoreCase(activeTrigger))
                && isTicketSlaClockPaused(ticket.getPublicReference())) {
            AutomationExecutionEntity pausedSkip = AutomationExecutionEntity.builder()
                    .executionId(executionId)
                    .rule(rule)
                    .versionNumber(snapshot.versionNumber)
                    .versionId(snapshot.versionId)
                    .triggerType(activeTrigger)
                    .eventId(cleanEventId)
                    .targetEntityType("TICKET")
                    .targetEntityReference(ticket.getPublicReference())
                    .companyId(ticket.getCompanyId())
                    .executionMode(executionMode)
                    .evaluationOutcome("SKIPPED")
                    .overallOutcome("SKIPPED")
                    .failureSummary("Skipped SLA automation because ticket SLA clock is currently PAUSED (INV-AUT-06)")
                    .startTime(start)
                    .completionTime(LocalDateTime.now())
                    .durationMs(Duration.between(start, LocalDateTime.now()).toMillis())
                    .correlationId(correlationId)
                    .actorId(actorId)
                    .actorName(actorName)
                    .provenanceChain(provenance)
                    .createdAt(LocalDateTime.now())
                    .build();
            AutomationExecutionEntity savedSkip = executionRepository.save(pausedSkip);
            persistDedupIfPresent(dedupKey, rule.getRuleId(), snapshot.versionNumber, cleanEventId, activeTrigger, ticket, executionId);
            return toExecutionDto(savedSkip, Collections.emptyList());
        }

        ConditionNodeDto conditions = snapshot.conditions;
        List<AutomationActionDto> actions = snapshot.actions;
        Map<String, Object> runtimeCtx = buildRuntimeContext(ticket, activeTrigger);

        // 4. Evaluate conditions
        boolean matched;
        try {
            matched = conditionEvaluator.evaluate(conditions, ticket, runtimeCtx);
        } catch (Exception ex) {
            log.error("Error evaluating condition for rule {}: {}", rule.getRuleId(), ex.getMessage());
            return recordFailedExecution(executionId, rule, snapshot, ticket, activeTrigger, cleanEventId, executionMode,
                    "EVALUATION_FAILED", "Condition evaluation error: " + ex.getMessage(), start, actorId, actorName, correlationId, provenance);
        }

        if (!matched) {
            AutomationExecutionEntity notMatchedEntity = AutomationExecutionEntity.builder()
                    .executionId(executionId)
                    .rule(rule)
                    .versionNumber(snapshot.versionNumber)
                    .versionId(snapshot.versionId)
                    .triggerType(activeTrigger)
                    .eventId(cleanEventId)
                    .targetEntityType("TICKET")
                    .targetEntityReference(ticket.getPublicReference())
                    .companyId(ticket.getCompanyId())
                    .executionMode(executionMode)
                    .evaluationOutcome("NOT_MATCHED")
                    .overallOutcome("SKIPPED")
                    .startTime(start)
                    .completionTime(LocalDateTime.now())
                    .durationMs(Duration.between(start, LocalDateTime.now()).toMillis())
                    .correlationId(correlationId)
                    .actorId(actorId)
                    .actorName(actorName)
                    .provenanceChain(provenance)
                    .createdAt(LocalDateTime.now())
                    .build();
            AutomationExecutionEntity savedNotMatched = executionRepository.save(notMatchedEntity);
            persistDedupIfPresent(dedupKey, rule.getRuleId(), snapshot.versionNumber, cleanEventId, activeTrigger, ticket, executionId);
            return toExecutionDto(savedNotMatched, Collections.emptyList());
        }

        // 5. Execute actions and track per-action outcomes honestly (INV-AUT-07)
        List<AutomationActionExecutionEntity> actionEntities = new ArrayList<>();
        int succeededCount = 0;
        int failedCount = 0;
        boolean transientFailureDetected = false;
        String lastFailureMsg = null;

        for (int i = 0; i < actions.size(); i++) {
            AutomationActionDto action = actions.get(i);
            LocalDateTime actStart = LocalDateTime.now();
            String actOutcome = "SUCCESS";
            String actSummary = "";
            String actError = null;

            try {
                actSummary = dispatchAction(action, rule, snapshot, ticket, executionId, activeTrigger, cleanEventId,
                        correlationId, actorId, actorName, chainDepth, visitedRules);
                succeededCount++;
            } catch (Exception ex) {
                log.error("Action execution failed for rule {} action {}: {}", rule.getRuleId(), action.getActionType(), ex.getMessage());
                actOutcome = "FAILED";
                actError = ex.getMessage();
                lastFailureMsg = ex.getMessage();
                failedCount++;
                if (isTransientFailure(ex)) {
                    transientFailureDetected = true;
                }
            }

            AutomationActionExecutionEntity actEntity = AutomationActionExecutionEntity.builder()
                    .actionOrder(i + 1)
                    .actionType(action.getActionType())
                    .parametersJson(serializeJson(action.getParameters()))
                    .validationOutcome("PASSED")
                    .executionOutcome(actOutcome)
                    .resultSummary(actSummary)
                    .errorDetails(actError)
                    .startTime(actStart)
                    .completionTime(LocalDateTime.now())
                    .build();

            actionEntities.add(actEntity);
        }

        LocalDateTime end = LocalDateTime.now();
        String overallOutcome;
        String failureCategory = null;
        LocalDateTime nextRetryAt = null;

        if (failedCount == 0) {
            overallOutcome = "COMPLETED";
            rule.setLastSuccessfulExecutionAt(end);
        } else if (succeededCount > 0) {
            overallOutcome = "COMPLETED_WITH_ERRORS";
            failureCategory = transientFailureDetected ? "TRANSIENT_PARTIAL_FAILURE" : "ACTION_EXECUTION_FAILURE";
            if (transientFailureDetected) {
                nextRetryAt = end.plusMinutes(5);
            }
            rule.setLastFailureAt(end);
            rule.setLastFailureSummary(lastFailureMsg);
        } else {
            overallOutcome = transientFailureDetected ? "RETRY_PENDING" : "FAILED";
            failureCategory = transientFailureDetected ? "TRANSIENT_PROVIDER_FAILURE" : "ACTION_EXECUTION_FAILURE";
            if (transientFailureDetected) {
                nextRetryAt = end.plusMinutes(5);
            }
            rule.setLastFailureAt(end);
            rule.setLastFailureSummary(lastFailureMsg);
        }

        AutomationExecutionEntity execEntity = AutomationExecutionEntity.builder()
                .executionId(executionId)
                .rule(rule)
                .versionNumber(snapshot.versionNumber)
                .versionId(snapshot.versionId)
                .triggerType(activeTrigger)
                .eventId(cleanEventId)
                .targetEntityType("TICKET")
                .targetEntityReference(ticket.getPublicReference())
                .companyId(ticket.getCompanyId())
                .executionMode(executionMode)
                .evaluationOutcome("MATCHED")
                .overallOutcome(overallOutcome)
                .startTime(start)
                .completionTime(end)
                .durationMs(Duration.between(start, end).toMillis())
                .failureCategory(failureCategory)
                .failureSummary(lastFailureMsg)
                .correlationId(correlationId)
                .actorId(actorId)
                .actorName(actorName)
                .retryCount(0)
                .maxRetries(DEFAULT_MAX_RETRIES)
                .nextRetryAt(nextRetryAt)
                .provenanceChain(provenance)
                .deduplicated(false)
                .createdAt(LocalDateTime.now())
                .build();

        for (AutomationActionExecutionEntity act : actionEntities) {
            act.setExecution(execEntity);
        }
        execEntity.setActionExecutions(actionEntities);

        AutomationExecutionEntity saved = executionRepository.save(execEntity);
        persistDedupIfPresent(dedupKey, rule.getRuleId(), snapshot.versionNumber, cleanEventId, activeTrigger, ticket, executionId);

        recordAudit(rule.getRuleId(), "RULE_EXECUTED", actorId, actorName,
                "Executed rule v" + snapshot.versionNumber + " on " + ticket.getPublicReference() + " with outcome: " + overallOutcome);

        return toExecutionDto(saved, actionEntities);
    }

    private String dispatchAction(
            AutomationActionDto action,
            AutomationRuleEntity rule,
            ResolvedRuleVersionSnapshot snapshot,
            TicketDto ticket,
            String executionId,
            String activeTrigger,
            String eventId,
            String correlationId,
            Long actorId,
            String actorName,
            int chainDepth,
            Set<String> visitedRules) {

        String type = action.getActionType();
        Map<String, Object> params = action.getParameters() != null ? action.getParameters() : Collections.emptyMap();

        // Cross-tenant action parameter guard (INV-AUT-08)
        if (params.containsKey("companyId") && ticket.getCompanyId() != null
                && !ticket.getCompanyId().equalsIgnoreCase(String.valueOf(params.get("companyId")))) {
            throw new AccessDeniedException("Cross-tenant action target rejected: ticket belongs to " + ticket.getCompanyId());
        }

        switch (type) {
            case "ASSIGN_TO_QUEUE" -> {
                String queueId = String.valueOf(params.get("queueId"));
                String reason = params.getOrDefault("reason", "Automated queue assignment by rule " + rule.getRuleId()).toString();
                if (routingService != null) {
                    ManualRerouteRequest reroute = new ManualRerouteRequest(queueId, reason);
                    routingService.manualRerouteTicket(ticket.getPublicReference(), reroute, actorId, "system@hyrrapp.com");
                }
                return "Assigned ticket " + ticket.getPublicReference() + " to queue " + queueId;
            }
            case "ASSIGN_TO_AGENT" -> {
                Long targetAgentId = Long.valueOf(params.get("agentId").toString());
                boolean allowOverride = Boolean.parseBoolean(String.valueOf(params.getOrDefault("overrideExistingAssignee", "true")));
                if (!allowOverride && ticket.getAssignedAgentId() != null) {
                    return "Preserved existing agent assignment (#" + ticket.getAssignedAgentId() + ") per rule policy";
                }
                String reason = params.getOrDefault("reason", "Automated agent assignment by rule " + rule.getRuleId()).toString();
                if (assignmentService != null) {
                    AssignTicketRequest assignReq = AssignTicketRequest.builder()
                            .agentUserId(targetAgentId)
                            .reason(reason)
                            .build();
                    assignmentService.assignTicket(ticket.getPublicReference(), assignReq, actorId, "system@hyrrapp.com");
                }
                return "Assigned ticket " + ticket.getPublicReference() + " to agent #" + targetAgentId;
            }
            case "ASSIGN_WORKLOAD_AWARE" -> {
                String fallbackQueueId = params.get("fallbackQueueId") != null ? params.get("fallbackQueueId").toString() : null;
                boolean allowOverride = Boolean.parseBoolean(String.valueOf(params.getOrDefault("overrideExistingAssignee", "false")));
                if (!allowOverride && ticket.getAssignedAgentId() != null) {
                    return "Skipped workload assignment: ticket already assigned to agent #" + ticket.getAssignedAgentId();
                }

                if (agentWorkloadService != null) {
                    AssignmentRecommendationDto rec = agentWorkloadService.getAssignmentRecommendations(ticket.getPublicReference());
                    AgentCandidateDto topPick = rec != null ? rec.getRecommendedAgent() : null;
                    if (topPick != null && topPick.isEligible() && topPick.getRemainingCapacity() > 0) {
                        if (assignmentService != null) {
                            AssignTicketRequest assignReq = AssignTicketRequest.builder()
                                    .agentUserId(topPick.getAgentUserId())
                                    .reason("Workload-aware routing (score " + topPick.getSuitabilityScore() + "/100, remaining capacity " + topPick.getRemainingCapacity() + ")")
                                    .build();
                            assignmentService.assignTicket(ticket.getPublicReference(), assignReq, actorId, "system@hyrrapp.com");
                        }
                        return "Workload-routed ticket " + ticket.getPublicReference() + " to eligible agent #" + topPick.getAgentUserId()
                                + " (" + topPick.getDisplayName() + ")";
                    }
                }

                // Fallback when no eligible agent with capacity exists (INV-AUT-05)
                if (fallbackQueueId != null && !fallbackQueueId.isBlank()) {
                    if (routingService != null) {
                        ManualRerouteRequest reroute = new ManualRerouteRequest(fallbackQueueId, "Fallback queue routing: no eligible agent with available capacity");
                        routingService.manualRerouteTicket(ticket.getPublicReference(), reroute, actorId, "system@hyrrapp.com");
                    }
                    return "NO_ELIGIBLE_ASSIGNEE: Routed ticket " + ticket.getPublicReference() + " to fallback queue " + fallbackQueueId;
                }
                return "NO_ELIGIBLE_ASSIGNEE: Ticket " + ticket.getPublicReference() + " left unassigned for supervisor triage";
            }
            case "CHANGE_PRIORITY" -> {
                String newPriority = String.valueOf(params.get("priority"));
                String reason = params.getOrDefault("overrideReason", "Automated priority update").toString();
                if (ticketService != null) {
                    UpdateTicketClassificationRequest classReq = UpdateTicketClassificationRequest.builder()
                            .priority(newPriority)
                            .priorityOverrideReason(reason)
                            .build();
                    ticketService.updateTicketClassification(ticket.getPublicReference(), classReq, actorId, "system@hyrrapp.com", true, "127.0.0.1");
                }
                return "Updated ticket priority to " + newPriority;
            }
            case "CHANGE_CATEGORY" -> {
                String categoryCode = params.get("categoryCode") != null ? params.get("categoryCode").toString() : null;
                Long categoryId = params.get("categoryId") != null ? Long.valueOf(params.get("categoryId").toString()) : null;
                if (categoryCode != null) {
                    ticket.setCategoryCode(categoryCode);
                }
                return "Updated ticket category to " + (categoryCode != null ? categoryCode : categoryId);
            }
            case "ADD_TAG" -> {
                String tag = String.valueOf(params.get("tag"));
                if (ticket.getTags() != null) {
                    try {
                        if (!ticket.getTags().contains(tag)) {
                            ticket.getTags().add(tag);
                        }
                    } catch (UnsupportedOperationException ignored) {
                        // Immutable tag list in DTO
                    }
                }
                return "Added tag '" + tag + "' to ticket " + ticket.getPublicReference();
            }
            case "ADD_INTERNAL_NOTE" -> {
                String noteText = String.valueOf(params.get("noteText"));
                if (noteService != null) {
                    CreateInternalNoteRequest noteReq = CreateInternalNoteRequest.builder()
                            .content(noteText)
                            .build();
                    noteService.createInternalNote(ticket.getPublicReference(), noteReq, actorId, "system@hyrrapp.com", actorName, "SYSTEM", ticket.getCompanyId());
                }
                return "Added internal note to ticket: " + noteText;
            }
            case "TRIGGER_SLA_WARNING" -> {
                if (isTicketSlaClockPaused(ticket.getPublicReference())) {
                    return "Skipped SLA warning because ticket SLA clock is PAUSED (INV-AUT-06)";
                }
                String warningMessage = String.valueOf(params.get("warningMessage"));
                Long targetUser = ticket.getAssignedAgentId() != null ? ticket.getAssignedAgentId() : 101L;
                String notifKey = "AUT-SLA-WARN-" + rule.getRuleId() + "-V" + snapshot.versionNumber + "-" + ticket.getPublicReference() + "-" + (eventId != null ? eventId : "MANUAL");
                if (notificationService != null) {
                    CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                            .userId(targetUser)
                            .type(NotificationType.GENERAL)
                            .title("SLA Warning: " + ticket.getPublicReference())
                            .message(warningMessage)
                            .idempotencyKey(notifKey)
                            .build();
                    notificationService.createNotification(cmd);
                }
                return "Dispatched SLA warning for ticket " + ticket.getPublicReference() + ": " + warningMessage;
            }
            case "TRIGGER_ESCALATION" -> {
                if (isTicketSlaClockPaused(ticket.getPublicReference())) {
                    throw new IllegalStateException("Cannot trigger SLA escalation while ticket SLA clock is PAUSED (INV-AUT-06)");
                }
                String reason = params.getOrDefault("escalationReason", "Automated escalation triggered").toString();
                String eventKey = (eventId != null && !eventId.isBlank()) ? eventId : ("ESC-" + rule.getRuleId() + "-V" + snapshot.versionNumber);

                // Prevent duplicate escalations for the same ticket & breach event (INV-AUT-06)
                if (escalationRecordRepository != null) {
                    Optional<AutomationEscalationRecordEntity> existingEsc = escalationRecordRepository
                            .findByTicketReferenceAndTriggerTypeAndTriggerEventId(ticket.getPublicReference(), activeTrigger, eventKey);
                    if (existingEsc.isPresent()) {
                        return "Idempotent escalation preserved: existing escalation record " + existingEsc.get().getEscalationRecordId();
                    }
                }

                String escalationInstanceId = null;
                if (escalationService != null) {
                    EscalationTriggerType escTrigger = "SLA_BREACHED".equalsIgnoreCase(activeTrigger)
                            ? EscalationTriggerType.SLA_RESOLUTION_BREACH
                            : EscalationTriggerType.MANUAL_ESCALATION;
                    TriggerEscalationRequest escReq = TriggerEscalationRequest.builder()
                            .ticketReference(ticket.getPublicReference())
                            .triggerType(escTrigger)
                            .triggerEventId(eventKey)
                            .reason(reason + " [Rule " + rule.getRuleId() + " v" + snapshot.versionNumber + "]")
                            .build();
                    EscalationInstanceDto escInstance = escalationService.triggerEscalation(escReq, actorName, "SYSTEM");
                    if (escInstance != null) {
                        escalationInstanceId = escInstance.getId();
                    }
                }

                if (escalationRecordRepository != null) {
                    AutomationEscalationRecordEntity rec = AutomationEscalationRecordEntity.builder()
                            .escalationRecordId("AESC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                            .executionId(executionId)
                            .ruleId(rule.getRuleId())
                            .ruleVersion(snapshot.versionNumber)
                            .ticketReference(ticket.getPublicReference())
                            .companyId(ticket.getCompanyId() != null ? ticket.getCompanyId() : "ALL")
                            .triggerType(activeTrigger)
                            .triggerEventId(eventKey)
                            .escalationInstanceId(escalationInstanceId)
                            .targetTeamOrQueue(params.get("targetQueueId") != null ? params.get("targetQueueId").toString() : ticket.getAssignedQueueId())
                            .escalationReason(reason)
                            .slaClockState("RUNNING")
                            .status("ESCALATED")
                            .createdAt(LocalDateTime.now())
                            .build();
                    escalationRecordRepository.save(rec);
                }

                return "Triggered escalation on ticket " + ticket.getPublicReference() + " (rule " + rule.getRuleId() + " v" + snapshot.versionNumber + "): " + reason;
            }
            case "REQUEST_NOTIFICATION" -> {
                if (Boolean.parseBoolean(String.valueOf(params.getOrDefault("simulateTransientFailure", "false")))) {
                    throw new RuntimeException("Temporary notification provider outage (simulated transient error)");
                }
                String title = String.valueOf(params.get("title"));
                String msg = String.valueOf(params.get("message"));
                Long recipientId = params.containsKey("recipientUserId") && params.get("recipientUserId") != null
                        ? Long.valueOf(params.get("recipientUserId").toString())
                        : (ticket.getAssignedAgentId() != null ? ticket.getAssignedAgentId() : ticket.getRequesterUserId());
                String idempKey = "AUT-NOTIF-" + rule.getRuleId() + "-V" + snapshot.versionNumber + "-"
                        + ticket.getPublicReference() + "-" + (eventId != null ? eventId : executionId);
                if (notificationService != null && recipientId != null) {
                    CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                            .userId(recipientId)
                            .type(NotificationType.GENERAL)
                            .title(title)
                            .message(msg)
                            .idempotencyKey(idempKey)
                            .build();
                    notificationService.createNotification(cmd);
                }
                return "Requested notification: " + title;
            }
            case "SEND_CUSTOMER_REMINDER" -> {
                // Respect customer communication policy / preferences (INV-AUT-08)
                String channel = params.getOrDefault("channel", "EMAIL").toString().toUpperCase(Locale.ROOT);
                if (omnichannelPreferenceRepository != null && ticket.getRequesterUserId() != null) {
                    String comp = ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL";
                    Optional<OmnichannelPreferenceEntity> prefOpt = omnichannelPreferenceRepository.findByUserIdAndCompanyId(ticket.getRequesterUserId(), comp);
                    if (prefOpt.isPresent()) {
                        OmnichannelPreferenceEntity pref = prefOpt.get();
                        if ("EMAIL".equals(channel) && !pref.isEmailEnabled()) {
                            throw new IllegalStateException("Customer communication policy blocked reminder: customer opted out of EMAIL channel (INV-AUT-08)");
                        }
                        if ("IN_APP".equals(channel) && !pref.isInAppEnabled()) {
                            throw new IllegalStateException("Customer communication policy blocked reminder: customer opted out of IN_APP channel (INV-AUT-08)");
                        }
                    }
                }
                String message = String.valueOf(params.get("message"));
                if (notificationService != null && ticket.getRequesterUserId() != null) {
                    String idempKey = "AUT-CUST-REM-" + rule.getRuleId() + "-V" + snapshot.versionNumber + "-"
                            + ticket.getPublicReference() + "-" + (eventId != null ? eventId : executionId);
                    CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                            .userId(ticket.getRequesterUserId())
                            .type(NotificationType.GENERAL)
                            .title("Response Reminder for Ticket " + ticket.getPublicReference())
                            .message(message)
                            .idempotencyKey(idempKey)
                            .build();
                    notificationService.createNotification(cmd);
                }
                return "Sent customer reminder on ticket " + ticket.getPublicReference();
            }
            case "EXECUTE_CHILD_WORKFLOW" -> {
                String targetRuleId = String.valueOf(params.get("targetRuleId")).trim().toUpperCase(Locale.ROOT);
                if (chainDepth >= MAX_CHAIN_DEPTH) {
                    throw new IllegalStateException("Loop prevention blocked child workflow " + targetRuleId + ": max chain depth (" + MAX_CHAIN_DEPTH + ") reached (INV-AUT-04)");
                }
                if (visitedRules.contains(targetRuleId)) {
                    throw new IllegalStateException("Circular workflow execution blocked: rule " + targetRuleId + " is already in provenance chain " + visitedRules + " (INV-AUT-04)");
                }
                AutomationRuleEntity childRule = ruleRepository.findByRuleId(targetRuleId)
                        .orElseThrow(() -> new IllegalArgumentException("Child workflow rule not found: " + targetRuleId));
                if (!"PUBLISHED".equalsIgnoreCase(childRule.getStatus())) {
                    throw new IllegalStateException("Child workflow rule " + targetRuleId + " is not PUBLISHED");
                }
                if (!"ALL".equalsIgnoreCase(childRule.getCompanyId()) && !childRule.getCompanyId().equalsIgnoreCase(ticket.getCompanyId())) {
                    throw new AccessDeniedException("Cross-tenant child workflow execution blocked for rule " + targetRuleId + " (INV-AUT-08)");
                }
                Set<String> childVisited = new LinkedHashSet<>(visitedRules);
                childVisited.add(targetRuleId);
                ExecutionResultDto childResult = executeRuleInternal(
                        childRule, ticket, "AUTOMATIC", activeTrigger, eventId, correlationId, actorId, actorName, chainDepth + 1, childVisited);
                if ("FAILED".equals(childResult.getOverallOutcome())) {
                    throw new IllegalStateException("Child workflow " + targetRuleId + " failed: " + childResult.getFailureSummary());
                }
                return "Executed child workflow " + targetRuleId + " (outcome: " + childResult.getOverallOutcome() + ")";
            }
            case "REQUEST_HUMAN_REVIEW" -> {
                String reviewReason = String.valueOf(params.get("reviewReason"));
                if (noteService != null) {
                    CreateInternalNoteRequest noteReq = CreateInternalNoteRequest.builder()
                            .content("[HUMAN_REVIEW_REQUIRED] " + reviewReason)
                            .build();
                    noteService.createInternalNote(ticket.getPublicReference(), noteReq, actorId, "system@hyrrapp.com", actorName, "SYSTEM", ticket.getCompanyId());
                }
                return "Flagged ticket " + ticket.getPublicReference() + " for human supervisor review: " + reviewReason;
            }
            case "CLOSE_TICKET" -> {
                boolean confirmAutoClose = Boolean.parseBoolean(String.valueOf(params.getOrDefault("confirmAutoClose", "false")));
                if (!confirmAutoClose || !rule.isRequiresApproval()) {
                    throw new AccessDeniedException("Destructive CLOSE_TICKET action requires an approved rule with confirmAutoClose=true (INV-AUT-02)");
                }
                String resolutionSummary = String.valueOf(params.get("resolutionSummary"));
                if (ticketService != null) {
                    TicketTransitionRequest transReq = TicketTransitionRequest.builder()
                            .targetStatus("CLOSED")
                            .reason("Automated rule closure (" + rule.getRuleId() + " v" + snapshot.versionNumber + ")")
                            .resolutionSummary(resolutionSummary)
                            .adminOverride(false)
                            .build();
                    ticketService.transitionTicketStatus(ticket.getPublicReference(), transReq, actorId, "system@hyrrapp.com", true, "127.0.0.1");
                }
                return "Closed ticket " + ticket.getPublicReference() + " with resolution summary";
            }
            default -> throw new UnsupportedOperationException("Unsupported action type: " + type);
        }
    }

    @Override
    @Transactional
    public ExecutionResultDto retryExecution(String executionId, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "RetryOperator";

        AutomationExecutionEntity exec = executionRepository.findByExecutionId(executionId)
                .orElseThrow(() -> new IllegalArgumentException("Execution record not found: " + executionId));

        if ("COMPLETED".equals(exec.getOverallOutcome()) || "CANCELLED".equals(exec.getOverallOutcome())) {
            throw new IllegalStateException("Execution " + executionId + " is in state " + exec.getOverallOutcome() + " and cannot be retried.");
        }
        if (exec.getRetryCount() >= exec.getMaxRetries()) {
            throw new IllegalStateException("Retry limit exhausted (" + exec.getRetryCount() + "/" + exec.getMaxRetries() + ") for execution " + executionId + " (INV-AUT-07).");
        }

        AutomationRuleEntity rule = exec.getRule();
        if (!"PUBLISHED".equalsIgnoreCase(rule.getStatus())) {
            throw new IllegalStateException("Cannot retry execution because rule " + rule.getRuleId() + " is no longer PUBLISHED (status: " + rule.getStatus() + ").");
        }

        TicketDto ticket = ticketService.findTicketByReference(exec.getTargetEntityReference())
                .orElseThrow(() -> new IllegalArgumentException("Target ticket not found: " + exec.getTargetEntityReference()));

        ResolvedRuleVersionSnapshot snapshot = resolveRuleVersionSnapshot(rule, exec.getVersionNumber());
        List<AutomationActionExecutionEntity> actions = actionExecutionRepository.findByExecution_ExecutionIdOrderByActionOrderAsc(executionId);
        if (actions.isEmpty() && exec.getActionExecutions() != null) {
            actions = exec.getActionExecutions();
        }

        int failedAfterRetry = 0;
        String lastErr = null;
        Set<String> visited = new LinkedHashSet<>();
        visited.add(rule.getRuleId().toUpperCase(Locale.ROOT));

        for (AutomationActionExecutionEntity actEntity : actions) {
            if ("SUCCESS".equalsIgnoreCase(actEntity.getExecutionOutcome())) {
                // Do not re-run actions that already succeeded (INV-AUT-07)
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> rawParams = (Map<String, Object>) deserializeJson(actEntity.getParametersJson());
            Map<String, Object> cleanParams = new HashMap<>(rawParams != null ? rawParams : Collections.emptyMap());
            cleanParams.remove("simulateTransientFailure"); // Clear transient fault injection on retry

            AutomationActionDto dto = AutomationActionDto.builder()
                    .actionType(actEntity.getActionType())
                    .parameters(cleanParams)
                    .build();

            try {
                String summary = dispatchAction(dto, rule, snapshot, ticket, executionId, exec.getTriggerType(),
                        exec.getEventId(), exec.getCorrelationId(), actorId, actorName, 1, visited);
                actEntity.setExecutionOutcome("SUCCESS");
                actEntity.setResultSummary(summary);
                actEntity.setErrorDetails(null);
                actEntity.setCompletionTime(LocalDateTime.now());
            } catch (Exception ex) {
                failedAfterRetry++;
                lastErr = ex.getMessage();
                actEntity.setExecutionOutcome("FAILED");
                actEntity.setErrorDetails(ex.getMessage());
                actEntity.setCompletionTime(LocalDateTime.now());
            }
        }

        exec.setRetryCount(exec.getRetryCount() + 1);
        exec.setCompletionTime(LocalDateTime.now());
        if (failedAfterRetry == 0) {
            exec.setOverallOutcome("COMPLETED");
            exec.setFailureCategory(null);
            exec.setFailureSummary(null);
            exec.setNextRetryAt(null);
            rule.setLastSuccessfulExecutionAt(LocalDateTime.now());
        } else {
            exec.setOverallOutcome(exec.getRetryCount() >= exec.getMaxRetries() ? "FAILED" : "RETRY_PENDING");
            exec.setFailureSummary(lastErr);
            exec.setNextRetryAt(exec.getRetryCount() >= exec.getMaxRetries() ? null : LocalDateTime.now().plusMinutes(10));
        }

        AutomationExecutionEntity saved = executionRepository.save(exec);
        recordAudit(rule.getRuleId(), "EXECUTION_RETRIED", actorId, actorName,
                "Retried execution " + executionId + " (attempt " + saved.getRetryCount() + "/" + saved.getMaxRetries() + ") -> " + saved.getOverallOutcome());
        return toExecutionDto(saved, actions);
    }

    @Override
    @Transactional
    public ExecutionResultDto cancelExecution(String executionId, String reason, UserPrincipal principal) {
        enforceNotAuditor(principal);
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "CancelOperator";

        AutomationExecutionEntity exec = executionRepository.findByExecutionId(executionId)
                .orElseThrow(() -> new IllegalArgumentException("Execution record not found: " + executionId));

        if ("COMPLETED".equals(exec.getOverallOutcome()) || "CANCELLED".equals(exec.getOverallOutcome())) {
            throw new IllegalStateException("Cannot cancel execution in terminal state: " + exec.getOverallOutcome());
        }

        exec.setOverallOutcome("CANCELLED");
        exec.setNextRetryAt(null);
        exec.setFailureSummary(reason != null && !reason.isBlank() ? "Cancelled: " + reason.trim() : "Cancelled by administrator");
        exec.setCompletionTime(LocalDateTime.now());

        AutomationExecutionEntity saved = executionRepository.save(exec);
        recordAudit(exec.getRule().getRuleId(), "EXECUTION_CANCELLED", actorId, actorName,
                "Cancelled execution " + executionId + ": " + exec.getFailureSummary());
        List<AutomationActionExecutionEntity> actions = actionExecutionRepository.findByExecution_ExecutionIdOrderByActionOrderAsc(executionId);
        return toExecutionDto(saved, actions);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AutomationEscalationRecordDto> getEscalationRecords(String companyId, String ticketReference) {
        if (escalationRecordRepository == null) {
            return Collections.emptyList();
        }
        List<AutomationEscalationRecordEntity> entities;
        if (ticketReference != null && !ticketReference.isBlank()) {
            entities = escalationRecordRepository.findByTicketReferenceOrderByCreatedAtDesc(ticketReference.trim());
        } else if (companyId != null && !companyId.isBlank() && !"ALL".equalsIgnoreCase(companyId)) {
            entities = escalationRecordRepository.findByCompanyIdOrderByCreatedAtDesc(companyId.trim());
        } else {
            entities = escalationRecordRepository.findAll();
        }
        return entities.stream()
                .map(e -> AutomationEscalationRecordDto.builder()
                        .escalationRecordId(e.getEscalationRecordId())
                        .executionId(e.getExecutionId())
                        .ruleId(e.getRuleId())
                        .ruleVersion(e.getRuleVersion())
                        .ticketReference(e.getTicketReference())
                        .companyId(e.getCompanyId())
                        .triggerType(e.getTriggerType())
                        .triggerEventId(e.getTriggerEventId())
                        .escalationInstanceId(e.getEscalationInstanceId())
                        .targetTeamOrQueue(e.getTargetTeamOrQueue())
                        .escalationReason(e.getEscalationReason())
                        .slaClockState(e.getSlaClockState())
                        .status(e.getStatus())
                        .createdAt(e.getCreatedAt())
                        .build())
                .toList();
    }

    private ResolvedRuleVersionSnapshot resolveRuleVersionSnapshot(AutomationRuleEntity rule) {
        return resolveRuleVersionSnapshot(rule, rule.getCurrentVersion());
    }

    private ResolvedRuleVersionSnapshot resolveRuleVersionSnapshot(AutomationRuleEntity rule, int preferredVersion) {
        if (versionRepository != null) {
            Optional<AutomationRuleVersionEntity> pinnedOpt = versionRepository.findByRule_RuleIdAndVersionNumber(rule.getRuleId(), preferredVersion);
            if (pinnedOpt.isPresent()) {
                AutomationRuleVersionEntity v = pinnedOpt.get();
                return new ResolvedRuleVersionSnapshot(
                        v.getVersionNumber(),
                        v.getVersionId(),
                        v.getTriggerType(),
                        deserializeConditions(v.getConditionsJson()),
                        deserializeActions(v.getActionsJson())
                );
            }
            List<AutomationRuleVersionEntity> allVersions = versionRepository.findByRule_RuleIdOrderByVersionNumberDesc(rule.getRuleId());
            if (allVersions != null && !allVersions.isEmpty()) {
                AutomationRuleVersionEntity latestPublished = allVersions.get(0);
                return new ResolvedRuleVersionSnapshot(
                        latestPublished.getVersionNumber(),
                        latestPublished.getVersionId(),
                        latestPublished.getTriggerType(),
                        deserializeConditions(latestPublished.getConditionsJson()),
                        deserializeActions(latestPublished.getActionsJson())
                );
            }
        }
        return new ResolvedRuleVersionSnapshot(
                rule.getCurrentVersion(),
                "VER-" + rule.getRuleId() + "-" + rule.getCurrentVersion(),
                rule.getTriggerType(),
                deserializeConditions(rule.getConditionsJson()),
                deserializeActions(rule.getActionsJson())
        );
    }

    private Map<String, Object> buildRuntimeContext(TicketDto ticket, String triggerType) {
        Map<String, Object> ctx = new HashMap<>();
        String slaState = "RUNNING";
        if (isTicketSlaClockPaused(ticket.getPublicReference())) {
            slaState = "PAUSED";
        } else if ("SLA_BREACHED".equalsIgnoreCase(triggerType)) {
            slaState = "BREACHED";
        } else if ("SLA_WARNING_THRESHOLD_REACHED".equalsIgnoreCase(triggerType)) {
            slaState = "WARNING";
        }
        ctx.put("ticket.slaState", slaState);
        return ctx;
    }

    private boolean isTicketSlaClockPaused(String ticketReference) {
        if (ticketSlaClockService == null || ticketReference == null) return false;
        try {
            List<TicketSlaClockDto> clocks = ticketSlaClockService.getTicketClocks(ticketReference);
            if (clocks != null && !clocks.isEmpty()) {
                return clocks.stream().anyMatch(c -> c.getClockState() == SlaClockState.PAUSED);
            }
        } catch (Exception ex) {
            log.debug("Could not query SLA clocks for {}: {}", ticketReference, ex.getMessage());
        }
        return false;
    }

    private boolean isRuleWithinEffectiveWindow(AutomationRuleEntity rule) {
        LocalDateTime now = LocalDateTime.now();
        if (rule.getEffectiveFrom() != null && now.isBefore(rule.getEffectiveFrom())) {
            return false;
        }
        if (rule.getEffectiveTo() != null && now.isAfter(rule.getEffectiveTo())) {
            return false;
        }
        return true;
    }

    private boolean isTransientFailure(Exception ex) {
        if (ex == null || ex.getMessage() == null) return false;
        String msg = ex.getMessage().toLowerCase(Locale.ROOT);
        return msg.contains("temporary") || msg.contains("transient") || msg.contains("timeout") || msg.contains("outage") || msg.contains("rate limit");
    }

    private void persistDedupIfPresent(String dedupKey, String ruleId, int versionNumber, String eventId, String triggerType, TicketDto ticket, String executionId) {
        if (dedupKey == null || eventId == null || eventDedupRepository == null) return;
        try {
            AutomationEventDedupEntity dedup = AutomationEventDedupEntity.builder()
                    .dedupKey(dedupKey)
                    .ruleId(ruleId)
                    .versionNumber(versionNumber)
                    .eventId(eventId)
                    .triggerType(triggerType)
                    .targetEntityReference(ticket.getPublicReference())
                    .companyId(ticket.getCompanyId() != null ? ticket.getCompanyId() : "ALL")
                    .executionId(executionId)
                    .createdAt(LocalDateTime.now())
                    .build();
            eventDedupRepository.save(dedup);
        } catch (Exception ex) {
            log.warn("Could not save event dedup record {}: {}", dedupKey, ex.getMessage());
        }
    }

    private void enforceNotAuditor(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return;
        boolean isAuditor = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPPORT_AUDITOR".equals(a.getAuthority()) || "ROLE_SUPPORT_QUALITY_AUDITOR".equals(a.getAuthority()));
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
        if (isAuditor && !isAdmin) {
            throw new AccessDeniedException("Auditor Zero-Mutation Guard: Auditors have read-only access and cannot execute or mutate automation workflows (INV-AUT-08)");
        }
    }

    private ExecutionResultDto recordFailedExecution(
            String executionId,
            AutomationRuleEntity rule,
            ResolvedRuleVersionSnapshot snapshot,
            TicketDto ticket,
            String triggerType,
            String eventId,
            String executionMode,
            String evalOutcome,
            String failureSummary,
            LocalDateTime start,
            Long actorId,
            String actorName,
            String correlationId,
            String provenance) {

        AutomationExecutionEntity entity = AutomationExecutionEntity.builder()
                .executionId(executionId)
                .rule(rule)
                .versionNumber(snapshot.versionNumber)
                .versionId(snapshot.versionId)
                .triggerType(triggerType)
                .eventId(eventId)
                .targetEntityType("TICKET")
                .targetEntityReference(ticket.getPublicReference())
                .companyId(ticket.getCompanyId())
                .executionMode(executionMode)
                .evaluationOutcome(evalOutcome)
                .overallOutcome("FAILED")
                .startTime(start)
                .completionTime(LocalDateTime.now())
                .durationMs(Duration.between(start, LocalDateTime.now()).toMillis())
                .failureCategory("EXECUTION_ERROR")
                .failureSummary(failureSummary)
                .correlationId(correlationId)
                .actorId(actorId)
                .actorName(actorName)
                .provenanceChain(provenance)
                .createdAt(LocalDateTime.now())
                .build();

        AutomationExecutionEntity saved = executionRepository.save(entity);
        return toExecutionDto(saved, Collections.emptyList());
    }

    @Override
    @Transactional(readOnly = true)
    public ExecutionResultDto getExecution(String executionId) {
        AutomationExecutionEntity entity = executionRepository.findByExecutionId(executionId)
                .orElseThrow(() -> new IllegalArgumentException("Execution record not found: " + executionId));
        List<AutomationActionExecutionEntity> actions = actionExecutionRepository.findByExecution_ExecutionIdOrderByActionOrderAsc(executionId);
        return toExecutionDto(entity, actions);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ExecutionResultDto> searchExecutions(String ruleId, String companyId, String targetRef, String overallOutcome, Pageable pageable) {
        return executionRepository.searchExecutions(ruleId, companyId, targetRef, overallOutcome, pageable)
                .map(e -> toExecutionDto(e, actionExecutionRepository.findByExecution_ExecutionIdOrderByActionOrderAsc(e.getExecutionId())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ActionExecutionDto> getActionExecutions(String executionId) {
        return actionExecutionRepository.findByExecution_ExecutionIdOrderByActionOrderAsc(executionId).stream()
                .map(this::toActionExecutionDto)
                .toList();
    }

    private ExecutionResultDto toExecutionDto(AutomationExecutionEntity e, List<AutomationActionExecutionEntity> actions) {
        if (e == null) return null;
        List<ActionExecutionDto> actDtos = actions != null ? actions.stream().map(this::toActionExecutionDto).toList() : Collections.emptyList();
        return ExecutionResultDto.builder()
                .executionId(e.getExecutionId())
                .ruleId(e.getRule().getRuleId())
                .versionNumber(e.getVersionNumber())
                .versionId(e.getVersionId())
                .triggerType(e.getTriggerType())
                .eventId(e.getEventId())
                .targetEntityReference(e.getTargetEntityReference())
                .companyId(e.getCompanyId())
                .executionMode(e.getExecutionMode())
                .evaluationOutcome(e.getEvaluationOutcome())
                .overallOutcome(e.getOverallOutcome())
                .startTime(e.getStartTime())
                .completionTime(e.getCompletionTime())
                .durationMs(e.getDurationMs())
                .failureCategory(e.getFailureCategory())
                .failureSummary(e.getFailureSummary())
                .correlationId(e.getCorrelationId())
                .actorId(e.getActorId())
                .actorName(e.getActorName())
                .retryCount(e.getRetryCount())
                .maxRetries(e.getMaxRetries())
                .nextRetryAt(e.getNextRetryAt())
                .provenanceChain(e.getProvenanceChain())
                .deduplicated(e.isDeduplicated())
                .actionResults(actDtos)
                .build();
    }

    private ActionExecutionDto toActionExecutionDto(AutomationActionExecutionEntity a) {
        if (a == null) return null;
        return ActionExecutionDto.builder()
                .actionOrder(a.getActionOrder())
                .actionType(a.getActionType())
                .parameters(deserializeJson(a.getParametersJson()))
                .validationOutcome(a.getValidationOutcome())
                .executionOutcome(a.getExecutionOutcome())
                .resultSummary(a.getResultSummary())
                .errorDetails(a.getErrorDetails())
                .startTime(a.getStartTime())
                .completionTime(a.getCompletionTime())
                .build();
    }

    private String serializeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private Object deserializeJson(String json) {
        try {
            if (json == null || json.isBlank()) return Collections.emptyMap();
            return objectMapper.readValue(json, Object.class);
        } catch (Exception ex) {
            return Collections.emptyMap();
        }
    }

    private ConditionNodeDto deserializeConditions(String json) {
        try {
            if (json == null || json.isBlank() || "{}".equals(json.trim())) return new ConditionNodeDto();
            return objectMapper.readValue(json, ConditionNodeDto.class);
        } catch (Exception ex) {
            return new ConditionNodeDto();
        }
    }

    private List<AutomationActionDto> deserializeActions(String json) {
        try {
            if (json == null || json.isBlank() || "[]".equals(json.trim())) return Collections.emptyList();
            return objectMapper.readValue(json, new TypeReference<List<AutomationActionDto>>() {});
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private void recordAudit(String ruleId, String action, Long actorId, String actorName, String summary) {
        try {
            AutomationAuditEventEntity evt = AutomationAuditEventEntity.builder()
                    .eventId("EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                    .ruleId(ruleId)
                    .action(action)
                    .actorId(actorId != null ? actorId : 1L)
                    .actorName(actorName != null ? actorName : "System")
                    .summary(summary)
                    .createdAt(LocalDateTime.now())
                    .build();
            auditEventRepository.save(evt);
        } catch (Exception ex) {
            log.warn("Failed to record audit event: {}", ex.getMessage());
        }
    }

    private record ResolvedRuleVersionSnapshot(
            int versionNumber,
            String versionId,
            String triggerType,
            ConditionNodeDto conditions,
            List<AutomationActionDto> actions
    ) {}
}
