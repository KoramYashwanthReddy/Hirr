package com.hyrrapp.modules.automation.service;

import com.hyrrapp.modules.automation.dto.EmergencyControlStatusDto;
import com.hyrrapp.modules.automation.dto.UpdateEmergencyControlRequest;
import com.hyrrapp.modules.automation.entity.WorkflowEmergencyAuditEntity;
import com.hyrrapp.modules.automation.entity.WorkflowKillSwitchEntity;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.EmergencyControlType;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.repository.WorkflowEmergencyAuditRepository;
import com.hyrrapp.modules.automation.repository.WorkflowKillSwitchRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Authoritative service managing emergency controls, kill switches, and disablement (Module 33).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorkflowEmergencyControlService {

    private final WorkflowKillSwitchRepository killSwitchRepository;
    private final WorkflowEmergencyAuditRepository auditRepository;
    private final AutomationRuleRepository ruleRepository;

    private static final String GLOBAL_TARGET = "GLOBAL";

    @Transactional(readOnly = true)
    public boolean isGlobalKillSwitchActive() {
        return killSwitchRepository.findByControlTypeAndTargetIdentifier(EmergencyControlType.GLOBAL, GLOBAL_TARGET)
                .map(WorkflowKillSwitchEntity::isActive)
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean isActionTypeDisabled(ActionType actionType) {
        if (actionType == null) return false;
        return killSwitchRepository.findByControlTypeAndTargetIdentifier(EmergencyControlType.ACTION_TYPE, actionType.name())
                .map(WorkflowKillSwitchEntity::isActive)
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean isWorkflowPaused(Long workflowId) {
        if (workflowId == null) return false;
        return killSwitchRepository.findByControlTypeAndTargetIdentifier(EmergencyControlType.WORKFLOW, String.valueOf(workflowId))
                .map(WorkflowKillSwitchEntity::isActive)
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public EmergencyControlStatusDto getEmergencyControlStatus() {
        Optional<WorkflowKillSwitchEntity> globalSwitch = killSwitchRepository
                .findByControlTypeAndTargetIdentifier(EmergencyControlType.GLOBAL, GLOBAL_TARGET);

        boolean globalActive = globalSwitch.map(WorkflowKillSwitchEntity::isActive).orElse(false);
        String reason = globalSwitch.map(WorkflowKillSwitchEntity::getReason).orElse(null);
        String updatedBy = globalSwitch.map(WorkflowKillSwitchEntity::getUpdatedBy).orElse(null);
        LocalDateTime updatedAt = globalSwitch.map(WorkflowKillSwitchEntity::getUpdatedAt).orElse(null);

        List<WorkflowKillSwitchEntity> activeSwitches = killSwitchRepository.findByActiveTrue();
        Set<ActionType> disabledActions = new HashSet<>();
        for (WorkflowKillSwitchEntity s : activeSwitches) {
            if (s.getControlType() == EmergencyControlType.ACTION_TYPE) {
                try {
                    disabledActions.add(ActionType.valueOf(s.getTargetIdentifier()));
                } catch (Exception ignored) {}
            }
        }

        long totalRules = ruleRepository.count();
        long pausedRules = ruleRepository.findAll().stream()
                .filter(r -> "PAUSED".equalsIgnoreCase(r.getStatus()) || !r.isEnabled())
                .count();

        return EmergencyControlStatusDto.builder()
                .globalKillSwitchActive(globalActive)
                .globalKillSwitchReason(reason)
                .globalKillSwitchUpdatedBy(updatedBy)
                .globalKillSwitchUpdatedAt(updatedAt)
                .disabledActionTypes(disabledActions)
                .pausedWorkflowsCount(pausedRules)
                .totalWorkflowsCount(totalRules)
                .build();
    }

    @Transactional
    public EmergencyControlStatusDto updateEmergencyControl(UpdateEmergencyControlRequest request, String actor) {
        String actorName = actor != null ? actor : "SYSTEM_ADMIN";

        WorkflowKillSwitchEntity entity = killSwitchRepository
                .findByControlTypeAndTargetIdentifier(request.getControlType(), request.getTargetIdentifier())
                .orElseGet(() -> WorkflowKillSwitchEntity.builder()
                        .controlType(request.getControlType())
                        .targetIdentifier(request.getTargetIdentifier())
                        .build());

        entity.setActive(request.getActive());
        entity.setReason(request.getReason());
        entity.setUpdatedBy(actorName);
        entity.setUpdatedAt(LocalDateTime.now());
        killSwitchRepository.save(entity);

        // Record audit
        String auditAction = request.getActive()
                ? request.getControlType() + "_CONTROL_ACTIVATED"
                : request.getControlType() + "_CONTROL_DEACTIVATED";

        auditRepository.save(WorkflowEmergencyAuditEntity.builder()
                .action(auditAction)
                .targetIdentifier(request.getTargetIdentifier())
                .performedBy(actorName)
                .reason(request.getReason())
                .timestamp(LocalDateTime.now())
                .build());

        log.warn("Emergency control updated: type={}, target={}, active={}, reason='{}', actor={}",
                request.getControlType(), request.getTargetIdentifier(), request.getActive(), request.getReason(), actorName);

        return getEmergencyControlStatus();
    }

    @Transactional(readOnly = true)
    public Page<WorkflowEmergencyAuditEntity> listEmergencyAudits(Pageable pageable) {
        return auditRepository.findAllByOrderByTimestampDesc(pageable);
    }

    @Transactional(readOnly = true)
    public List<WorkflowEmergencyAuditEntity> listEmergencyAudits() {
        return auditRepository.findAllByOrderByTimestampDesc(PageRequest.of(0, 100)).getContent();
    }
}
