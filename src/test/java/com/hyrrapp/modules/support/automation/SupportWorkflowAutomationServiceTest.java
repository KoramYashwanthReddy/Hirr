package com.hyrrapp.modules.support.automation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.automation.dto.*;
import com.hyrrapp.modules.support.automation.engine.ConditionEvaluator;
import com.hyrrapp.modules.support.automation.engine.RuleValidator;
import com.hyrrapp.modules.support.automation.entity.*;
import com.hyrrapp.modules.support.automation.repository.*;
import com.hyrrapp.modules.support.automation.service.impl.*;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.notes.dto.CreateInternalNoteRequest;
import com.hyrrapp.modules.support.notes.service.SupportInternalNoteService;
import com.hyrrapp.modules.support.queue.service.SupportRoutingService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.priority.dto.UpdateTicketClassificationRequest;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit and Invariant Test Suite for HirrApp Module 91:
 * Support Workflow Automation Service & Configurable Rule Execution
 */
@ExtendWith(MockitoExtension.class)
public class SupportWorkflowAutomationServiceTest {

    @Mock private AutomationRuleRepository ruleRepository;
    @Mock private AutomationRuleVersionRepository versionRepository;
    @Mock private AutomationRuleApprovalRepository approvalRepository;
    @Mock private AutomationExecutionRepository executionRepository;
    @Mock private AutomationActionExecutionRepository actionExecutionRepository;
    @Mock private AutomationAuditEventRepository auditEventRepository;

    @Mock private SupportTicketService ticketService;
    @Mock private SupportAssignmentService assignmentService;
    @Mock private SupportRoutingService routingService;
    @Mock private SupportInternalNoteService noteService;
    @Mock private EscalationExecutionService escalationService;
    @Mock private NotificationService notificationService;
    @Mock private SupportAuthorizationService authorizationService;

    private ObjectMapper objectMapper;
    private RuleValidator ruleValidator;
    private ConditionEvaluator conditionEvaluator;

