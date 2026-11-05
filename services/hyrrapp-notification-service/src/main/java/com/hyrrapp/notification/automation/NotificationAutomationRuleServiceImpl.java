package com.hyrrapp.notification.automation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationAutomationRuleServiceImpl implements NotificationAutomationRuleService {

    private final NotificationAutomationRuleRepository ruleRepository;
    private final NotificationAutomationExecutionRepository executionRepository;
    private final AutomationRuleValidator ruleValidator;
    private final AutomationConditionEvaluator conditionEvaluator;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public AutomationRuleResponse createRule(CreateAutomationRuleRequest request, Long callerTenantId, String createdBy) {
        if (request == null) {
            throw new IllegalArgumentException("Rule creation request is required");
        }

        ruleValidator.validateRule(
                request.getRuleKey(),
                request.getRuleName(),
                request.getTriggerType(),
                request.getConditions(),
                request.getActions(),
                request.getCronExpression()
        );

        if (ruleRepository.existsByRuleKey(request.getRuleKey())) {
            throw new IllegalArgumentException("Automation rule with key '" + request.getRuleKey() + "' already exists");
        }

        Long targetTenant = request.getTenantId() != null ? request.getTenantId() : callerTenantId;

        // Non-superadmins cannot create platform-wide rules (tenantId == null)
        if (callerTenantId != null && targetTenant == null) {
            targetTenant = callerTenantId;
        }

        String conditionsJson = writeJsonSafe(request.getConditions());
        String actionsJson = writeJsonSafe(request.getActions());

        NotificationAutomationRule rule = NotificationAutomationRule.builder()
                .ruleKey(request.getRuleKey())
                .ruleName(request.getRuleName())
                .description(request.getDescription())
                .tenantId(targetTenant)
                .triggerType(request.getTriggerType())
                .triggerEventType(request.getTriggerEventType())
                .conditionsJson(conditionsJson)
                .actionsJson(actionsJson)
                .executionMode(request.getExecutionMode() != null ? request.getExecutionMode() : RuleExecutionMode.SYNCHRONOUS)
                .cronExpression(request.getCronExpression())
                .scheduleDelaySeconds(request.getScheduleDelaySeconds() != null ? request.getScheduleDelaySeconds() : 0)
                .version(1)
                .status(RuleStatus.ACTIVE)
                .createdBy(createdBy != null ? createdBy : "ADMIN")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        NotificationAutomationRule saved = ruleRepository.save(rule);
        log.info("Created automation rule [id={}, key={}, tenant={}]", saved.getId(), saved.getRuleKey(), saved.getTenantId());
        return AutomationRuleResponse.fromEntity(saved, objectMapper);
    }

    @Override
    @Transactional(readOnly = true)
    public AutomationRuleResponse getRuleById(Long id, Long callerTenantId) {
        NotificationAutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationAutomationRule", "id", id));

        validateTenantAccess(rule, callerTenantId);
        return AutomationRuleResponse.fromEntity(rule, objectMapper);
    }

    @Override
    @Transactional
    public AutomationRuleResponse updateRule(Long id, UpdateAutomationRuleRequest request, Long callerTenantId) {
        NotificationAutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationAutomationRule", "id", id));

        validateTenantAccess(rule, callerTenantId);

        if (request.getConditions() != null || request.getActions() != null) {
            ruleValidator.validateRule(
                    rule.getRuleKey(),
                    request.getRuleName() != null ? request.getRuleName() : rule.getRuleName(),
                    rule.getTriggerType(),
                    request.getConditions() != null ? request.getConditions() : parseConditions(rule.getConditionsJson()),
                    request.getActions() != null ? request.getActions() : parseActions(rule.getActionsJson()),
                    request.getCronExpression() != null ? request.getCronExpression() : rule.getCronExpression()
            );
        }

        if (request.getRuleName() != null) rule.setRuleName(request.getRuleName());
        if (request.getDescription() != null) rule.setDescription(request.getDescription());
        if (request.getConditions() != null) rule.setConditionsJson(writeJsonSafe(request.getConditions()));
        if (request.getActions() != null) rule.setActionsJson(writeJsonSafe(request.getActions()));
        if (request.getExecutionMode() != null) rule.setExecutionMode(request.getExecutionMode());
        if (request.getCronExpression() != null) rule.setCronExpression(request.getCronExpression());
        if (request.getScheduleDelaySeconds() != null) rule.setScheduleDelaySeconds(request.getScheduleDelaySeconds());

        rule.setVersion(rule.getVersion() + 1);
        rule.setUpdatedAt(LocalDateTime.now());

        NotificationAutomationRule updated = ruleRepository.save(rule);
        log.info("Updated automation rule [id={}, key={}, newVersion={}]", updated.getId(), updated.getRuleKey(), updated.getVersion());
        return AutomationRuleResponse.fromEntity(updated, objectMapper);
    }

    @Override
    @Transactional
    public AutomationRuleResponse activateRule(Long id, Long callerTenantId) {
        NotificationAutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationAutomationRule", "id", id));
        validateTenantAccess(rule, callerTenantId);

        rule.setStatus(RuleStatus.ACTIVE);
        rule.setUpdatedAt(LocalDateTime.now());
        return AutomationRuleResponse.fromEntity(ruleRepository.save(rule), objectMapper);
    }

    @Override
    @Transactional
    public AutomationRuleResponse deactivateRule(Long id, Long callerTenantId) {
        NotificationAutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationAutomationRule", "id", id));
        validateTenantAccess(rule, callerTenantId);

        rule.setStatus(RuleStatus.INACTIVE);
        rule.setUpdatedAt(LocalDateTime.now());
        return AutomationRuleResponse.fromEntity(ruleRepository.save(rule), objectMapper);
    }

    @Override
    @Transactional
    public void deleteRule(Long id, Long callerTenantId) {
        NotificationAutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationAutomationRule", "id", id));
        validateTenantAccess(rule, callerTenantId);

        rule.setStatus(RuleStatus.ARCHIVED);
        rule.setUpdatedAt(LocalDateTime.now());
        ruleRepository.save(rule);
        log.info("Archived automation rule [id={}, key={}]", id, rule.getRuleKey());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AutomationRuleResponse> listRules(Long tenantId, RuleStatus status, Pageable pageable) {
        Page<NotificationAutomationRule> page = ruleRepository.findTenantSafe(tenantId, status, pageable);
        return PageResponse.of(page, r -> AutomationRuleResponse.fromEntity(r, objectMapper));
    }

    @Override
    @Transactional(readOnly = true)
    public RuleEvaluationTestResponse testRule(Long id, RuleEvaluationTestRequest request, Long callerTenantId) {
        NotificationAutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationAutomationRule", "id", id));
        validateTenantAccess(rule, callerTenantId);

        List<AutomationCondition> conditions = parseConditions(rule.getConditionsJson());
        Map<String, Object> payload = request != null && request.getSamplePayload() != null
                ? request.getSamplePayload()
                : Collections.emptyMap();

        boolean matched = conditionEvaluator.evaluate(conditions, payload);
        List<AutomationAction> actions = parseActions(rule.getActionsJson());

        String rationale = matched
                ? "Rule conditions matched the sample event payload successfully"
                : "Rule conditions did not match the provided sample payload";

        return RuleEvaluationTestResponse.builder()
                .ruleKey(rule.getRuleKey())
                .ruleVersion(rule.getVersion())
                .conditionMatched(matched)
                .rationale(rationale)
                .wouldExecuteActions(matched ? actions : Collections.emptyList())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AutomationExecutionResponse> getRuleExecutions(Long id, Long callerTenantId, Pageable pageable) {
        NotificationAutomationRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationAutomationRule", "id", id));
        validateTenantAccess(rule, callerTenantId);

        Page<NotificationAutomationExecution> page = executionRepository.findByRuleIdAndTenantSafe(id, callerTenantId, pageable);
        return PageResponse.of(page, AutomationExecutionResponse::fromEntity);
    }

    private void validateTenantAccess(NotificationAutomationRule rule, Long callerTenantId) {
        if (callerTenantId != null && rule.getTenantId() != null && !callerTenantId.equals(rule.getTenantId())) {
            log.warn("Access denied: Tenant {} attempted to access rule {} owned by tenant {}",
                    callerTenantId, rule.getId(), rule.getTenantId());
            throw new AccessDeniedException("Tenant isolation violation: cannot access another company's automation rule");
        }
    }

    private String writeJsonSafe(Object obj) {
        if (obj == null) return "[]";
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Failed to serialize rule definition to JSON: " + ex.getMessage());
        }
    }

    private List<AutomationCondition> parseConditions(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<AutomationCondition>>() {});
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    private List<AutomationAction> parseActions(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<AutomationAction>>() {});
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }
}

