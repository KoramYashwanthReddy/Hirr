package com.hyrrapp.modules.calendar.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.action.AutomationActionRegistry;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.engine.ConditionEvaluator;
import com.hyrrapp.modules.automation.engine.EventProcessor;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.service.CalendarAutomationService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarAutomationServiceImpl implements CalendarAutomationService {

    private final AutomationRuleRepository ruleRepository;
    private final AutomationExecutionRepository executionRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ConditionEvaluator conditionEvaluator;
    private final AutomationActionRegistry actionRegistry;
    private final EventProcessor eventProcessor;
    private final ObjectMapper objectMapper;

    private static final String MODULE_CALENDAR = "CALENDAR";

    private static final Set<EventType> CALENDAR_TRIGGERS = Set.of(
            EventType.CALENDAR_EVENT_CREATED,
            EventType.CALENDAR_EVENT_UPDATED,
            EventType.CALENDAR_EVENT_RESCHEDULED,
            EventType.CALENDAR_EVENT_CANCELLED,
            EventType.CALENDAR_EVENT_DELETED,
            EventType.CALENDAR_PARTICIPANT_ADDED,
            EventType.CALENDAR_PARTICIPANT_REMOVED,
            EventType.CALENDAR_INVITATION_ACCEPTED,
            EventType.CALENDAR_INVITATION_DECLINED,
            EventType.CALENDAR_REMINDER_DUE,
            EventType.CALENDAR_FOLLOWUP_DUE,
            EventType.CALENDAR_SYNC_FAILED,
            EventType.CALENDAR_SYNC_CONFLICT_DETECTED,
            EventType.INTERVIEW_CREATED,
            EventType.INTERVIEW_RESCHEDULED,
            EventType.INTERVIEW_CANCELLED,
            EventType.INTERVIEW_COMPLETED,
            EventType.INTERVIEW_NO_SHOW,
            EventType.INTERVIEW_REMINDER_DUE,
            EventType.INTERVIEW_FEEDBACK_OVERDUE,
            EventType.INTERVIEW_FOLLOWUP_REQUIRED
    );

    private static final Set<ActionType> APPROVED_CALENDAR_ACTIONS = Set.of(
            ActionType.SCHEDULE_FOLLOW_UP_EVENT,
            ActionType.SEND_CALENDAR_REMINDER,
            ActionType.CREATE_FOLLOWUP_TASK,
            ActionType.TRIGGER_WEBHOOK,
            ActionType.CREATE_NOTIFICATION,
            ActionType.SEND_EMAIL,
            ActionType.SYNC_CALENDAR
    );

    @Override
    @Transactional(readOnly = true)
    public List<CalendarAutomationRuleDto> listRules(String username, Long companyId, String scope) {
        User user = getUser(username);
        List<AutomationRule> rules;

        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            rules = ruleRepository.findByModuleOrderByPriorityAscIdAsc(MODULE_CALENDAR);
        } else {
            List<Long> userCompanyIds = getUserCompanyIds(user);
            if (companyId != null && userCompanyIds.contains(companyId)) {
                rules = ruleRepository.findByModuleAndCompanyIdOrderByPriorityAscIdAsc(MODULE_CALENDAR, companyId);
            } else if (!userCompanyIds.isEmpty()) {
                // All rules matching user's companies or user's own rules
                rules = ruleRepository.findByModuleOrderByPriorityAscIdAsc(MODULE_CALENDAR).stream()
                        .filter(r -> (r.getCompanyId() != null && userCompanyIds.contains(r.getCompanyId()))
                                || (r.getOwnerUserId() != null && r.getOwnerUserId().equals(user.getId())))
                        .collect(Collectors.toList());
            } else {
                rules = ruleRepository.findByModuleAndOwnerUserIdOrderByPriorityAscIdAsc(MODULE_CALENDAR, user.getId());
            }
        }

        if (scope != null && !scope.isBlank()) {
            rules = rules.stream()
                    .filter(r -> scope.equalsIgnoreCase(r.getScope()))
                    .collect(Collectors.toList());
        }

        return rules.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarAutomationRuleDto getRule(Long id, String username) {
        User user = getUser(username);
        AutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar automation rule not found with ID: " + id));

        assertAccess(rule, user);
        return toDto(rule);
    }

    @Override
    @Transactional
    public CalendarAutomationRuleDto createRule(CreateCalendarAutomationRuleRequest request, String username) {
        User user = getUser(username);
        validateRuleInput(request.getEventType(), request.getActionType(), request.getConditions());

        Long companyId = resolveCompanyId(request.getCompanyId(), request.getScope(), user);

        AutomationRule rule = AutomationRule.builder()
                .name(request.getName().trim())
                .description(request.getDescription())
                .eventType(request.getEventType())
                .actionType(request.getActionType())
                .enabled(request.getEnabled() != null ? request.getEnabled() : true)
                .priority(request.getPriority() != null ? request.getPriority() : 10)
                .conditions(request.getConditions())
                .actionConfig(request.getActionConfig())
                .module(MODULE_CALENDAR)
                .ruleType("CALENDAR_WORKFLOW")
                .triggerEvent(request.getEventType().name())
                .scope(request.getScope() != null ? request.getScope().toUpperCase() : (companyId != null ? "COMPANY" : "PERSONAL"))
                .delayMinutes(request.getDelayMinutes() != null ? request.getDelayMinutes() : 0)
                .ownerUserId(user.getId())
                .companyId(companyId)
                .createdBy(user.getEmail())
                .status("Active")
                .workflowVersion(1)
                .executions(0)
                .successRate("100%")
                .build();

        AutomationRule saved = ruleRepository.save(rule);
        log.info("User {} created calendar automation rule ID {} ({})", username, saved.getId(), saved.getName());
        return toDto(saved);
    }

    @Override
    @Transactional
    public CalendarAutomationRuleDto updateRule(Long id, UpdateCalendarAutomationRuleRequest request, String username) {
        User user = getUser(username);
        AutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar automation rule not found with ID: " + id));

        assertAccess(rule, user);

        if (request.getEventType() != null && request.getActionType() != null) {
            validateRuleInput(request.getEventType(), request.getActionType(), request.getConditions());
            rule.setEventType(request.getEventType());
            rule.setActionType(request.getActionType());
            rule.setTriggerEvent(request.getEventType().name());
        } else if (request.getEventType() != null) {
            validateRuleInput(request.getEventType(), rule.getActionType(), request.getConditions());
            rule.setEventType(request.getEventType());
            rule.setTriggerEvent(request.getEventType().name());
        } else if (request.getActionType() != null) {
            validateRuleInput(rule.getEventType(), request.getActionType(), request.getConditions());
            rule.setActionType(request.getActionType());
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            rule.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            rule.setDescription(request.getDescription());
        }
        if (request.getEnabled() != null) {
            rule.setEnabled(request.getEnabled());
            rule.setStatus(request.getEnabled() ? "Active" : "Paused");
        }
        if (request.getPriority() != null) {
            rule.setPriority(request.getPriority());
        }
        if (request.getConditions() != null) {
            rule.setConditions(request.getConditions());
        }
        if (request.getActionConfig() != null) {
            rule.setActionConfig(request.getActionConfig());
        }
        if (request.getDelayMinutes() != null) {
            rule.setDelayMinutes(request.getDelayMinutes());
        }
        if (request.getScope() != null) {
            rule.setScope(request.getScope().toUpperCase());
        }

        rule.setWorkflowVersion(rule.getWorkflowVersion() + 1);
        AutomationRule updated = ruleRepository.save(rule);
        log.info("User {} updated calendar automation rule ID {}", username, updated.getId());
        return toDto(updated);
    }

    @Override
    @Transactional
    public CalendarAutomationRuleDto toggleRule(Long id, String username) {
        User user = getUser(username);
        AutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar automation rule not found with ID: " + id));

        assertAccess(rule, user);

        boolean newEnabled = !rule.isEnabled();
        rule.setEnabled(newEnabled);
        rule.setStatus(newEnabled ? "Active" : "Paused");
        rule.setWorkflowVersion(rule.getWorkflowVersion() + 1);

        AutomationRule saved = ruleRepository.save(rule);
        log.info("User {} toggled calendar automation rule ID {} to enabled={}", username, id, newEnabled);
        return toDto(saved);
    }

    @Override
    @Transactional
    public void deleteRule(Long id, String username) {
        User user = getUser(username);
        AutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar automation rule not found with ID: " + id));

        assertAccess(rule, user);
        ruleRepository.delete(rule);
        log.info("User {} deleted calendar automation rule ID {}", username, id);
    }

    @Override
    public CalendarAutomationValidationResponse validateRule(CreateCalendarAutomationRuleRequest request) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (request.getName() == null || request.getName().isBlank()) {
            errors.add("Rule name cannot be blank.");
        }
        if (request.getEventType() == null) {
            errors.add("Trigger eventType is required.");
        } else if (!CALENDAR_TRIGGERS.contains(request.getEventType())) {
            errors.add("Event type '" + request.getEventType() + "' is not a supported calendar trigger.");
        }
        if (request.getActionType() == null) {
            errors.add("Action actionType is required.");
        } else if (!APPROVED_CALENDAR_ACTIONS.contains(request.getActionType())) {
            errors.add("Action type '" + request.getActionType() + "' is not an approved calendar action.");
        }

        if (request.getConditions() != null && !request.getConditions().isBlank()) {
            try {
                objectMapper.readTree(request.getConditions());
            } catch (Exception ex) {
                errors.add("Invalid conditions JSON format: " + ex.getMessage());
            }
        }

        if (request.getActionConfig() != null && !request.getActionConfig().isBlank()) {
            try {
                objectMapper.readTree(request.getActionConfig());
            } catch (Exception ex) {
                warnings.add("Action config is not valid JSON; raw text will be passed to action handler.");
            }
        }

        return CalendarAutomationValidationResponse.builder()
                .valid(errors.isEmpty())
                .errors(errors)
                .warnings(warnings)
                .build();
    }

    @Override
    public CalendarAutomationPreviewResponse previewRule(CalendarAutomationPreviewRequest request) {
        Map<String, Object> payload = request.getSamplePayload() != null ? request.getSamplePayload() : Collections.emptyMap();
        try {
            boolean matches = conditionEvaluator.evaluate(request.getConditions(), payload);
            return CalendarAutomationPreviewResponse.builder()
                    .matched(matches)
                    .evaluatedFields(payload)
                    .message(matches ? "Conditions matched successfully against sample payload." : "Conditions did not match sample payload.")
                    .build();
        } catch (Exception ex) {
            return CalendarAutomationPreviewResponse.builder()
                    .matched(false)
                    .evaluatedFields(payload)
                    .message("Evaluation error: " + ex.getMessage())
                    .build();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AutomationExecutionResponse> listExecutions(Long ruleId, ExecutionStatus status, Pageable pageable, String username) {
        User user = getUser(username);

        List<Long> authorizedRuleIds = getAuthorizedRuleIds(user);
        if (authorizedRuleIds.isEmpty()) {
            return new PageImpl<>(Collections.emptyList(), pageable, 0);
        }

        List<AutomationExecution> executions;
        if (ruleId != null) {
            if (!authorizedRuleIds.contains(ruleId)) {
                throw new AccessDeniedException("You do not have access to executions for rule ID: " + ruleId);
            }
            executions = executionRepository.findByRuleIdOrderByCreatedAtDesc(ruleId);
        } else {
            executions = executionRepository.findByRuleIdInOrderByCreatedAtDesc(authorizedRuleIds);
        }

        if (status != null) {
            executions = executions.stream()
                    .filter(e -> e.getStatus() == status)
                    .collect(Collectors.toList());
        }

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), executions.size());
        List<AutomationExecutionResponse> pagedResponses = (start <= end && start < executions.size())
                ? executions.subList(start, end).stream().map(this::toExecutionResponse).collect(Collectors.toList())
                : Collections.emptyList();

        return new PageImpl<>(pagedResponses, pageable, executions.size());
    }

    @Override
    @Transactional
    public AutomationExecutionResponse retryExecution(Long executionId, String username) {
        User user = getUser(username);
        AutomationExecution execution = executionRepository.findById(executionId)
                .orElseThrow(() -> new ResourceNotFoundException("Execution not found with ID: " + executionId));

        assertExecutionAccess(execution, user);

        execution.setStatus(ExecutionStatus.RETRYING);
        execution.setNextAttemptAt(LocalDateTime.now());
        execution.setFailureReason("Manual retry scheduled by " + username);
        AutomationExecution saved = executionRepository.save(execution);

        // Trigger retry processing synchronously if possible
        try {
            eventProcessor.processRetryableExecutions();
        } catch (Exception ex) {
            log.warn("Triggering retry execution background job: {}", ex.getMessage());
        }

        log.info("User {} scheduled retry for automation execution ID {}", username, executionId);
        return toExecutionResponse(saved);
    }

    @Override
    @Transactional
    public AutomationExecutionResponse cancelExecution(Long executionId, String username) {
        User user = getUser(username);
        AutomationExecution execution = executionRepository.findById(executionId)
                .orElseThrow(() -> new ResourceNotFoundException("Execution not found with ID: " + executionId));

        assertExecutionAccess(execution, user);

        execution.setStatus(ExecutionStatus.SKIPPED);
        execution.setFailureReason("Execution cancelled by user " + username);
        execution.setNextAttemptAt(null);
        AutomationExecution saved = executionRepository.save(execution);
        log.info("User {} cancelled automation execution ID {}", username, executionId);
        return toExecutionResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CalendarAutomationSummaryDto getSummary(String username, Long companyId) {
        User user = getUser(username);
        List<Long> ruleIds = getAuthorizedRuleIds(user);

        long totalRules = ruleIds.size();
        long enabledRules = 0;
        long disabledRules = 0;

        List<AutomationRule> rules = ruleRepository.findAllById(ruleIds);
        for (AutomationRule r : rules) {
            if (r.isEnabled()) enabledRules++;
            else disabledRules++;
        }

        long totalExecutions = 0;
        long successExecutions = 0;
        long failedExecutions = 0;
        long pendingExecutions = 0;

        if (!ruleIds.isEmpty()) {
            List<AutomationExecution> executions = executionRepository.findByRuleIdInOrderByCreatedAtDesc(ruleIds);
            totalExecutions = executions.size();
            for (AutomationExecution e : executions) {
                if (e.getStatus() == ExecutionStatus.SUCCESS) successExecutions++;
                else if (e.getStatus() == ExecutionStatus.FAILED) failedExecutions++;
                else if (e.getStatus() == ExecutionStatus.PENDING || e.getStatus() == ExecutionStatus.RETRYING || e.getStatus() == ExecutionStatus.RUNNING) {
                    pendingExecutions++;
                }
            }
        }

        String successRate = totalExecutions > 0
                ? String.format("%.1f%%", ((double) successExecutions / totalExecutions) * 100)
                : "100.0%";

        return CalendarAutomationSummaryDto.builder()
                .totalRules(totalRules)
                .enabledRules(enabledRules)
                .disabledRules(disabledRules)
                .totalExecutions(totalExecutions)
                .successfulExecutions(successExecutions)
                .failedExecutions(failedExecutions)
                .pendingExecutions(pendingExecutions)
                .successRate(successRate)
                .build();
    }

    @Override
    public Map<String, Object> getCatalog() {
        Map<String, Object> catalog = new HashMap<>();
        catalog.put("triggers", CALENDAR_TRIGGERS.stream().sorted().map(EventType::name).collect(Collectors.toList()));
        catalog.put("actions", APPROVED_CALENDAR_ACTIONS.stream().sorted().map(ActionType::name).collect(Collectors.toList()));
        catalog.put("conditionFields", List.of(
                "eventId", "title", "calendarId", "companyId", "eventType", "isAllDay",
                "meetingMode", "meetingProvider", "participantRole", "rsvpStatus",
                "priority", "durationMinutes", "location", "interviewStatus"
        ));
        catalog.put("operators", List.of(
                "EQUALS", "NOT_EQUALS", "CONTAINS", "NOT_CONTAINS", "STARTS_WITH",
                "IN", "GREATER_THAN", "LESS_THAN", "GREATER_THAN_OR_EQUAL", "LESS_THAN_OR_EQUAL"
        ));
        return catalog;
    }

    // --- Private Helper Methods ---

    private User getUser(String username) {
        return userRepository.findByEmail(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private List<Long> getUserCompanyIds(User user) {
        return companyMemberRepository.findByUserId(user.getId()).stream()
                .map(cm -> cm.getCompany().getId())
                .collect(Collectors.toList());
    }

    private Long resolveCompanyId(Long requestedCompanyId, String scope, User user) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return requestedCompanyId;
        }

        List<Long> userCompanyIds = getUserCompanyIds(user);
        if ("PERSONAL".equalsIgnoreCase(scope)) {
            return null;
        }

        if (requestedCompanyId != null) {
            if (!userCompanyIds.contains(requestedCompanyId)) {
                throw new AccessDeniedException("You are not a member of company ID: " + requestedCompanyId);
            }
            return requestedCompanyId;
        }

        return userCompanyIds.isEmpty() ? null : userCompanyIds.get(0);
    }

    private void assertAccess(AutomationRule rule, User user) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (rule.getOwnerUserId() != null && rule.getOwnerUserId().equals(user.getId())) {
            return;
        }
        if (rule.getCompanyId() != null) {
            List<Long> userCompanyIds = getUserCompanyIds(user);
            if (userCompanyIds.contains(rule.getCompanyId())) {
                return;
            }
        }
        throw new AccessDeniedException("Access denied to automation rule ID: " + rule.getId());
    }

    private void assertExecutionAccess(AutomationExecution execution, User user) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (execution.getUserId() != null && execution.getUserId().equals(user.getId())) {
            return;
        }
        if (execution.getCompanyId() != null) {
            List<Long> userCompanyIds = getUserCompanyIds(user);
            if (userCompanyIds.contains(execution.getCompanyId())) {
                return;
            }
        }
        // Fall back to rule owner check
        AutomationRule rule = ruleRepository.findById(execution.getRuleId()).orElse(null);
        if (rule != null) {
            assertAccess(rule, user);
            return;
        }
        throw new AccessDeniedException("Access denied to execution ID: " + execution.getId());
    }

    private List<Long> getAuthorizedRuleIds(User user) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return ruleRepository.findByModuleOrderByPriorityAscIdAsc(MODULE_CALENDAR).stream()
                    .map(AutomationRule::getId).collect(Collectors.toList());
        }
        List<Long> userCompanyIds = getUserCompanyIds(user);
        return ruleRepository.findByModuleOrderByPriorityAscIdAsc(MODULE_CALENDAR).stream()
                .filter(r -> (r.getCompanyId() != null && userCompanyIds.contains(r.getCompanyId()))
                        || (r.getOwnerUserId() != null && r.getOwnerUserId().equals(user.getId())))
                .map(AutomationRule::getId)
                .collect(Collectors.toList());
    }

    private void validateRuleInput(EventType eventType, ActionType actionType, String conditions) {
        if (!CALENDAR_TRIGGERS.contains(eventType)) {
            throw new IllegalArgumentException("Unsupported calendar event trigger: " + eventType);
        }
        if (!APPROVED_CALENDAR_ACTIONS.contains(actionType)) {
            throw new IllegalArgumentException("Unsupported calendar action type: " + actionType);
        }
        if (conditions != null && !conditions.isBlank()) {
            try {
                objectMapper.readTree(conditions);
            } catch (Exception ex) {
                throw new IllegalArgumentException("Invalid conditions JSON: " + ex.getMessage());
            }
        }
    }

    private CalendarAutomationRuleDto toDto(AutomationRule rule) {
        return CalendarAutomationRuleDto.builder()
                .id(rule.getId())
                .name(rule.getName())
                .description(rule.getDescription())
                .eventType(rule.getEventType())
                .actionType(rule.getActionType())
                .enabled(rule.isEnabled())
                .priority(rule.getPriority())
                .conditions(rule.getConditions())
                .actionConfig(rule.getActionConfig())
                .module(rule.getModule())
                .triggerEvent(rule.getTriggerEvent())
                .scope(rule.getScope())
                .delayMinutes(rule.getDelayMinutes())
                .workflowVersion(rule.getWorkflowVersion())
                .status(rule.getStatus())
                .executions(rule.getExecutions())
                .lastRun(rule.getLastRun() != null ? rule.getLastRun().toString() : null)
                .successRate(rule.getSuccessRate())
                .companyId(rule.getCompanyId())
                .ownerUserId(rule.getOwnerUserId())
                .createdAt(rule.getCreatedAt())
                .updatedAt(rule.getUpdatedAt())
                .build();
    }

    private AutomationExecutionResponse toExecutionResponse(AutomationExecution execution) {
        return AutomationExecutionResponse.builder()
                .id(execution.getId())
                .eventId(execution.getEventId())
                .ruleId(execution.getRuleId())
                .actionType(execution.getActionType())
                .userId(execution.getUserId())
                .status(execution.getStatus())
                .attemptCount(execution.getAttemptCount())
                .nextAttemptAt(execution.getNextAttemptAt())
                .startedAt(execution.getStartedAt())
                .completedAt(execution.getCompletedAt())
                .failureReason(execution.getFailureReason())
                .createdAt(execution.getCreatedAt())
                .build();
    }
}
