package com.hyrrapp.modules.automation.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.dto.AutomationRuleRequest;
import com.hyrrapp.modules.automation.dto.AutomationRuleResponse;
import com.hyrrapp.modules.automation.dto.AutomationStatsDto;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.mapper.AutomationMapper;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.service.AutomationAdminService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutomationAdminServiceImpl implements AutomationAdminService {

    private final AutomationRuleRepository automationRuleRepository;
    private final AutomationExecutionRepository automationExecutionRepository;
    private final JdbcTemplate jdbcTemplate;

    @PostConstruct
    @Transactional
    public void initDefaultData() {
        try {
            if (jdbcTemplate != null) {
                try {
                    jdbcTemplate.execute("ALTER TABLE automation_executions DROP CONSTRAINT IF EXISTS automation_executions_action_type_check");
                    jdbcTemplate.execute("ALTER TABLE automation_executions DROP CONSTRAINT IF EXISTS automation_executions_status_check");
                    jdbcTemplate.execute("ALTER TABLE automation_rules DROP CONSTRAINT IF EXISTS automation_rules_action_type_check");
                    jdbcTemplate.execute("ALTER TABLE automation_rules DROP CONSTRAINT IF EXISTS automation_rules_event_type_check");
                } catch (Exception ex) {
                    log.debug("Could not drop automation enum check constraints: {}", ex.getMessage());
                }
            }

            // Do not seed fictional global automations. Workflows are created explicitly
            // through the authenticated /api/v1/workflows API.
            if (automationRuleRepository.count() == 0 && isDefaultDataSeedingEnabled()) {
                AutomationRule r1 = AutomationRule.builder()
                        .name("Auto-Suspend Flagged Spam Accounts")
                        .description("Suspend accounts with multiple spam reports")
                        .eventType(EventType.APPLICATION_STATUS_CHANGED)
                        .actionType(ActionType.SUSPEND_ACCOUNT)
                        .enabled(true)
                        .priority(1)
                        .module("Moderation")
                        .ruleType("Account Security")
                        .priorityStr("High")
                        .triggerEvent("USER_REPORTED_3X")
                        .triggerMode("instant")
                        .scope("GLOBAL")
                        .status("Active")
                        .executions(142)
                        .successRate("100%")
                        .build();

                AutomationRule r2 = AutomationRule.builder()
                        .name("Auto-Notify Owner on Company Approval")
                        .description("Send notification email to company owner")
                        .eventType(EventType.APPLICATION_STATUS_CHANGED)
                        .actionType(ActionType.SEND_EMAIL)
                        .enabled(true)
                        .priority(2)
                        .module("Companies")
                        .ruleType("Email Notification")
                        .priorityStr("High")
                        .triggerEvent("COMPANY_APPROVED")
                        .triggerMode("instant")
                        .scope("GLOBAL")
                        .status("Active")
                        .executions(68)
                        .successRate("100%")
                        .build();

                AutomationRule r3 = AutomationRule.builder()
                        .name("Flag Inappropriate Content")
                        .description("Auto-flag explicit content in applications")
                        .eventType(EventType.APPLICATION_STATUS_CHANGED)
                        .actionType(ActionType.CREATE_MODERATION_REPORT)
                        .enabled(true)
                        .priority(3)
                        .module("Applications")
                        .ruleType("Content Filter")
                        .priorityStr("Medium")
                        .triggerEvent("CONTENT_FLAGGED")
                        .triggerMode("instant")
                        .scope("GLOBAL")
                        .status("Active")
                        .executions(24)
                        .successRate("100%")
                        .build();

                AutomationRule r4 = AutomationRule.builder()
                        .name("Notify Admin on Multiple Failed Logins")
                        .description("Alert administrators on suspicious login attempts")
                        .eventType(EventType.APPLICATION_STATUS_CHANGED)
                        .actionType(ActionType.SEND_NOTIFICATION)
                        .enabled(false)
                        .priority(4)
                        .module("Security")
                        .ruleType("Alert Workflow")
                        .priorityStr("High")
                        .triggerEvent("FAILED_LOGIN_5X")
                        .triggerMode("instant")
                        .scope("GLOBAL")
                        .status("Disabled")
                        .executions(3)
                        .successRate("66%")
                        .build();

                AutomationRule r5 = AutomationRule.builder()
                        .name("Auto-Reject Incomplete Applications")
                        .description("Reject applications missing required fields")
                        .eventType(EventType.APPLICATION_STATUS_CHANGED)
                        .actionType(ActionType.REJECT_APPLICATION)
                        .enabled(true)
                        .priority(5)
                        .module("Applications")
                        .ruleType("Application Filter")
                        .priorityStr("Medium")
                        .triggerEvent("APPLICATION_INCOMPLETE")
                        .triggerMode("instant")
                        .scope("GLOBAL")
                        .status("Active")
                        .executions(89)
                        .successRate("100%")
                        .build();

                AutomationRule r6 = AutomationRule.builder()
                        .name("Escalate High-Risk Users")
                        .description("Create review task for high-risk users")
                        .eventType(EventType.APPLICATION_STATUS_CHANGED)
                        .actionType(ActionType.CREATE_REVIEW_TASK)
                        .enabled(true)
                        .priority(6)
                        .module("Security")
                        .ruleType("Risk Escalation")
                        .priorityStr("High")
                        .triggerEvent("RISK_SCORE_HIGH")
                        .triggerMode("instant")
                        .scope("GLOBAL")
                        .status("Active")
                        .executions(12)
                        .successRate("100%")
                        .build();

                AutomationRule r7 = AutomationRule.builder()
                        .name("Send Interview Reminders")
                        .description("Automated reminders before interview time")
                        .eventType(EventType.APPLICATION_STATUS_CHANGED)
                        .actionType(ActionType.SEND_EMAIL)
                        .enabled(true)
                        .priority(7)
                        .module("Interviews")
                        .ruleType("Email Reminder")
                        .priorityStr("Medium")
                        .triggerEvent("INTERVIEW_SCHEDULED")
                        .triggerMode("delayed")
                        .scope("GLOBAL")
                        .status("Active")
                        .executions(156)
                        .successRate("99%")
                        .build();

                AutomationRule r8 = AutomationRule.builder()
                        .name("Auto-Close Old Reports")
                        .description("Close low-severity reports after 30 days")
                        .eventType(EventType.APPLICATION_STATUS_CHANGED)
                        .actionType(ActionType.CLOSE_REPORT)
                        .enabled(false)
                        .priority(8)
                        .module("Reports")
                        .ruleType("Cleanup Workflow")
                        .priorityStr("Low")
                        .triggerEvent("REPORT_AGE_30D")
                        .triggerMode("scheduled")
                        .scope("GLOBAL")
                        .status("Disabled")
                        .executions(5)
                        .successRate("100%")
                        .build();

                automationRuleRepository.saveAll(Arrays.asList(r1, r2, r3, r4, r5, r6, r7, r8));
                log.info("Initialized default Automation Rules into database.");
            }

            if (automationExecutionRepository.count() == 0 && isDefaultDataSeedingEnabled()) {
                List<AutomationRule> rules = automationRuleRepository.findAll();
                Long rule1Id = rules.size() > 0 ? rules.get(0).getId() : 1L;
                Long rule2Id = rules.size() > 1 ? rules.get(1).getId() : 2L;
                Long rule3Id = rules.size() > 2 ? rules.get(2).getId() : 3L;

                AutomationExecution e1 = AutomationExecution.builder()
                        .eventId("evt_stage_001")
                        .ruleId(rule1Id)
                        .actionType(ActionType.SEND_EMAIL)
                        .userId(1L)
                        .status(ExecutionStatus.SUCCESS)
                        .attemptCount(1)
                        .startedAt(LocalDateTime.now().minusHours(2))
                        .completedAt(LocalDateTime.now().minusHours(2))
                        .build();

                AutomationExecution e2 = AutomationExecution.builder()
                        .eventId("evt_interview_002")
                        .ruleId(rule2Id)
                        .actionType(ActionType.UPDATE_APPLICATION_STATUS)
                        .userId(1L)
                        .status(ExecutionStatus.SUCCESS)
                        .attemptCount(1)
                        .startedAt(LocalDateTime.now().minusHours(5))
                        .completedAt(LocalDateTime.now().minusHours(5))
                        .build();

                AutomationExecution e3 = AutomationExecution.builder()
                        .eventId("evt_sched_010")
                        .ruleId(rule3Id)
                        .actionType(ActionType.SEND_NOTIFICATION)
                        .userId(1L)
                        .status(ExecutionStatus.FAILED)
                        .attemptCount(3)
                        .startedAt(LocalDateTime.now().minusDays(1))
                        .completedAt(LocalDateTime.now().minusDays(1))
                        .failureReason("Gateway Timeout")
                        .build();

                automationExecutionRepository.saveAll(Arrays.asList(e1, e2, e3));
                log.info("Initialized default Automation Executions into database.");
            }
        } catch (Exception e) {
            log.error("Error initializing default automation data: {}", e.getMessage(), e);
        }
    }

    private boolean isDefaultDataSeedingEnabled() {
        return false;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AutomationRuleResponse> getAllRules() {
        List<AutomationRule> rules = automationRuleRepository.findAllByOrderByPriorityAscIdAsc();
        return AutomationMapper.toRuleResponseList(rules);
    }

    @Override
    @Transactional(readOnly = true)
    public AutomationRuleResponse getRuleById(Long id) {
        AutomationRule rule = automationRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AutomationRule not found with id: " + id));
        return AutomationMapper.toRuleResponse(rule);
    }

    @Override
    @Transactional
    public AutomationRuleResponse createRule(AutomationRuleRequest request) {
        if (request == null) {
            throw new BadRequestException("AutomationRuleRequest is required");
        }

        String statusStr = request.getStatus();
        if (statusStr == null || statusStr.isBlank()) {
            statusStr = (request.getEnabled() != null && request.getEnabled()) ? "Active" : "Paused";
        }

        AutomationRule rule = AutomationRule.builder()
                .name(request.getName())
                .description(request.getDescription())
                .eventType(request.getEventType())
                .actionType(request.getActionType())
                .enabled("Active".equalsIgnoreCase(statusStr))
                .priority(request.getPriority() != null ? request.getPriority() : 10)
                .conditions(request.getConditions())
                .actionConfig(request.getActionConfig())
                .module(request.getModule() != null ? request.getModule() : "System")
                .ruleType(request.getRuleType() != null ? request.getRuleType() : "Notification Workflow")
                .priorityStr(request.getPriorityStr() != null ? request.getPriorityStr() : "Medium")
                .triggerEvent(request.getTriggerEvent() != null ? request.getTriggerEvent() : request.getEventType().name())
                .triggerMode(request.getTriggerMode() != null ? request.getTriggerMode() : "instant")
                .scope(request.getScope() != null ? request.getScope() : "GLOBAL")
                .delayMinutes(request.getDelayMinutes() != null ? request.getDelayMinutes() : 0)
                .conditionStrategy(request.getConditionStrategy() != null ? request.getConditionStrategy() : "AND")
                .recipients(request.getRecipients() != null ? request.getRecipients() : "Assigned Entities")
                .emailTemplate(request.getEmailTemplate())
                .calendarIntegration(request.getCalendarIntegration())
                .tags(request.getTags())
                .appliesTo(request.getAppliesTo())
                .createdBy(request.getCreatedBy() != null ? request.getCreatedBy() : "System Admin")
                .status(statusStr)
                .executions(0)
                .successRate("100%")
                .build();

        AutomationRule saved = automationRuleRepository.save(rule);
        log.info("Created new AutomationRule ID: {}, Name: '{}'", saved.getId(), saved.getName());
        return AutomationMapper.toRuleResponse(saved);
    }

    @Override
    @Transactional
    public AutomationRuleResponse updateRule(Long id, AutomationRuleRequest request) {
        AutomationRule rule = automationRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AutomationRule not found with id: " + id));

        if (request.getName() != null) rule.setName(request.getName());
        if (request.getDescription() != null) rule.setDescription(request.getDescription());
        if (request.getEventType() != null) rule.setEventType(request.getEventType());
        if (request.getActionType() != null) rule.setActionType(request.getActionType());
        if (request.getModule() != null) rule.setModule(request.getModule());
        if (request.getRuleType() != null) rule.setRuleType(request.getRuleType());
        if (request.getPriorityStr() != null) rule.setPriorityStr(request.getPriorityStr());
        if (request.getTriggerEvent() != null) rule.setTriggerEvent(request.getTriggerEvent());
        if (request.getTriggerMode() != null) rule.setTriggerMode(request.getTriggerMode());
        if (request.getScope() != null) rule.setScope(request.getScope());
        if (request.getDelayMinutes() != null) rule.setDelayMinutes(request.getDelayMinutes());
        if (request.getConditionStrategy() != null) rule.setConditionStrategy(request.getConditionStrategy());
        if (request.getConditions() != null) rule.setConditions(request.getConditions());
        if (request.getActionConfig() != null) rule.setActionConfig(request.getActionConfig());
        if (request.getRecipients() != null) rule.setRecipients(request.getRecipients());
        if (request.getEmailTemplate() != null) rule.setEmailTemplate(request.getEmailTemplate());
        if (request.getCalendarIntegration() != null) rule.setCalendarIntegration(request.getCalendarIntegration());
        if (request.getTags() != null) rule.setTags(request.getTags());
        if (request.getAppliesTo() != null) rule.setAppliesTo(request.getAppliesTo());
        if (request.getStatus() != null) {
            rule.setStatus(request.getStatus());
            rule.setEnabled("Active".equalsIgnoreCase(request.getStatus()));
        }

        AutomationRule saved = automationRuleRepository.save(rule);
        log.info("Updated AutomationRule ID: {}", id);
        return AutomationMapper.toRuleResponse(saved);
    }

    @Override
    @Transactional
    public AutomationRuleResponse setRuleEnabled(Long id, boolean enabled) {
        AutomationRule rule = automationRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AutomationRule not found with id: " + id));

        rule.setEnabled(enabled);
        rule.setStatus(enabled ? "Active" : "Paused");
        AutomationRule saved = automationRuleRepository.save(rule);
        log.info("Updated AutomationRule ID: {} enabled to {}", id, enabled);
        return AutomationMapper.toRuleResponse(saved);
    }

    @Override
    @Transactional
    public AutomationRuleResponse toggleRuleStatus(Long id) {
        AutomationRule rule = automationRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AutomationRule not found with id: " + id));

        boolean newEnabled = !rule.isEnabled();
        rule.setEnabled(newEnabled);
        rule.setStatus(newEnabled ? "Active" : "Paused");
        AutomationRule saved = automationRuleRepository.save(rule);
        log.info("Toggled AutomationRule ID: {} status to {}", id, rule.getStatus());
        return AutomationMapper.toRuleResponse(saved);
    }

    @Override
    @Transactional
    public void deleteRule(Long id) {
        if (!automationRuleRepository.existsById(id)) {
            throw new ResourceNotFoundException("AutomationRule not found with id: " + id);
        }
        automationRuleRepository.deleteById(id);
        log.info("Deleted AutomationRule ID: {}", id);
    }

    @Override
    @Transactional(readOnly = true)
    public AutomationStatsDto getAutomationStats() {
        List<AutomationRule> rules = automationRuleRepository.findAll();
        long total = rules.size();
        long active = rules.stream().filter(r -> "Active".equalsIgnoreCase(r.getStatus()) || r.isEnabled()).count();
        long paused = rules.stream().filter(r -> "Paused".equalsIgnoreCase(r.getStatus())).count();
        long failed = rules.stream().filter(r -> "Failed".equalsIgnoreCase(r.getStatus())).count();

        long failedExecutionsCount = 0;
        try {
            failedExecutionsCount = automationExecutionRepository.countByStatus(ExecutionStatus.FAILED);
        } catch (Exception ignored) {}

        if (failedExecutionsCount == 0 && failed > 0) {
            failedExecutionsCount = failed;
        }

        return AutomationStatsDto.builder()
                .totalRules(total)
                .activeRules(active)
                .pausedRules(paused)
                .failedExecutions(failedExecutionsCount)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AutomationExecutionResponse> getExecutions(ExecutionStatus status, Pageable pageable) {
        Page<AutomationExecution> page = status != null
                ? automationExecutionRepository.findByStatusOrderByCreatedAtDesc(status, pageable)
                : automationExecutionRepository.findAllByOrderByCreatedAtDesc(pageable);

        return AutomationMapper.toExecutionPageResponse(page);
    }

    @Override
    @Transactional
    public AutomationExecutionResponse retryExecution(Long executionId) {
        AutomationExecution execution = automationExecutionRepository.findById(executionId)
                .orElseThrow(() -> new ResourceNotFoundException("AutomationExecution not found with id: " + executionId));

        if (execution.getStatus() == ExecutionStatus.SUCCESS) {
            throw new BadRequestException("Cannot retry an execution that has already succeeded");
        }

        execution.setStatus(ExecutionStatus.RETRYING);
        execution.setNextAttemptAt(LocalDateTime.now());
        execution.setFailureReason(null);

        AutomationExecution saved = automationExecutionRepository.save(execution);
        log.info("Scheduled immediate retry for AutomationExecution ID: {}", executionId);
        return AutomationMapper.toExecutionResponse(saved);
    }
}
