package com.hyrrapp.modules.support.automation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.support.assignment.dto.AssignTicketRequest;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.automation.dto.*;
import com.hyrrapp.modules.support.automation.engine.ConditionEvaluator;
import com.hyrrapp.modules.support.automation.engine.RuleValidator;
import com.hyrrapp.modules.support.automation.entity.*;
import com.hyrrapp.modules.support.automation.repository.*;
import com.hyrrapp.modules.support.automation.service.impl.*;
import com.hyrrapp.modules.support.escalation.dto.EscalationInstanceDto;
import com.hyrrapp.modules.support.escalation.dto.TriggerEscalationRequest;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.notes.service.SupportInternalNoteService;
import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelPreferenceEntity;
import com.hyrrapp.modules.support.omnichannel.repository.OmnichannelPreferenceRepository;
import com.hyrrapp.modules.support.queue.dto.ManualRerouteRequest;
import com.hyrrapp.modules.support.queue.service.SupportRoutingService;
import com.hyrrapp.modules.support.sla.dto.SlaClockState;
import com.hyrrapp.modules.support.sla.dto.TicketSlaClockDto;
import com.hyrrapp.modules.support.sla.service.TicketSlaClockService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.dto.AgentCandidateDto;
import com.hyrrapp.modules.support.workload.dto.AssignmentRecommendationDto;
import com.hyrrapp.modules.support.workload.service.AgentWorkloadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Verification Suite for Module 139:
 * Support Automation Rules, Event-Driven Workflows & Intelligent Escalation
 * Validates invariants INV-AUT-01 through INV-AUT-08.
 */
@ExtendWith(MockitoExtension.class)
public class Module139SupportAutomationRulesWorkflowsTest {

    @Mock private AutomationRuleRepository ruleRepository;
    @Mock private AutomationRuleVersionRepository versionRepository;
    @Mock private AutomationRuleApprovalRepository approvalRepository;
    @Mock private AutomationExecutionRepository executionRepository;
    @Mock private AutomationActionExecutionRepository actionExecutionRepository;
    @Mock private AutomationAuditEventRepository auditEventRepository;
    @Mock private AutomationEventDedupRepository eventDedupRepository;
    @Mock private AutomationEscalationRecordRepository escalationRecordRepository;

    @Mock private SupportTicketService ticketService;
    @Mock private SupportAssignmentService assignmentService;
    @Mock private SupportRoutingService routingService;
    @Mock private SupportInternalNoteService noteService;
    @Mock private EscalationExecutionService escalationService;
    @Mock private NotificationService notificationService;
    @Mock private AgentWorkloadService agentWorkloadService;
    @Mock private TicketSlaClockService ticketSlaClockService;
    @Mock private OmnichannelPreferenceRepository omnichannelPreferenceRepository;

    private ObjectMapper objectMapper;
    private RuleValidator ruleValidator;
    private ConditionEvaluator conditionEvaluator;
    private AutomationRuleServiceImpl ruleService;
    private AutomationExecutionServiceImpl executionService;
    private AutomationMetadataServiceImpl metadataService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal managerPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        ruleValidator = new RuleValidator();
        conditionEvaluator = new ConditionEvaluator();

        ruleService = new AutomationRuleServiceImpl(
                ruleRepository,
                versionRepository,
                approvalRepository,
                auditEventRepository,
                ruleValidator,
                objectMapper
        );

        executionService = new AutomationExecutionServiceImpl(
                ruleRepository,
                versionRepository,
                executionRepository,
                actionExecutionRepository,
                auditEventRepository,
                conditionEvaluator,
                ruleValidator,
                objectMapper,
                ticketService,
                assignmentService,
                routingService,
                noteService,
                escalationService,
                notificationService,
                eventDedupRepository,
                escalationRecordRepository,
                agentWorkloadService,
                ticketSlaClockService,
                omnichannelPreferenceRepository
        );

