package com.hyrrapp.notification.automation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.controller.AdminNotificationAutomationController;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.service.BackgroundJobSchedulerService;
import com.hyrrapp.notification.service.NotificationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Module 33: Comprehensive Automated Verification Suite for Notification Automation Engine,
 * Event Triggers, Declarative Rule Evaluation, and Scheduled Workflows.
 */
@ExtendWith(MockitoExtension.class)
class Module33NotificationAutomationEngineAndWorkflowsTest {

    @Mock
    private NotificationAutomationRuleRepository ruleRepository;

    @Mock
    private NotificationAutomationExecutionRepository executionRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private ObjectProvider<BackgroundJobSchedulerService> schedulerServiceProvider;

    private AutomationRuleValidator ruleValidator;
    private AutomationConditionEvaluator conditionEvaluator;
    private NotificationAutomationEngine automationEngine;
    private NotificationAutomationRuleServiceImpl ruleService;
    private NotificationScheduledWorkflowManager scheduledWorkflowManager;
    private AdminNotificationAutomationController automationController;
    private ObjectMapper objectMapper;

    private static final Long TENANT_ID = 1001L;

    @BeforeEach
    void setUp() {
        InternalTenantContext.setTenantId(TENANT_ID);
        objectMapper = new ObjectMapper();
        ruleValidator = new AutomationRuleValidator();
        conditionEvaluator = new AutomationConditionEvaluator();

        automationEngine = new NotificationAutomationEngine(
                ruleRepository,
                executionRepository,
                conditionEvaluator,
                notificationService,
                schedulerServiceProvider,
                objectMapper
        );

        ruleService = new NotificationAutomationRuleServiceImpl(
                ruleRepository,
                executionRepository,
                ruleValidator,
                conditionEvaluator,
                objectMapper
        );

        scheduledWorkflowManager = new NotificationScheduledWorkflowManager(
                ruleRepository,
                executionRepository,
                automationEngine
        );

        automationController = new AdminNotificationAutomationController(
                ruleService,
                scheduledWorkflowManager
        );
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    // =========================================================================
    // 1. Rule Validation & Security Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Rule Validation & Security Rules")
    class RuleValidationTests {

        @Test
        @DisplayName("Valid rule definition passes validation successfully")
        void testValidateRule_validRulePasses() {
            List<AutomationCondition> conditions = List.of(
                    AutomationCondition.builder()
                            .field("status")
                            .operator(ConditionOperator.EQUALS)
                            .value("SUBMITTED")
                            .build()
            );

            List<AutomationAction> actions = List.of(
                    AutomationAction.builder()
                            .actionType(ActionType.DISPATCH_NOTIFICATION)
                            .notificationType(NotificationType.APPLICATION_CREATED)
                            .title("New Application Received")
                            .build()
            );

            ruleValidator.validateRule(
                    "rule-app-submitted-v1",
                    "Application Submitted Auto Alert",
                    RuleTriggerType.RECRUITMENT_APPLICATION_EVENT,
                    conditions,
                    actions,
                    null
            );
        }

        @Test
        @DisplayName("Malformed ruleKey with illegal characters is rejected")
        void testValidateRule_invalidKeyRejected() {
            List<AutomationAction> actions = List.of(
                    AutomationAction.builder().actionType(ActionType.DISPATCH_NOTIFICATION).title("Test").build()
            );

            assertThatThrownBy(() -> ruleValidator.validateRule(
                    "invalid rule key with spaces!",
                    "Rule Name",
                    RuleTriggerType.DOMAIN_EVENT,
                    Collections.emptyList(),
                    actions,
                    null
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Invalid ruleKey");
        }

        @Test
        @DisplayName("Excessive condition depth (>5 levels) is rejected")
        void testValidateRule_excessiveDepthRejected() {
            // Build 6 nested levels
            AutomationCondition level6 = AutomationCondition.builder().field("a").operator(ConditionOperator.EXISTS).build();
            AutomationCondition level5 = AutomationCondition.builder().nestedConditions(List.of(level6)).build();
            AutomationCondition level4 = AutomationCondition.builder().nestedConditions(List.of(level5)).build();
            AutomationCondition level3 = AutomationCondition.builder().nestedConditions(List.of(level4)).build();
            AutomationCondition level2 = AutomationCondition.builder().nestedConditions(List.of(level3)).build();
            AutomationCondition level1 = AutomationCondition.builder().nestedConditions(List.of(level2)).build();

            List<AutomationAction> actions = List.of(
                    AutomationAction.builder().actionType(ActionType.DISPATCH_NOTIFICATION).title("Test").build()
            );

            assertThatThrownBy(() -> ruleValidator.validateRule(
                    "deep-rule",
                    "Deep Rule",
                    RuleTriggerType.DOMAIN_EVENT,
                    List.of(level1),
                    actions,
                    null
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("depth exceeds maximum permitted depth");
        }

        @Test
        @DisplayName("Invalid field name with script injection or SQL injection is rejected")
        void testValidateRule_scriptInjectionFieldRejected() {
            List<AutomationCondition> conditions = List.of(
                    AutomationCondition.builder()
                            .field("<script>alert(1)</script>")
                            .operator(ConditionOperator.EQUALS)
                            .value("test")
                            .build()
            );

            List<AutomationAction> actions = List.of(
                    AutomationAction.builder().actionType(ActionType.DISPATCH_NOTIFICATION).title("Test").build()
            );

            assertThatThrownBy(() -> ruleValidator.validateRule(
                    "safe-key",
                    "Safe Rule",
                    RuleTriggerType.DOMAIN_EVENT,
                    conditions,
                    actions,
                    null
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Invalid condition field name");
        }

        @Test
        @DisplayName("Rule without any action is rejected")
        void testValidateRule_emptyActionsRejected() {
            assertThatThrownBy(() -> ruleValidator.validateRule(
                    "empty-action-rule",
                    "Rule Without Actions",
                    RuleTriggerType.DOMAIN_EVENT,
                    Collections.emptyList(),
                    Collections.emptyList(),
                    null
            )).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("must define at least one approved action");
        }
    }

    // =========================================================================
    // 2. Declarative Condition Evaluator Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Declarative Condition Evaluation")
    class ConditionEvaluatorTests {

        @Test
        @DisplayName("String equality and inequality operators evaluate correctly")
        void testEvaluate_stringEquality() {
            Map<String, Object> payload = Map.of("stage", "TECHNICAL_INTERVIEW", "status", "PASSED");

            List<AutomationCondition> conditions = List.of(
                    AutomationCondition.builder().field("stage").operator(ConditionOperator.EQUALS).value("TECHNICAL_INTERVIEW").build(),
                    AutomationCondition.builder().field("status").operator(ConditionOperator.NOT_EQUALS).value("FAILED").build()
            );

            assertThat(conditionEvaluator.evaluate(conditions, payload)).isTrue();

            List<AutomationCondition> failingConditions = List.of(
                    AutomationCondition.builder().field("stage").operator(ConditionOperator.EQUALS).value("HR_INTERVIEW").build()
            );

            assertThat(conditionEvaluator.evaluate(failingConditions, payload)).isFalse();
        }

        @Test
        @DisplayName("IN and NOT_IN operators evaluate correctly against collections and CSV")
        void testEvaluate_inOperator() {
            Map<String, Object> payload = Map.of("role", "SENIOR_ENGINEER");

            List<AutomationCondition> inCondition = List.of(
                    AutomationCondition.builder().field("role").operator(ConditionOperator.IN).value(List.of("STAFF_ENGINEER", "SENIOR_ENGINEER")).build()
            );
            assertThat(conditionEvaluator.evaluate(inCondition, payload)).isTrue();

            List<AutomationCondition> notInCondition = List.of(
                    AutomationCondition.builder().field("role").operator(ConditionOperator.NOT_IN).value("INTERN,JUNIOR_ENGINEER").build()
            );
            assertThat(conditionEvaluator.evaluate(notInCondition, payload)).isTrue();
        }

        @Test
        @DisplayName("Numeric comparison operators evaluate correctly")
        void testEvaluate_numericComparisons() {
            Map<String, Object> payload = Map.of("score", 85, "yearsExperience", 4);

            List<AutomationCondition> conditions = List.of(
                    AutomationCondition.builder().field("score").operator(ConditionOperator.GREATER_THAN).value(80).build(),
                    AutomationCondition.builder().field("yearsExperience").operator(ConditionOperator.GREATER_OR_EQUAL).value(3).build()
            );

            assertThat(conditionEvaluator.evaluate(conditions, payload)).isTrue();
        }

        @Test
        @DisplayName("CONTAINS and EXISTS operators evaluate correctly")
        void testEvaluate_containsAndExists() {
            Map<String, Object> payload = Map.of("email", "john.doe@company.com");

            List<AutomationCondition> conditions = List.of(
                    AutomationCondition.builder().field("email").operator(ConditionOperator.CONTAINS).value("@company.com").build(),
                    AutomationCondition.builder().field("email").operator(ConditionOperator.EXISTS).build(),
                    AutomationCondition.builder().field("phone").operator(ConditionOperator.NOT_EXISTS).build()
            );

            assertThat(conditionEvaluator.evaluate(conditions, payload)).isTrue();
        }

        @Test
        @DisplayName("Disjunctive OR combination evaluates correctly")
        void testEvaluate_orCombinator() {
            Map<String, Object> payload = Map.of("tier", "ENTERPRISE", "region", "APAC");

            List<AutomationCondition> conditions = List.of(
                    AutomationCondition.builder().field("tier").operator(ConditionOperator.EQUALS).value("STARTUP").combinator(ConditionCombinator.OR).build(),
                    AutomationCondition.builder().field("tier").operator(ConditionOperator.EQUALS).value("ENTERPRISE").combinator(ConditionCombinator.OR).build()
            );

            assertThat(conditionEvaluator.evaluate(conditions, payload)).isTrue();
        }
    }

    // =========================================================================
    // 3. Event-Triggered Automation Engine Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Event-Triggered Execution & Deduplication")
    class AutomationEngineTests {

        @Test
        @DisplayName("Matching event triggers notification dispatch action through NotificationService")
        void testProcessEvent_matchingEventExecutesAction() throws Exception {
            String conditionsJson = objectMapper.writeValueAsString(List.of(
                    AutomationCondition.builder().field("status").operator(ConditionOperator.EQUALS).value("SHORTLISTED").build()
            ));

            String actionsJson = objectMapper.writeValueAsString(List.of(
                    AutomationAction.builder()
                            .actionType(ActionType.DISPATCH_NOTIFICATION)
                            .notificationType(NotificationType.APPLICATION_STATUS_CHANGED)
                            .title("Application Shortlisted: {candidateName}")
                            .message("Congratulations {candidateName}, your application has been shortlisted.")
                            .priority(NotificationPriority.HIGH)
                            .targetChannel(NotificationChannel.IN_APP)
                            .recipientUserIdField("candidateId")
                            .recipientEmailField("candidateEmail")
                            .build()
            ));

            NotificationAutomationRule rule = NotificationAutomationRule.builder()
                    .id(10L)
                    .ruleKey("rule-shortlist-alert")
                    .ruleName("Shortlist Alert")
                    .tenantId(TENANT_ID)
                    .version(1)
                    .status(RuleStatus.ACTIVE)
                    .triggerType(RuleTriggerType.RECRUITMENT_APPLICATION_EVENT)
                    .triggerEventType("application.shortlisted")
                    .conditionsJson(conditionsJson)
                    .actionsJson(actionsJson)
                    .build();

            when(ruleRepository.findActiveRulesForEvent("application.shortlisted", TENANT_ID))
                    .thenReturn(List.of(rule));
            when(executionRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
            when(executionRepository.save(any(NotificationAutomationExecution.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            Map<String, Object> payload = Map.of(
                    "status", "SHORTLISTED",
                    "candidateId", 4001L,
                    "candidateName", "Alice Developer",
                    "candidateEmail", "alice@example.com"
            );

            List<NotificationAutomationExecution> executions = automationEngine.processEvent(
                    "application.shortlisted",
                    "evt-app-1",
                    TENANT_ID,
                    4001L,
                    "alice@example.com",
                    payload,
                    "corr-abc"
            );

            assertThat(executions).hasSize(1);
            assertThat(executions.get(0).getStatus()).isEqualTo(ExecutionStatus.COMPLETED);
            assertThat(executions.get(0).getActionsExecutedCount()).isEqualTo(1);

            ArgumentCaptor<CreateNotificationCommand> cmdCaptor = ArgumentCaptor.forClass(CreateNotificationCommand.class);
            verify(notificationService).createNotification(cmdCaptor.capture());

            CreateNotificationCommand captured = cmdCaptor.getValue();
            assertThat(captured.getUserId()).isEqualTo(4001L);
            assertThat(captured.getTitle()).isEqualTo("Application Shortlisted: Alice Developer");
            assertThat(captured.getMessage()).contains("Alice Developer");
            assertThat(captured.getRequestedPriority()).isEqualTo(NotificationPriority.HIGH);
            assertThat(captured.getChannel()).isEqualTo(NotificationChannel.IN_APP);
        }

        @Test
        @DisplayName("Non-matching event does not execute actions and records SKIPPED status")
        void testProcessEvent_nonMatchingEventSkipped() throws Exception {
            String conditionsJson = objectMapper.writeValueAsString(List.of(
                    AutomationCondition.builder().field("status").operator(ConditionOperator.EQUALS).value("HIRED").build()
            ));

            String actionsJson = objectMapper.writeValueAsString(List.of(
                    AutomationAction.builder().actionType(ActionType.DISPATCH_NOTIFICATION).title("Hired").build()
            ));

            NotificationAutomationRule rule = NotificationAutomationRule.builder()
                    .id(11L)
                    .ruleKey("rule-hired")
                    .tenantId(TENANT_ID)
                    .version(1)
                    .status(RuleStatus.ACTIVE)
                    .conditionsJson(conditionsJson)
                    .actionsJson(actionsJson)
                    .build();

            when(ruleRepository.findActiveRulesForEvent("application.updated", TENANT_ID))
                    .thenReturn(List.of(rule));
            when(executionRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
            when(executionRepository.save(any(NotificationAutomationExecution.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            Map<String, Object> payload = Map.of("status", "REJECTED");

            List<NotificationAutomationExecution> executions = automationEngine.processEvent(
                    "application.updated",
                    "evt-app-2",
                    TENANT_ID,
                    4002L,
                    null,
                    payload,
                    "corr-xyz"
            );

            assertThat(executions).hasSize(1);
            assertThat(executions.get(0).getStatus()).isEqualTo(ExecutionStatus.SKIPPED);
            verify(notificationService, never()).createNotification(any());
        }

        @Test
        @DisplayName("Duplicate event with identical idempotencyKey is skipped without re-execution")
        void testProcessEvent_duplicateEventSkipped() {
            NotificationAutomationRule rule = NotificationAutomationRule.builder()
                    .id(12L)
                    .ruleKey("rule-dedup")
                    .tenantId(TENANT_ID)
                    .version(1)
                    .status(RuleStatus.ACTIVE)
                    .conditionsJson("[]")
                    .actionsJson("[]")
                    .build();

            when(ruleRepository.findActiveRulesForEvent("test.event", TENANT_ID)).thenReturn(List.of(rule));

            NotificationAutomationExecution existing = NotificationAutomationExecution.builder()
                    .executionId("exec-prev-1")
                    .status(ExecutionStatus.COMPLETED)
                    .build();

            when(executionRepository.findByIdempotencyKey(contains("rule-dedup-v1-evt-repeat-1")))
                    .thenReturn(Optional.of(existing));

            List<NotificationAutomationExecution> executions = automationEngine.processEvent(
                    "test.event",
                    "evt-repeat-1",
                    TENANT_ID,
                    1L,
                    null,
                    Map.of(),
                    null
            );

            assertThat(executions).isEmpty();
            verify(notificationService, never()).createNotification(any());
        }
    }

    // =========================================================================
    // 4. Scheduled Workflow Manager Tests
    // =========================================================================
    @Nested
    @DisplayName("4. Scheduled Workflow Management")
    class ScheduledWorkflowTests {

        @Test
        @DisplayName("Scheduling a workflow converts local timezone to UTC and saves PENDING execution")
        void testScheduleWorkflow_createsPendingExecution() {
            NotificationAutomationRule rule = NotificationAutomationRule.builder()
                    .id(50L)
                    .ruleKey("rule-scheduled-digest")
                    .version(2)
                    .tenantId(TENANT_ID)
                    .triggerEventType("scheduled.digest")
                    .build();

            when(ruleRepository.findById(50L)).thenReturn(Optional.of(rule));
            when(executionRepository.save(any(NotificationAutomationExecution.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            LocalDateTime scheduledLocal = LocalDateTime.of(2026, 11, 1, 10, 0); // 10:00 AM New York time
            ScheduleWorkflowRequest request = ScheduleWorkflowRequest.builder()
                    .ruleId(50L)
                    .scheduledTime(scheduledLocal)
                    .timeZone("America/New_York")
                    .correlationId("sched-corr-1")
                    .build();

            AutomationExecutionResponse response = scheduledWorkflowManager.scheduleWorkflow(request, TENANT_ID);

            assertThat(response).isNotNull();
            assertThat(response.getRuleKey()).isEqualTo("rule-scheduled-digest");
            assertThat(response.getStatus()).isEqualTo(ExecutionStatus.PENDING);
            // New York is UTC-4 in daylight / UTC-5 standard; 10:00 NY -> 14:00 or 15:00 UTC
            assertThat(response.getScheduledTime()).isNotNull();
            assertThat(response.getScheduledTime()).isNotEqualTo(scheduledLocal);
        }

        @Test
        @DisplayName("Due scheduled workflows are executed and updated to COMPLETED")
        void testProcessDueScheduledWorkflows_executesDue() {
            NotificationAutomationExecution due = NotificationAutomationExecution.builder()
                    .executionId("exec-due-1")
                    .ruleId(50L)
                    .ruleKey("rule-due")
                    .ruleVersion(1)
                    .tenantId(TENANT_ID)
                    .triggerEventType("cron.daily")
                    .status(ExecutionStatus.PENDING)
                    .scheduledTime(LocalDateTime.now().minusMinutes(5))
                    .build();

            when(executionRepository.findPendingScheduledExecutions(any(LocalDateTime.class), any()))
                    .thenReturn(List.of(due));
            when(ruleRepository.findActiveRulesForEvent(eq("cron.daily"), eq(TENANT_ID)))
                    .thenReturn(Collections.emptyList());

            int processed = scheduledWorkflowManager.processDueScheduledWorkflows();

            assertThat(processed).isEqualTo(1);
            assertThat(due.getStatus()).isEqualTo(ExecutionStatus.COMPLETED);
            assertThat(due.getCompletedAt()).isNotNull();
            verify(executionRepository).save(due);
        }

        @Test
        @DisplayName("Cancelling scheduled workflow marks status as CANCELLED")
        void testCancelScheduledWorkflow_success() {
            NotificationAutomationExecution execution = NotificationAutomationExecution.builder()
                    .executionId("exec-cancel-1")
                    .tenantId(TENANT_ID)
                    .status(ExecutionStatus.PENDING)
                    .build();

            when(executionRepository.findByExecutionId("exec-cancel-1")).thenReturn(Optional.of(execution));

            scheduledWorkflowManager.cancelScheduledWorkflow("exec-cancel-1", TENANT_ID);

            assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.CANCELLED);
            assertThat(execution.getCompletedAt()).isNotNull();
            verify(executionRepository).save(execution);
        }
    }

    // =========================================================================
    // 5. Rule Lifecycle, Versioning & Tenant Isolation Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Rule Lifecycle, Versioning & Tenant Isolation")
    class RuleLifecycleAndTenantTests {

        @Test
        @DisplayName("Updating a rule increments version and preserves auditability")
        void testUpdateRule_incrementsVersion() {
            NotificationAutomationRule existing = NotificationAutomationRule.builder()
                    .id(80L)
                    .ruleKey("rule-update-test")
                    .ruleName("Old Name")
                    .version(1)
                    .tenantId(TENANT_ID)
                    .conditionsJson("[]")
                    .actionsJson("[]")
                    .build();

            when(ruleRepository.findById(80L)).thenReturn(Optional.of(existing));
            when(ruleRepository.save(any(NotificationAutomationRule.class))).thenAnswer(inv -> inv.getArgument(0));

            UpdateAutomationRuleRequest updateReq = UpdateAutomationRuleRequest.builder()
                    .ruleName("Updated Name")
                    .description("Updated description")
                    .build();

            AutomationRuleResponse response = ruleService.updateRule(80L, updateReq, TENANT_ID);

            assertThat(response.getVersion()).isEqualTo(2);
            assertThat(response.getRuleName()).isEqualTo("Updated Name");
            assertThat(existing.getVersion()).isEqualTo(2);
        }

        @Test
        @DisplayName("Cross-tenant rule access is rejected with AccessDeniedException")
        void testTenantIsolation_crossTenantRejected() {
            NotificationAutomationRule otherTenantRule = NotificationAutomationRule.builder()
                    .id(81L)
                    .tenantId(8888L) // Owned by company 8888
                    .build();

            when(ruleRepository.findById(81L)).thenReturn(Optional.of(otherTenantRule));

            assertThatThrownBy(() -> ruleService.getRuleById(81L, TENANT_ID))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Tenant isolation violation");
        }

        @Test
        @DisplayName("Dry-run testRule evaluates conditions without executing side effects")
        void testRuleDryRun_evaluatesWithoutSideEffects() throws Exception {
            String conditionsJson = objectMapper.writeValueAsString(List.of(
                    AutomationCondition.builder().field("plan").operator(ConditionOperator.EQUALS).value("ENTERPRISE").build()
            ));

            String actionsJson = objectMapper.writeValueAsString(List.of(
                    AutomationAction.builder()
                            .actionType(ActionType.DISPATCH_NOTIFICATION)
                            .title("Enterprise Feature Available")
                            .build()
            ));

            NotificationAutomationRule rule = NotificationAutomationRule.builder()
                    .id(82L)
                    .ruleKey("rule-plan-check")
                    .version(1)
                    .tenantId(TENANT_ID)
                    .conditionsJson(conditionsJson)
                    .actionsJson(actionsJson)
                    .build();

            when(ruleRepository.findById(82L)).thenReturn(Optional.of(rule));

            RuleEvaluationTestRequest testReq = RuleEvaluationTestRequest.builder()
                    .samplePayload(Map.of("plan", "ENTERPRISE"))
                    .build();

            RuleEvaluationTestResponse response = ruleService.testRule(82L, testReq, TENANT_ID);

            assertThat(response.isConditionMatched()).isTrue();
            assertThat(response.getWouldExecuteActions()).hasSize(1);
            assertThat(response.getWouldExecuteActions().get(0).getTitle()).isEqualTo("Enterprise Feature Available");

            // Verify no notifications were dispatched and no execution records were saved
            verify(notificationService, never()).createNotification(any());
            verify(executionRepository, never()).save(any());
        }
    }
}