    private AutomationRuleServiceImpl ruleService;
    private AutomationExecutionServiceImpl executionService;
    private SupportSecurityEvaluator securityEvaluator;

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
                notificationService
        );

        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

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
    @DisplayName("Invariant 1: Rule Creation defaults to DRAFT with version 1 and priority")
    void testCreateDraftRule() {
        ConditionNodeDto cond = ConditionNodeDto.builder()
                .field("ticket.priority")
                .conditionOperator("EQUALS")
                .value("HIGH")
                .build();

        AutomationActionDto action = AutomationActionDto.builder()
                .actionType("ADD_TAG")
                .parameters(Map.of("tag", "high-priority"))
                .build();

        CreateRuleRequest req = CreateRuleRequest.builder()
                .name("Auto-Tag High Priority")
                .businessPurpose("Ensure visibility")
                .triggerType("TICKET_CREATED")
                .priority(20)
                .conflictPolicy("STOP_AFTER_FIRST_MATCH")
                .conditions(cond)
                .actions(List.of(action))
                .build();

        when(ruleRepository.save(any(AutomationRuleEntity.class))).thenAnswer(i -> {
            AutomationRuleEntity e = i.getArgument(0);
            e.setId(10L);
            return e;
        });

        AutomationRuleDto result = ruleService.createDraft(req, managerPrincipal);

        assertNotNull(result);
        assertNotNull(result.getRuleId());
        assertTrue(result.getRuleId().startsWith("AUT-"));
        assertEquals("DRAFT", result.getStatus());
        assertEquals(1, result.getCurrentVersion());
        assertEquals(20, result.getPriority());
        assertEquals("TICKET_CREATED", result.getTriggerType());
        verify(ruleRepository).save(any(AutomationRuleEntity.class));
        verify(auditEventRepository).save(any(AutomationAuditEventEntity.class));
    }

    @Test
    @DisplayName("Invariant 2: Rule Validation checks allowlist fields and rejects invalid ones")
    void testRuleValidation_AllowlistedFields() {
        ConditionNodeDto validCond = ConditionNodeDto.builder()
                .field("ticket.status")
                .conditionOperator("EQUALS")
                .value("OPEN")
                .build();

        AutomationActionDto validAction = AutomationActionDto.builder()
                .actionType("ADD_TAG")
                .parameters(Map.of("tag", "triaged"))
                .build();

        CreateRuleRequest validReq = CreateRuleRequest.builder()
                .name("Valid Rule")
                .triggerType("TICKET_CREATED")
                .conditions(validCond)
                .actions(List.of(validAction))
                .build();

        RuleValidationResultDto validRes = ruleValidator.validate(validReq);
        assertTrue(validRes.isValid());
        assertTrue(validRes.getErrors().isEmpty());

        // Invalid unallowlisted field
        ConditionNodeDto invalidCond = ConditionNodeDto.builder()
                .field("ticket.arbitraryDatabaseColumn")
                .conditionOperator("EQUALS")
                .value("MALICIOUS")
                .build();

        CreateRuleRequest invalidReq = CreateRuleRequest.builder()
                .name("Invalid Rule")
                .triggerType("TICKET_CREATED")
                .conditions(invalidCond)
                .actions(List.of(validAction))
                .build();

        RuleValidationResultDto invalidRes = ruleValidator.validate(invalidReq);
        assertFalse(invalidRes.isValid());
        assertTrue(invalidRes.getErrors().stream().anyMatch(e -> e.contains("unallowlisted field")));
    }

    @Test
    @DisplayName("Invariant 3: Rule Publication creates immutable version record and transitions to PUBLISHED")
    void testRulePublication_CreatesImmutableVersion() {
        AutomationRuleEntity draftRule = AutomationRuleEntity.builder()
                .ruleId("AUT-100")
                .companyId("ALL")
                .name("Urgent Triage")
                .triggerType("TICKET_CREATED")
                .priority(10)
                .conflictPolicy("STOP_AFTER_FIRST_MATCH")
                .executionMode("AUTOMATIC")
                .status("DRAFT")
                .currentVersion(1)
                .requiresApproval(false)
                .conditionsJson("{\"field\":\"ticket.urgency\",\"conditionOperator\":\"EQUALS\",\"value\":\"CRITICAL\"}")
                .actionsJson("[{\"actionType\":\"CHANGE_PRIORITY\",\"parameters\":{\"priority\":\"URGENT\"}}]")
                .createdById(2L)
                .createdByName("Manager")
                .build();

        when(ruleRepository.findByRuleId("AUT-100")).thenReturn(Optional.of(draftRule));
        when(ruleRepository.save(any(AutomationRuleEntity.class))).thenAnswer(i -> i.getArgument(0));

        PublishRuleRequest pubReq = PublishRuleRequest.builder()
                .changelogSummary("Initial release")
                .build();

        AutomationRuleDto published = ruleService.publishRule("AUT-100", pubReq, adminPrincipal);

        assertNotNull(published);
        assertEquals("PUBLISHED", published.getStatus());
        assertEquals(1, published.getCurrentVersion());
        verify(versionRepository).save(any(AutomationRuleVersionEntity.class));
        verify(ruleRepository).save(draftRule);
    }

    @Test
    @DisplayName("Invariant 4: Separation of Duties — Rule author cannot approve their own rule")
    void testSeparationOfDuties_AuthorCannotApprove() {
        AutomationRuleEntity rule = AutomationRuleEntity.builder()
                .ruleId("AUT-100")
                .createdById(2L) // Manager 2 created it
                .status("PENDING_APPROVAL")
                .currentVersion(1)
                .build();

        when(ruleRepository.findByRuleId("AUT-100")).thenReturn(Optional.of(rule));

        ReviewRuleRequest req = ReviewRuleRequest.builder()
                .decision("APPROVED")
                .comments("Self approval")
                .build();

        // Manager 2 tries to self-approve
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                ruleService.reviewRule("AUT-100", req, managerPrincipal));

        assertTrue(ex.getMessage().contains("Separation of duties violation"));
        verify(approvalRepository, never()).save(any());
    }

    @Test
    @DisplayName("Invariant 5: Deterministic Condition Evaluator handles combinators and operators")
    void testDeterministicConditionEvaluation() {
        TicketDto ticket = TicketDto.builder()
                .publicReference("TCK-999")
                .status("OPEN")
                .priority("HIGH")
                .channel("EMAIL")
                .tags(List.of("vip", "escalated"))
                .build();

        // Condition 1: status == OPEN AND priority == HIGH (matches)
        ConditionNodeDto andNode = ConditionNodeDto.builder()
                .operator("AND")
                .children(List.of(
                        ConditionNodeDto.builder().field("ticket.status").conditionOperator("EQUALS").value("OPEN").build(),
                        ConditionNodeDto.builder().field("ticket.priority").conditionOperator("EQUALS").value("HIGH").build()
                ))
                .build();
        assertTrue(conditionEvaluator.evaluate(andNode, ticket));

        // Condition 2: status == CLOSED OR channel == EMAIL (matches because channel is EMAIL)
        ConditionNodeDto orNode = ConditionNodeDto.builder()
                .operator("OR")
                .children(List.of(
                        ConditionNodeDto.builder().field("ticket.status").conditionOperator("EQUALS").value("CLOSED").build(),
                        ConditionNodeDto.builder().field("ticket.channel").conditionOperator("EQUALS").value("EMAIL").build()
                ))
                .build();
        assertTrue(conditionEvaluator.evaluate(orNode, ticket));

        // Condition 3: tags CONTAINS 'vip' (matches)
        ConditionNodeDto tagNode = ConditionNodeDto.builder()
                .field("ticket.tags")
                .conditionOperator("CONTAINS")
                .value("vip")
                .build();
        assertTrue(conditionEvaluator.evaluate(tagNode, ticket));

        // Condition 4: priority IN ('LOW', 'MEDIUM') (does not match)
        ConditionNodeDto inNode = ConditionNodeDto.builder()
                .field("ticket.priority")
                .conditionOperator("IN")
                .value("LOW, MEDIUM")
                .build();
        assertFalse(conditionEvaluator.evaluate(inNode, ticket));
    }

    @Test
    @DisplayName("Invariant 6: Dry-Run mode evaluates conditions and proposes actions without mutating business records")
    void testDryRun_NeverMutatesBusinessRecords() {
        AutomationRuleEntity rule = AutomationRuleEntity.builder()
                .ruleId("AUT-100")
                .companyId("ALL")
                .triggerType("TICKET_CREATED")
                .status("PUBLISHED")
                .currentVersion(1)
                .conditionsJson("{\"field\":\"ticket.status\",\"conditionOperator\":\"EQUALS\",\"value\":\"OPEN\"}")
                .actionsJson("[{\"actionType\":\"CHANGE_PRIORITY\",\"parameters\":{\"priority\":\"URGENT\"}}]")
                .build();

        TicketDto ticket = TicketDto.builder()
                .publicReference("TCK-101")
                .companyId("ALL")
                .status("OPEN")
                .build();

        when(ruleRepository.findByRuleId("AUT-100")).thenReturn(Optional.of(rule));
        when(ticketService.findTicketByReference("TCK-101")).thenReturn(Optional.of(ticket));

        ExecutionRequest dryRunReq = ExecutionRequest.builder()
                .targetEntityReference("TCK-101")
                .executionMode("DRY_RUN")
                .build();

        DryRunResultDto result = executionService.dryRun("AUT-100", dryRunReq, managerPrincipal);

        assertNotNull(result);
        assertTrue(result.isMatched());
        assertEquals(1, result.getProposedActions().size());
        assertEquals("CHANGE_PRIORITY", result.getProposedActions().get(0).getActionType());

        // Verify zero mutations to domain services
        verify(ticketService, never()).updateTicketClassification(any(), any(), anyLong(), any(), anyBoolean(), any());
        verify(noteService, never()).createInternalNote(any(), any(), anyLong(), any(), any(), any(), any());
        verify(executionRepository).save(any(AutomationExecutionEntity.class));
    }

    @Test
    @DisplayName("Invariant 7: Action Execution invokes canonical domain services")
    void testActionExecution_InvokesCanonicalServices() {
        AutomationRuleEntity rule = AutomationRuleEntity.builder()
                .ruleId("AUT-100")
                .companyId("ALL")
                .triggerType("TICKET_CREATED")
                .status("PUBLISHED")
                .currentVersion(1)
                .conditionsJson("{\"field\":\"ticket.status\",\"conditionOperator\":\"EQUALS\",\"value\":\"OPEN\"}")
                .actionsJson("[{\"actionType\":\"CHANGE_PRIORITY\",\"parameters\":{\"priority\":\"HIGH\"}},{\"actionType\":\"ADD_INTERNAL_NOTE\",\"parameters\":{\"noteText\":\"Automated triage note\"}}]")
                .build();

        TicketDto ticket = TicketDto.builder()
                .publicReference("TCK-101")
                .companyId("ALL")
                .status("OPEN")
                .build();

        when(ruleRepository.findByRuleId("AUT-100")).thenReturn(Optional.of(rule));
        when(ticketService.findTicketByReference("TCK-101")).thenReturn(Optional.of(ticket));
        when(executionRepository.save(any(AutomationExecutionEntity.class))).thenAnswer(i -> i.getArgument(0));

        ExecutionRequest req = ExecutionRequest.builder()
                .targetEntityReference("TCK-101")
                .executionMode("MANUAL_RUN")
                .build();

        ExecutionResultDto execRes = executionService.executeRule("AUT-100", req, managerPrincipal);

        assertNotNull(execRes);
        assertEquals("COMPLETED", execRes.getOverallOutcome());
        assertEquals("MATCHED", execRes.getEvaluationOutcome());
        assertEquals(2, execRes.getActionResults().size());

        // Verify canonical services were actually invoked
        verify(ticketService).updateTicketClassification(eq("TCK-101"), any(UpdateTicketClassificationRequest.class), anyLong(), any(), anyBoolean(), any());
        verify(noteService).createInternalNote(eq("TCK-101"), any(CreateInternalNoteRequest.class), anyLong(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Invariant 8: Conflict Policy STOP_AFTER_FIRST_MATCH stops subsequent rule evaluation")
    void testConflictPolicy_StopAfterFirstMatch() {
        AutomationRuleEntity rule1 = AutomationRuleEntity.builder()
                .ruleId("AUT-001")
                .priority(10)
                .conflictPolicy("STOP_AFTER_FIRST_MATCH")
                .triggerType("TICKET_CREATED")
                .status("PUBLISHED")
                .currentVersion(1)
                .conditionsJson("{\"field\":\"ticket.status\",\"conditionOperator\":\"EQUALS\",\"value\":\"OPEN\"}")
                .actionsJson("[{\"actionType\":\"ADD_TAG\",\"parameters\":{\"tag\":\"first\"}}]")
                .build();

        AutomationRuleEntity rule2 = AutomationRuleEntity.builder()
                .ruleId("AUT-002")
                .priority(20)
                .conflictPolicy("STOP_AFTER_FIRST_MATCH")
                .triggerType("TICKET_CREATED")
                .status("PUBLISHED")
                .currentVersion(1)
                .conditionsJson("{\"field\":\"ticket.status\",\"conditionOperator\":\"EQUALS\",\"value\":\"OPEN\"}")
                .actionsJson("[{\"actionType\":\"ADD_TAG\",\"parameters\":{\"tag\":\"second\"}}]")
                .build();

        TicketDto ticket = TicketDto.builder()
                .publicReference("TCK-101")
                .companyId("CMP-001")
                .status("OPEN")
                .build();

        when(ticketService.findTicketByReference("TCK-101")).thenReturn(Optional.of(ticket));
        when(ruleRepository.findActiveRulesForTrigger("CMP-001", "TICKET_CREATED")).thenReturn(List.of(rule1, rule2));
        when(executionRepository.save(any(AutomationExecutionEntity.class))).thenAnswer(i -> i.getArgument(0));

        List<ExecutionResultDto> results = executionService.processEvent("TICKET_CREATED", "EVT-1", "TCK-101", "CMP-001", "CORR-1", 1);

        assertNotNull(results);
        // Only Rule 1 should be executed because it matched and its conflict policy is STOP_AFTER_FIRST_MATCH
        assertEquals(1, results.size());
        assertEquals("AUT-001", results.get(0).getRuleId());
    }

    @Test
    @DisplayName("Invariant 9: Loop Prevention terminates event processing when recursion depth exceeds 5")
    void testLoopPrevention_MaxChainDepth() {
        List<ExecutionResultDto> results = executionService.processEvent("TICKET_CREATED", "EVT-1", "TCK-101", "CMP-001", "CORR-1", 6);
        assertNotNull(results);
        assertTrue(results.isEmpty(), "Chain depth > 5 must immediately terminate without evaluating rules");
        verify(ruleRepository, never()).findActiveRulesForTrigger(any(), any());
    }

    @Test
    @DisplayName("Invariant 10: Tenant Isolation blocks execution when rule company mismatches target ticket")
    void testTenantIsolation_CrossCompanyBlocked() {
        AutomationRuleEntity companyRule = AutomationRuleEntity.builder()
                .ruleId("AUT-100")
                .companyId("COMPANY-A")
                .triggerType("TICKET_CREATED")
                .status("PUBLISHED")
                .currentVersion(1)
                .build();

        TicketDto ticketCompanyB = TicketDto.builder()
                .publicReference("TCK-101")
                .companyId("COMPANY-B")
                .build();

        when(ruleRepository.findByRuleId("AUT-100")).thenReturn(Optional.of(companyRule));
        when(ticketService.findTicketByReference("TCK-101")).thenReturn(Optional.of(ticketCompanyB));

        ExecutionRequest req = ExecutionRequest.builder()
                .targetEntityReference("TCK-101")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                executionService.executeRule("AUT-100", req, managerPrincipal));

        assertTrue(ex.getMessage().contains("Tenant scope mismatch"));
    }

    @Test
    @DisplayName("Invariant 11: Rule Pause and Resume transitions status between PUBLISHED and PAUSED")
    void testRulePauseAndResume() {
        AutomationRuleEntity rule = AutomationRuleEntity.builder()
                .ruleId("AUT-100")
                .status("PUBLISHED")
                .build();

        when(ruleRepository.findByRuleId("AUT-100")).thenReturn(Optional.of(rule));
        when(ruleRepository.save(any(AutomationRuleEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Pause
        AutomationRuleDto paused = ruleService.pauseRule("AUT-100", managerPrincipal);
        assertEquals("PAUSED", paused.getStatus());

        // Resume
        AutomationRuleDto resumed = ruleService.resumeRule("AUT-100", managerPrincipal);
        assertEquals("PUBLISHED", resumed.getStatus());
    }

    @Test
    @DisplayName("Invariant 12: Auditor Zero-Mutation Guard permits read access and blocks all mutating actions")
    void testAuditorZeroMutationGuard() {
        // Read access permitted
        assertTrue(securityEvaluator.canViewAutomationRules(auditorPrincipal));
        assertTrue(securityEvaluator.canViewAutomationExecutions(auditorPrincipal));

        // All mutating actions strictly blocked for Auditor
        assertFalse(securityEvaluator.canCreateAutomationRule(auditorPrincipal));
        assertFalse(securityEvaluator.canPublishAutomationRule(auditorPrincipal));
        assertFalse(securityEvaluator.canApproveAutomationRule(auditorPrincipal));
        assertFalse(securityEvaluator.canExecuteAutomationRule(auditorPrincipal));
    }
}
