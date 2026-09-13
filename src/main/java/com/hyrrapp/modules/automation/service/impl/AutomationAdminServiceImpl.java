package com.hyrrapp.modules.automation.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.dto.AutomationRuleRequest;
import com.hyrrapp.modules.automation.dto.AutomationRuleResponse;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.mapper.AutomationMapper;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.service.AutomationAdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AutomationAdminServiceImpl implements AutomationAdminService {

    private final AutomationRuleRepository automationRuleRepository;
    private final AutomationExecutionRepository automationExecutionRepository;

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

        AutomationRule rule = AutomationRule.builder()
                .name(request.getName())
                .eventType(request.getEventType())
                .actionType(request.getActionType())
                .enabled(request.getEnabled() != null ? request.getEnabled() : true)
                .priority(request.getPriority() != null ? request.getPriority() : 10)
                .conditions(request.getConditions())
                .actionConfig(request.getActionConfig())
                .build();

        AutomationRule saved = automationRuleRepository.save(rule);
        log.info("Created new AutomationRule ID: {}, Name: '{}'", saved.getId(), saved.getName());
        return AutomationMapper.toRuleResponse(saved);
    }

    @Override
    @Transactional
    public AutomationRuleResponse setRuleEnabled(Long id, boolean enabled) {
        AutomationRule rule = automationRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("AutomationRule not found with id: " + id));

        rule.setEnabled(enabled);
        AutomationRule saved = automationRuleRepository.save(rule);
        log.info("Updated AutomationRule ID: {} enabled to {}", id, enabled);
        return AutomationMapper.toRuleResponse(saved);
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
