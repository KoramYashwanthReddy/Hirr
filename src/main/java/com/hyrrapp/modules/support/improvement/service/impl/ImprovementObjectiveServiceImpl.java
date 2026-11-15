package com.hyrrapp.modules.support.improvement.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.improvement.dto.*;
import com.hyrrapp.modules.support.improvement.entity.*;
import com.hyrrapp.modules.support.improvement.repository.*;
import com.hyrrapp.modules.support.improvement.service.ImprovementObjectiveService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImprovementObjectiveServiceImpl implements ImprovementObjectiveService {

    private final ImprovementPlanRepository planRepository;
    private final ImprovementObjectiveRepository objectiveRepository;
    private final ImprovementActionRepository actionRepository;
    private final ImprovementAuditEventRepository auditEventRepository;

    @Override
    @Transactional
    public ImprovementObjectiveDto addObjective(String planId, CreateObjectiveRequest request, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementPlanEntity plan = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        String objectiveId = "OBJ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ImprovementObjectiveEntity entity = ImprovementObjectiveEntity.builder()
                .objectiveId(objectiveId)
                .plan(plan)
                .title(request.getTitle())
                .description(request.getDescription())
                .dimension(request.getDimension())
                .measurementSource(request.getMeasurementSource())
                .measurementUnit(request.getMeasurementUnit() != null ? request.getMeasurementUnit() : "%")
                .measurementDirection(request.getMeasurementDirection() != null ? request.getMeasurementDirection().toUpperCase() : "INCREASE")
                .baselineValue(request.getBaselineValue())
                .targetValue(request.getTargetValue())
                .currentValue(request.getBaselineValue())
                .startDate(request.getStartDate() != null ? request.getStartDate() : LocalDate.now())
                .dueDate(request.getDueDate() != null ? request.getDueDate() : plan.getTargetCompletionDate())
                .status("NOT_STARTED")
                .verificationMethod(request.getVerificationMethod())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ImprovementObjectiveEntity saved = objectiveRepository.save(entity);

        recordAudit("OBJECTIVE", objectiveId, "OBJECTIVE_ADDED", actorId, actorName,
                "Added objective " + entity.getTitle() + " to plan " + planId);

        return toDto(saved);
    }

    @Override
    @Transactional
    public ImprovementObjectiveDto updateObjective(String objectiveId, UpdateObjectiveRequest request, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementObjectiveEntity entity = objectiveRepository.findByObjectiveId(objectiveId)
                .orElseThrow(() -> new IllegalArgumentException("Objective not found: " + objectiveId));

        if (request.getTitle() != null && !request.getTitle().isBlank()) entity.setTitle(request.getTitle());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getCurrentValue() != null) entity.setCurrentValue(request.getCurrentValue());
        if (request.getDueDate() != null) entity.setDueDate(request.getDueDate());
        if (request.getStatus() != null) entity.setStatus(request.getStatus().toUpperCase());
        if (request.getOutcome() != null) entity.setOutcome(request.getOutcome().toUpperCase());

        entity.setUpdatedAt(LocalDateTime.now());
        ImprovementObjectiveEntity saved = objectiveRepository.save(entity);

        recordAudit("OBJECTIVE", objectiveId, "OBJECTIVE_UPDATED", actorId, actorName,
                "Updated objective " + entity.getTitle());

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ImprovementObjectiveDto> getObjectivesByPlan(String planId) {
        return objectiveRepository.findByPlan_PlanIdOrderByCreatedAtAsc(planId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ImprovementActionDto addAction(String planId, CreateActionRequest request, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementPlanEntity plan = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        String actionId = "ACT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ImprovementActionEntity entity = ImprovementActionEntity.builder()
                .actionId(actionId)
                .plan(plan)
                .objectiveId(request.getObjectiveId())
                .title(request.getTitle())
                .description(request.getDescription())
                .assignedOwnerId(request.getAssignedOwnerId())
                .dueDate(request.getDueDate() != null ? request.getDueDate() : plan.getTargetCompletionDate())
                .priority(request.getPriority() != null ? request.getPriority().toUpperCase() : "MEDIUM")
                .status("OPEN")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ImprovementActionEntity saved = actionRepository.save(entity);

        recordAudit("ACTION", actionId, "ACTION_CREATED", actorId, actorName,
                "Created action item: " + entity.getTitle());

        return toDto(saved);
    }

    @Override
    @Transactional
    public ImprovementActionDto updateActionStatus(String actionId, UpdateActionStatusRequest request, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementActionEntity entity = actionRepository.findByActionId(actionId)
                .orElseThrow(() -> new IllegalArgumentException("Action item not found: " + actionId));

        String newStatus = request.getNewStatus().toUpperCase();

        if ("BLOCKED".equals(newStatus)) {
            if (request.getBlockReason() == null || request.getBlockReason().isBlank()) {
                throw new IllegalArgumentException("blockReason is required when marking an action as BLOCKED.");
            }
            entity.setBlockReason(request.getBlockReason());
        }

        if ("COMPLETED".equals(newStatus)) {
            if ((request.getCompletionEvidence() == null || request.getCompletionEvidence().isBlank()) &&
                (request.getCompletionNotes() == null || request.getCompletionNotes().isBlank())) {
                throw new IllegalArgumentException("Completion evidence or completion notes required to complete an action item.");
            }
            entity.setCompletedAt(LocalDateTime.now());
            if (request.getCompletionNotes() != null) entity.setCompletionNotes(request.getCompletionNotes());
            if (request.getCompletionEvidence() != null) entity.setCompletionEvidence(request.getCompletionEvidence());
        }

        entity.setStatus(newStatus);
        entity.setUpdatedAt(LocalDateTime.now());
        ImprovementActionEntity saved = actionRepository.save(entity);

        recordAudit("ACTION", actionId, "ACTION_STATUS_CHANGED", actorId, actorName,
                "Updated action item status to: " + newStatus);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ImprovementActionDto> getActionsByPlan(String planId) {
        return actionRepository.findByPlan_PlanIdOrderByCreatedAtAsc(planId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ImprovementActionDto> searchActions(Long assignedOwnerId, String status, Pageable pageable) {
        return actionRepository.searchActions(assignedOwnerId, status, pageable)
                .map(this::toDto);
    }

    private ImprovementObjectiveDto toDto(ImprovementObjectiveEntity e) {
        if (e == null) return null;
        return ImprovementObjectiveDto.builder()
                .objectiveId(e.getObjectiveId())
                .planId(e.getPlan().getPlanId())
                .title(e.getTitle())
                .description(e.getDescription())
                .dimension(e.getDimension())
                .measurementSource(e.getMeasurementSource())
                .measurementUnit(e.getMeasurementUnit())
                .measurementDirection(e.getMeasurementDirection())
                .baselineValue(e.getBaselineValue())
                .targetValue(e.getTargetValue())
                .currentValue(e.getCurrentValue())
                .startDate(e.getStartDate())
                .dueDate(e.getDueDate())
                .status(e.getStatus())
                .verificationMethod(e.getVerificationMethod())
                .outcome(e.getOutcome())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private ImprovementActionDto toDto(ImprovementActionEntity e) {
        if (e == null) return null;
        return ImprovementActionDto.builder()
                .actionId(e.getActionId())
                .planId(e.getPlan().getPlanId())
                .objectiveId(e.getObjectiveId())
                .title(e.getTitle())
                .description(e.getDescription())
                .assignedOwnerId(e.getAssignedOwnerId())
                .dueDate(e.getDueDate())
                .priority(e.getPriority())
                .status(e.getStatus())
                .blockReason(e.getBlockReason())
                .completionNotes(e.getCompletionNotes())
                .completionEvidence(e.getCompletionEvidence())
                .completedAt(e.getCompletedAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private void recordAudit(String entityType, String entityId, String action, Long actorId, String actorName, String summary) {
        try {
            ImprovementAuditEventEntity event = ImprovementAuditEventEntity.builder()
                    .eventId("EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .entityType(entityType)
                    .entityId(entityId)
                    .action(action)
                    .actorId(actorId)
                    .actorName(actorName)
                    .summary(summary)
                    .createdAt(LocalDateTime.now())
                    .build();
            auditEventRepository.save(event);
        } catch (Exception ex) {
            log.warn("Failed to record QIP audit event: {}", ex.getMessage());
        }
    }
}