        metadataService = new AutomationMetadataServiceImpl();

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        managerPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("manager@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(99L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    @Test
    @DisplayName("INV-AUT-01: Rule Validator & Condition Evaluator support 21 triggers, NOT combinator, duration/timestamp operators, and reject script/SQL injection")
    void testAllowlistedEvaluationAndInjectionDefense() {
        AutomationMetadataRegistryDto registry = metadataService.getMetadataRegistry();
        assertEquals(22, registry.getSupportedTriggers().size());
        assertEquals(21, registry.getAllowlistedFields().size());
        assertEquals(15, registry.getSupportedOperators().size());
        assertEquals(14, registry.getSupportedActions().size());

        // 1. Reject injection payload in condition value or action parameter
        ConditionNodeDto injectionCond = ConditionNodeDto.builder()
                .field("ticket.subject")
                .conditionOperator("CONTAINS")
                .value("${Runtime.getRuntime().exec('calc')}")
                .build();

        AutomationActionDto injectionAction = AutomationActionDto.builder()
                .actionType("ADD_INTERNAL_NOTE")
                .parameters(Map.of("noteText", "eval(maliciousPayload); DROP TABLE support_tickets;"))
                .build();

        CreateRuleRequest badReq = CreateRuleRequest.builder()
                .name("Malicious Rule")
                .triggerType("SLA_BREACHED")
                .conditions(injectionCond)
                .actions(List.of(injectionAction))
                .build();

        RuleValidationResultDto badRes = ruleValidator.validate(badReq);
        assertFalse(badRes.isValid());
        assertTrue(badRes.getErrors().stream().anyMatch(e -> e.contains("prohibited script or expression")));

        // 2. Evaluate NOT combinator, DURATION_EXCEEDS_MINUTES, and ticket.inactivityMinutes
        TicketDto ticket = TicketDto.builder()
                .publicReference("TCK-500")
                .companyId("COMP-1")
                .status("WAITING_FOR_CUSTOMER")
                .priority("HIGH")
                .createdAt(java.time.Instant.now().minusSeconds(180 * 60))
                .updatedAt(java.time.Instant.now().minusSeconds(95 * 60))
                .build();

        ConditionNodeDto complexTree = ConditionNodeDto.builder()
                .operator("AND")
                .children(List.of(
                        ConditionNodeDto.builder()
                                .operator("NOT")
                                .children(List.of(
                                        ConditionNodeDto.builder()
                                                .field("ticket.status")
                                                .conditionOperator("EQUALS")
                                                .value("CLOSED")
                                                .build()
                                ))
                                .build(),
                        ConditionNodeDto.builder()
                                .field("ticket.inactivityMinutes")
                                .conditionOperator("GREATER_THAN_OR_EQUAL")
                                .value("60")
                                .build(),
                        ConditionNodeDto.builder()
                                .field("ticket.createdAt")
                                .conditionOperator("DURATION_EXCEEDS_MINUTES")
                                .value("120")
                                .build()
                ))
                .build();

        assertTrue(conditionEvaluator.evaluate(complexTree, ticket));
    }

    @Test
    @DisplayName("INV-AUT-02 & INV-AUT-04: High-impact CLOSE_TICKET safeguards and circular workflow chain detection")
    void testHighImpactCloseSafeguardsAndCircularChainDetection() {
        // 1. CLOSE_TICKET without confirmAutoClose=true is rejected
        ConditionNodeDto cond = ConditionNodeDto.builder()
                .field("ticket.status")
                .conditionOperator("EQUALS")
                .value("RESOLVED")
                .build();

        AutomationActionDto unsafeClose = AutomationActionDto.builder()
                .actionType("CLOSE_TICKET")
                .parameters(Map.of("resolutionSummary", "Closed automatically", "confirmAutoClose", "false"))
                .build();

        CreateRuleRequest unsafeCloseReq = CreateRuleRequest.builder()
                .name("Unsafe Auto-Close")
                .triggerType("TICKET_INACTIVE_DURATION_EXCEEDED")
                .conditions(cond)
                .actions(List.of(unsafeClose))
                .requiresApproval(true)
                .build();

        RuleValidationResultDto closeVal = ruleValidator.validate(unsafeCloseReq);
        assertFalse(closeVal.isValid());
        assertTrue(closeVal.getErrors().stream().anyMatch(e -> e.contains("confirmAutoClose")));

        // 2. Circular child workflow detection A -> B -> A
        AutomationRuleEntity ruleA = AutomationRuleEntity.builder()
                .ruleId("AUT-RULE-A")
                .companyId("COMP-1")
                .name("Rule A")
                .triggerType("TICKET_CREATED")
                .status("DRAFT")
                .currentVersion(1)
                .conditionsJson("{\"field\":\"ticket.status\",\"conditionOperator\":\"EQUALS\",\"value\":\"OPEN\"}")
                .actionsJson("[{\"actionType\":\"EXECUTE_CHILD_WORKFLOW\",\"parameters\":{\"targetRuleId\":\"AUT-RULE-B\"}}]")
                .build();

        AutomationRuleEntity ruleB = AutomationRuleEntity.builder()
                .ruleId("AUT-RULE-B")
                .companyId("COMP-1")
                .name("Rule B")
                .triggerType("TICKET_UPDATED")
                .status("PUBLISHED")
                .currentVersion(1)
                .conditionsJson("{\"field\":\"ticket.status\",\"conditionOperator\":\"EQUALS\",\"value\":\"OPEN\"}")
                .actionsJson("[{\"actionType\":\"EXECUTE_CHILD_WORKFLOW\",\"parameters\":{\"targetRuleId\":\"AUT-RULE-A\"}}]")
                .build();

        when(ruleRepository.findByRuleId("AUT-RULE-A")).thenReturn(Optional.of(ruleA));
        when(ruleRepository.findByRuleId("AUT-RULE-B")).thenReturn(Optional.of(ruleB));

        RuleValidationResultDto cycleCheck = ruleService.validateRule("AUT-RULE-A");
        assertFalse(cycleCheck.isValid());
        assertTrue(cycleCheck.getErrors().stream().anyMatch(e -> e.contains("Circular workflow")));
    }

    @Test
    @DisplayName("INV-AUT-03 & INV-AUT-05: Event-level idempotency deduplication and workload-aware routing with fallback queue")
    void testEventDeduplicationAndWorkloadAwareRouting() {
        AutomationRuleEntity workloadRule = AutomationRuleEntity.builder()
                .ruleId("AUT-WORKLOAD-1")
                .companyId("COMP-1")
                .name("Workload Router")
                .triggerType("TICKET_UNASSIGNED_DURATION_EXCEEDED")
                .priority(10)
                .conflictPolicy("STOP_AFTER_FIRST_MATCH")
                .status("PUBLISHED")
                .currentVersion(1)
                .conditionsJson("{\"field\":\"ticket.status\",\"conditionOperator\":\"EQUALS\",\"value\":\"OPEN\"}")
                .actionsJson("[{\"actionType\":\"ASSIGN_WORKLOAD_AWARE\",\"parameters\":{\"fallbackQueueId\":\"QUEUE-TRIAGE\",\"overrideExistingAssignee\":false}}]")
                .build();

        TicketDto ticket = TicketDto.builder()
                .publicReference("TCK-701")
                .companyId("COMP-1")
                .status("OPEN")
                .build();

        AgentCandidateDto topCandidate = new AgentCandidateDto();
        topCandidate.setAgentUserId(42L);
        topCandidate.setDisplayName("Agent Sarah");
        topCandidate.setEligible(true);
        topCandidate.setRemainingCapacity(3);
        topCandidate.setSuitabilityScore(92);

        AssignmentRecommendationDto recommendation = new AssignmentRecommendationDto();
        recommendation.setTicketReference("TCK-701");
        recommendation.setRecommendedAgent(topCandidate);

        when(ticketService.findTicketByReference("TCK-701")).thenReturn(Optional.of(ticket));
        when(ruleRepository.findActiveRulesForTrigger("COMP-1", "TICKET_UNASSIGNED_DURATION_EXCEEDED"))
                .thenReturn(List.of(workloadRule));
        when(agentWorkloadService.getAssignmentRecommendations("TCK-701")).thenReturn(recommendation);
        when(eventDedupRepository.findByDedupKey(anyString())).thenReturn(Optional.empty());
        when(executionRepository.save(any(AutomationExecutionEntity.class))).thenAnswer(i -> i.getArgument(0));

        // First event execution -> assigns to Agent #42
        List<ExecutionResultDto> firstRun = executionService.processEvent(
                "TICKET_UNASSIGNED_DURATION_EXCEEDED", "EVT-UNASSIGNED-701", "TCK-701", "COMP-1", "CORR-701", 1);

        assertEquals(1, firstRun.size());
        assertEquals("COMPLETED", firstRun.get(0).getOverallOutcome());
        assertFalse(firstRun.get(0).isDeduplicated());
        verify(assignmentService, times(1)).assignTicket(eq("TCK-701"), any(AssignTicketRequest.class), anyLong(), anyString());

        // Second identical event -> deduplicated without re-running assignment
        AutomationEventDedupEntity savedDedup = AutomationEventDedupEntity.builder()
                .dedupKey("DEDUP-AUT-WORKLOAD-1-V1-EVT-UNASSIGNED-701-TCK-701")
                .executionId(firstRun.get(0).getExecutionId())
                .build();
        AutomationExecutionEntity existingExec = AutomationExecutionEntity.builder()
                .executionId(firstRun.get(0).getExecutionId())
                .rule(workloadRule)
                .versionNumber(1)
                .triggerType("TICKET_UNASSIGNED_DURATION_EXCEEDED")
                .targetEntityReference("TCK-701")
                .companyId("COMP-1")
                .evaluationOutcome("MATCHED")
                .overallOutcome("COMPLETED")
                .build();

        when(eventDedupRepository.findByDedupKey("DEDUP-AUT-WORKLOAD-1-V1-EVT-UNASSIGNED-701-TCK-701"))
                .thenReturn(Optional.of(savedDedup));
        when(executionRepository.findByExecutionId(firstRun.get(0).getExecutionId()))
                .thenReturn(Optional.of(existingExec));

        List<ExecutionResultDto> secondRun = executionService.processEvent(
                "TICKET_UNASSIGNED_DURATION_EXCEEDED", "EVT-UNASSIGNED-701", "TCK-701", "COMP-1", "CORR-701", 1);

        assertEquals(1, secondRun.size());
        assertTrue(secondRun.get(0).isDeduplicated());
        // Assignment service was still only called once!
        verify(assignmentService, times(1)).assignTicket(eq("TCK-701"), any(AssignTicketRequest.class), anyLong(), anyString());

        // Now test fallback queue routing when no eligible agent has capacity
        when(eventDedupRepository.findByDedupKey(anyString())).thenReturn(Optional.empty());
        AssignmentRecommendationDto emptyRec = new AssignmentRecommendationDto();
        emptyRec.setTicketReference("TCK-701");
        emptyRec.setRecommendedAgent(null);
        when(agentWorkloadService.getAssignmentRecommendations("TCK-701")).thenReturn(emptyRec);

        List<ExecutionResultDto> fallbackRun = executionService.processEvent(
                "TICKET_UNASSIGNED_DURATION_EXCEEDED", "EVT-UNASSIGNED-702", "TCK-701", "COMP-1", "CORR-702", 1);

        assertEquals(1, fallbackRun.size());
        assertTrue(fallbackRun.get(0).getActionResults().get(0).getResultSummary().contains("NO_ELIGIBLE_ASSIGNEE"));
        verify(routingService, times(1)).manualRerouteTicket(eq("TCK-701"), any(ManualRerouteRequest.class), anyLong(), anyString());
    }

    @Test
    @DisplayName("INV-AUT-06: SLA escalation skips paused SLA clocks and prevents duplicate breach escalations")
    void testSlaPausedClockGuardAndDuplicateEscalationProtection() {
        AutomationRuleEntity slaRule = AutomationRuleEntity.builder()
                .ruleId("AUT-SLA-ESC")
                .companyId("COMP-1")
                .name("SLA Breach Escalation")
                .triggerType("SLA_BREACHED")
                .priority(5)
                .conflictPolicy("STOP_AFTER_FIRST_MATCH")
                .status("PUBLISHED")
                .currentVersion(1)
                .conditionsJson("{\"field\":\"ticket.status\",\"conditionOperator\":\"EQUALS\",\"value\":\"OPEN\"}")
                .actionsJson("[{\"actionType\":\"TRIGGER_ESCALATION\",\"parameters\":{\"escalationReason\":\"Resolution SLA breached\",\"targetQueueId\":\"QUEUE-TIER2\"}}]")
                .build();

        TicketDto ticket = TicketDto.builder()
                .publicReference("TCK-800")
                .companyId("COMP-1")
                .status("OPEN")
                .build();

        when(ticketService.findTicketByReference("TCK-800")).thenReturn(Optional.of(ticket));
        when(ruleRepository.findActiveRulesForTrigger("COMP-1", "SLA_BREACHED")).thenReturn(List.of(slaRule));
        when(executionRepository.save(any(AutomationExecutionEntity.class))).thenAnswer(i -> i.getArgument(0));

        // 1. When SLA clock is PAUSED -> skip escalation (INV-AUT-06)
        TicketSlaClockDto pausedClock = TicketSlaClockDto.builder()
                .ticketReference("TCK-800")
                .clockState(SlaClockState.PAUSED)
                .build();
        when(ticketSlaClockService.getTicketClocks("TCK-800")).thenReturn(List.of(pausedClock));

        List<ExecutionResultDto> pausedRes = executionService.processEvent(
                "SLA_BREACHED", "EVT-SLA-PAUSED-1", "TCK-800", "COMP-1", "CORR-800", 1);

        assertEquals(1, pausedRes.size());
        assertEquals("SKIPPED", pausedRes.get(0).getOverallOutcome());
        assertTrue(pausedRes.get(0).getFailureSummary().contains("SLA clock is currently PAUSED"));
        verify(escalationService, never()).triggerEscalation(any(TriggerEscalationRequest.class), anyString(), anyString());

        // 2. When SLA clock is RUNNING -> triggers canonical EscalationExecutionService and records escalation record
        TicketSlaClockDto runningClock = TicketSlaClockDto.builder()
                .ticketReference("TCK-800")
                .clockState(SlaClockState.RUNNING)
                .build();
        when(ticketSlaClockService.getTicketClocks("TCK-800")).thenReturn(List.of(runningClock));
        when(escalationService.triggerEscalation(any(TriggerEscalationRequest.class), anyString(), anyString()))
                .thenReturn(EscalationInstanceDto.builder().id("ESC-INST-900").build());

        List<ExecutionResultDto> activeRes = executionService.processEvent(
                "SLA_BREACHED", "EVT-SLA-ACTIVE-1", "TCK-800", "COMP-1", "CORR-801", 1);

        assertEquals(1, activeRes.size());
        assertEquals("COMPLETED", activeRes.get(0).getOverallOutcome());
        verify(escalationService, times(1)).triggerEscalation(any(TriggerEscalationRequest.class), anyString(), anyString());
        verify(escalationRecordRepository, times(1)).save(any(AutomationEscalationRecordEntity.class));
    }

    @Test
    @DisplayName("INV-AUT-07 & INV-AUT-08: Partial failure representation, bounded retry without re-running succeeded actions, and customer opt-out guard")
    void testPartialFailureRetryAndCustomerConsentGuard() {
        // 1. Multi-action rule where Action 1 (ADD_TAG) succeeds and Action 2 (REQUEST_NOTIFICATION with transient error) fails
        AutomationRuleEntity rule = AutomationRuleEntity.builder()
                .ruleId("AUT-RETRY-1")
                .companyId("COMP-1")
                .name("Tag and Notify")
                .triggerType("TICKET_CREATED")
                .status("PUBLISHED")
                .currentVersion(1)
                .conditionsJson("{\"field\":\"ticket.status\",\"conditionOperator\":\"EQUALS\",\"value\":\"OPEN\"}")
                .actionsJson("[{\"actionType\":\"ADD_TAG\",\"parameters\":{\"tag\":\"triaged\"}},{\"actionType\":\"REQUEST_NOTIFICATION\",\"parameters\":{\"title\":\"Alert\",\"message\":\"New ticket\",\"simulateTransientFailure\":true}}]")
                .build();

        TicketDto ticket = TicketDto.builder()
                .publicReference("TCK-901")
                .companyId("COMP-1")
                .requesterUserId(55L)
                .status("OPEN")
                .tags(new ArrayList<>())
                .build();

        when(ruleRepository.findByRuleId("AUT-RETRY-1")).thenReturn(Optional.of(rule));
        when(ticketService.findTicketByReference("TCK-901")).thenReturn(Optional.of(ticket));
        when(executionRepository.save(any(AutomationExecutionEntity.class))).thenAnswer(i -> i.getArgument(0));

        ExecutionRequest execReq = ExecutionRequest.builder()
                .targetEntityReference("TCK-901")
                .executionMode("MANUAL_RUN")
                .build();

        ExecutionResultDto partialRes = executionService.executeRule("AUT-RETRY-1", execReq, managerPrincipal);
        assertEquals("COMPLETED_WITH_ERRORS", partialRes.getOverallOutcome());
        assertEquals("TRANSIENT_PARTIAL_FAILURE", partialRes.getFailureCategory());
        assertNotNull(partialRes.getNextRetryAt());
        assertEquals("SUCCESS", partialRes.getActionResults().get(0).getExecutionOutcome());
        assertEquals("FAILED", partialRes.getActionResults().get(1).getExecutionOutcome());

        // 2. Retry execution -> only retries Action 2 (FAILED) and skips Action 1 (SUCCESS)
        AutomationActionExecutionEntity act1 = AutomationActionExecutionEntity.builder()
                .actionOrder(1)
                .actionType("ADD_TAG")
                .parametersJson("{\"tag\":\"triaged\"}")
                .executionOutcome("SUCCESS")
                .resultSummary("Added tag 'triaged'")
                .build();
        AutomationActionExecutionEntity act2 = AutomationActionExecutionEntity.builder()
                .actionOrder(2)
                .actionType("REQUEST_NOTIFICATION")
                .parametersJson("{\"title\":\"Alert\",\"message\":\"New ticket\",\"simulateTransientFailure\":true}")
                .executionOutcome("FAILED")
                .errorDetails("Temporary notification provider outage")
                .build();

        AutomationExecutionEntity savedExecEntity = AutomationExecutionEntity.builder()
                .executionId(partialRes.getExecutionId())
                .rule(rule)
                .versionNumber(1)
                .triggerType("TICKET_CREATED")
                .targetEntityReference("TCK-901")
                .companyId("COMP-1")
                .executionMode("MANUAL_RUN")
                .evaluationOutcome("MATCHED")
                .overallOutcome("COMPLETED_WITH_ERRORS")
                .retryCount(0)
                .maxRetries(3)
                .actionExecutions(List.of(act1, act2))
                .build();

        when(executionRepository.findByExecutionId(partialRes.getExecutionId())).thenReturn(Optional.of(savedExecEntity));
        when(actionExecutionRepository.findByExecution_ExecutionIdOrderByActionOrderAsc(partialRes.getExecutionId()))
                .thenReturn(List.of(act1, act2));

        ExecutionResultDto retriedRes = executionService.retryExecution(partialRes.getExecutionId(), managerPrincipal);
        assertEquals("COMPLETED", retriedRes.getOverallOutcome());
        assertEquals(1, retriedRes.getRetryCount());
        verify(notificationService, times(1)).createNotification(any(CreateNotificationCommand.class));

        // 3. Customer communication policy: SEND_CUSTOMER_REMINDER blocked when customer opted out of EMAIL (INV-AUT-08)
        AutomationRuleEntity reminderRule = AutomationRuleEntity.builder()
                .ruleId("AUT-REMINDER-1")
                .companyId("COMP-1")
                .triggerType("CUSTOMER_RESPONSE_OVERDUE")
                .status("PUBLISHED")
                .currentVersion(1)
                .conditionsJson("{\"field\":\"ticket.status\",\"conditionOperator\":\"EQUALS\",\"value\":\"OPEN\"}")
                .actionsJson("[{\"actionType\":\"SEND_CUSTOMER_REMINDER\",\"parameters\":{\"message\":\"Please reply\",\"channel\":\"EMAIL\"}}]")
                .build();

        OmnichannelPreferenceEntity optOutPref = OmnichannelPreferenceEntity.builder()
                .userId(55L)
                .companyId("COMP-1")
                .emailEnabled(false)
                .inAppEnabled(true)
                .build();

        when(ruleRepository.findByRuleId("AUT-REMINDER-1")).thenReturn(Optional.of(reminderRule));
        when(omnichannelPreferenceRepository.findByUserIdAndCompanyId(55L, "COMP-1")).thenReturn(Optional.of(optOutPref));

        ExecutionResultDto blockedReminder = executionService.executeRule("AUT-REMINDER-1", execReq, managerPrincipal);
        assertEquals("FAILED", blockedReminder.getOverallOutcome());
        assertTrue(blockedReminder.getFailureSummary().contains("customer opted out of EMAIL channel"));

        // 4. Auditor Zero-Mutation Guard blocks retryExecution and executeRule
        assertThrows(AccessDeniedException.class, () ->
                executionService.executeRule("AUT-RETRY-1", execReq, auditorPrincipal));
        assertThrows(AccessDeniedException.class, () ->
                executionService.retryExecution(partialRes.getExecutionId(), auditorPrincipal));
    }
}
