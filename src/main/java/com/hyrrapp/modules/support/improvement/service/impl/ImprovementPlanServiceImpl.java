package com.hyrrapp.modules.support.improvement.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.support.improvement.dto.CreatePlanRequest;
import com.hyrrapp.modules.support.improvement.dto.ImprovementPlanDto;
import com.hyrrapp.modules.support.improvement.dto.UpdatePlanRequest;
import com.hyrrapp.modules.support.improvement.entity.ImprovementAuditEventEntity;
import com.hyrrapp.modules.support.improvement.entity.ImprovementPlanEntity;
import com.hyrrapp.modules.support.improvement.repository.ImprovementAuditEventRepository;
import com.hyrrapp.modules.support.improvement.repository.ImprovementPlanRepository;
import com.hyrrapp.modules.support.improvement.service.ImprovementPlanService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImprovementPlanServiceImpl implements ImprovementPlanService {

    private final ImprovementPlanRepository planRepository;
    private final ImprovementAuditEventRepository auditEventRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public ImprovementPlanDto createPlan(CreatePlanRequest request, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        String planId = "QIP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ImprovementPlanEntity entity = ImprovementPlanEntity.builder()
                .planId(planId)
                .companyId(request.getCompanyId() != null ? request.getCompanyId() : "ALL")
                .title(request.getTitle())
                .description(request.getDescription())
                .planType(request.getPlanType().toUpperCase())
                .businessJustification(request.getBusinessJustification())
                .targetType(request.getTargetType().toUpperCase())
                .targetAgentId(request.getTargetAgentId())
                .targetTeamId(request.getTargetTeamId())
                .priority(request.getPriority() != null ? request.getPriority().toUpperCase() : "MEDIUM")
                .status("DRAFT")
                .planOwnerId(actorId)
                .responsibleManagerId(request.getResponsibleManagerId() != null ? request.getResponsibleManagerId() : actorId)
                .plannedStartDate(request.getPlannedStartDate() != null ? request.getPlannedStartDate() : LocalDate.now())
                .targetCompletionDate(request.getTargetCompletionDate() != null ? request.getTargetCompletionDate() : LocalDate.now().plusDays(30))
                .version(1)
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ImprovementPlanEntity saved = planRepository.save(entity);

        recordAudit("PLAN", planId, "PLAN_CREATED", actorId, actorName,
                "Created improvement plan draft: " + entity.getTitle());
        log.info("Created improvement plan {} by user {}", planId, actorId);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ImprovementPlanDto getPlan(String planId) {
        ImprovementPlanEntity entity = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));
        return toDto(entity);
    }

    @Override
    @Transactional
    public ImprovementPlanDto updatePlan(String planId, UpdatePlanRequest request, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementPlanEntity entity = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        if (!"DRAFT".equals(entity.getStatus()) && !"PENDING_APPROVAL".equals(entity.getStatus())) {
            throw new IllegalStateException("Only draft or pending plans can have primary fields updated. Current: " + entity.getStatus());
        }

        if (request.getTitle() != null && !request.getTitle().isBlank()) entity.setTitle(request.getTitle());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getBusinessJustification() != null) entity.setBusinessJustification(request.getBusinessJustification());
        if (request.getPriority() != null) entity.setPriority(request.getPriority().toUpperCase());
        if (request.getResponsibleManagerId() != null) entity.setResponsibleManagerId(request.getResponsibleManagerId());
        if (request.getPlannedStartDate() != null) entity.setPlannedStartDate(request.getPlannedStartDate());
        if (request.getTargetCompletionDate() != null) entity.setTargetCompletionDate(request.getTargetCompletionDate());

        entity.setUpdatedAt(LocalDateTime.now());
        ImprovementPlanEntity saved = planRepository.save(entity);

        recordAudit("PLAN", planId, "PLAN_UPDATED", actorId, actorName, "Updated improvement plan details");
        return toDto(saved);
    }

    @Override
    @Transactional
    public ImprovementPlanDto submitPlan(String planId, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementPlanEntity entity = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        if (!"DRAFT".equals(entity.getStatus())) {
            throw new IllegalStateException("Only DRAFT plans can be submitted for approval. Current status: " + entity.getStatus());
        }

        entity.setStatus("PENDING_APPROVAL");
        entity.setUpdatedAt(LocalDateTime.now());
        ImprovementPlanEntity saved = planRepository.save(entity);

        recordAudit("PLAN", planId, "PLAN_SUBMITTED", actorId, actorName, "Submitted plan for management approval");
        sendNotification(entity.getResponsibleManagerId(), "Improvement Plan Awaiting Approval",
                "Plan " + entity.getTitle() + " (" + planId + ") submitted for your review.", planId);

        return toDto(saved);
    }

    @Override
    @Transactional
    public ImprovementPlanDto approvePlan(String planId, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementPlanEntity entity = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        if (!"PENDING_APPROVAL".equals(entity.getStatus())) {
            throw new IllegalStateException("Only PENDING_APPROVAL plans can be approved. Current: " + entity.getStatus());
        }

        // Separation of duties: Creator/owner cannot approve their own plan
        if (actorId != null && actorId.equals(entity.getCreatedById())) {
            throw new IllegalStateException("Separation of duties violation: Plan creator cannot approve their own improvement plan.");
        }

        entity.setStatus("APPROVED");
        entity.setUpdatedAt(LocalDateTime.now());
        ImprovementPlanEntity saved = planRepository.save(entity);

        recordAudit("PLAN", planId, "PLAN_APPROVED", actorId, actorName, "Approved improvement plan");
        sendNotification(entity.getPlanOwnerId(), "Improvement Plan Approved",
                "Plan " + entity.getTitle() + " (" + planId + ") has been approved.", planId);

        return toDto(saved);
    }

    @Override
    @Transactional
    public ImprovementPlanDto rejectPlan(String planId, String reason, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementPlanEntity entity = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        if (!"PENDING_APPROVAL".equals(entity.getStatus())) {
            throw new IllegalStateException("Only PENDING_APPROVAL plans can be rejected. Current: " + entity.getStatus());
        }

        entity.setStatus("DRAFT");
        entity.setUpdatedAt(LocalDateTime.now());
        ImprovementPlanEntity saved = planRepository.save(entity);

        recordAudit("PLAN", planId, "PLAN_REJECTED", actorId, actorName, "Rejected plan: " + reason);
        sendNotification(entity.getPlanOwnerId(), "Improvement Plan Rejected",
                "Plan " + entity.getTitle() + " returned to draft: " + reason, planId);

        return toDto(saved);
    }

    @Override
    @Transactional
    public ImprovementPlanDto activatePlan(String planId, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementPlanEntity entity = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        if (!"APPROVED".equals(entity.getStatus()) && !"ON_HOLD".equals(entity.getStatus())) {
            throw new IllegalStateException("Only APPROVED or ON_HOLD plans can be activated. Current: " + entity.getStatus());
        }

        entity.setStatus("ACTIVE");
        entity.setUpdatedAt(LocalDateTime.now());
        ImprovementPlanEntity saved = planRepository.save(entity);

        recordAudit("PLAN", planId, "PLAN_ACTIVATED", actorId, actorName, "Activated improvement plan");
        return toDto(saved);
    }

    @Override
    @Transactional
    public ImprovementPlanDto holdPlan(String planId, String reason, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementPlanEntity entity = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        if (!"ACTIVE".equals(entity.getStatus())) {
            throw new IllegalStateException("Only ACTIVE plans can be placed on hold. Current: " + entity.getStatus());
        }

        entity.setStatus("ON_HOLD");
        entity.setUpdatedAt(LocalDateTime.now());
        ImprovementPlanEntity saved = planRepository.save(entity);

        recordAudit("PLAN", planId, "PLAN_PAUSED", actorId, actorName, "Placed plan on hold: " + reason);
        return toDto(saved);
    }

    @Override
    @Transactional
    public ImprovementPlanDto resumePlan(String planId, UserPrincipal principal) {
        return activatePlan(planId, principal);
    }

    @Override
    @Transactional
    public ImprovementPlanDto cancelPlan(String planId, String reason, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementPlanEntity entity = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        if ("COMPLETED".equals(entity.getStatus())) {
            throw new IllegalStateException("Cannot cancel a completed plan.");
        }

        entity.setStatus("CANCELLED");
        entity.setCompletionSummary("Cancelled: " + (reason != null ? reason : "No reason provided"));
        entity.setActualCompletionDate(LocalDate.now());
        entity.setUpdatedAt(LocalDateTime.now());
        ImprovementPlanEntity saved = planRepository.save(entity);

        recordAudit("PLAN", planId, "PLAN_CANCELLED", actorId, actorName, "Cancelled plan: " + reason);
        return toDto(saved);
    }

    @Override
    @Transactional
    public ImprovementPlanDto completePlan(String planId, String completionSummary, String overallOutcome, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ImprovementPlanEntity entity = planRepository.findByPlanId(planId)
                .orElseThrow(() -> new IllegalArgumentException("Improvement plan not found: " + planId));

        if (!"ACTIVE".equals(entity.getStatus()) && !"UNDER_REVIEW".equals(entity.getStatus())) {
            throw new IllegalStateException("Only ACTIVE or UNDER_REVIEW plans can be completed. Current: " + entity.getStatus());
        }

        if (overallOutcome == null || overallOutcome.isBlank()) {
            throw new IllegalArgumentException("Overall outcome assessment is required to complete an improvement plan.");
        }

        entity.setStatus("COMPLETED");
        entity.setCompletionSummary(completionSummary != null ? completionSummary : "Plan completed with outcome: " + overallOutcome);
        entity.setOverallOutcome(overallOutcome.toUpperCase());
        entity.setActualCompletionDate(LocalDate.now());
        entity.setUpdatedAt(LocalDateTime.now());
        ImprovementPlanEntity saved = planRepository.save(entity);

        recordAudit("PLAN", planId, "PLAN_COMPLETED", actorId, actorName,
                "Completed improvement plan with outcome: " + overallOutcome);

        sendNotification(entity.getPlanOwnerId(), "Improvement Plan Completed",
                "Plan " + entity.getTitle() + " has completed with outcome: " + overallOutcome, planId);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ImprovementPlanDto> searchPlans(String companyId, String status, String planType, Long targetAgentId, Pageable pageable) {
        return planRepository.searchPlans(companyId, status, planType, targetAgentId, pageable)
                .map(this::toDto);
    }

    private ImprovementPlanDto toDto(ImprovementPlanEntity e) {
        if (e == null) return null;
        return ImprovementPlanDto.builder()
                .planId(e.getPlanId())
                .companyId(e.getCompanyId())
                .title(e.getTitle())
                .description(e.getDescription())
                .planType(e.getPlanType())
                .businessJustification(e.getBusinessJustification())
                .targetType(e.getTargetType())
                .targetAgentId(e.getTargetAgentId())
                .targetTeamId(e.getTargetTeamId())
                .priority(e.getPriority())
                .status(e.getStatus())
                .planOwnerId(e.getPlanOwnerId())
                .responsibleManagerId(e.getResponsibleManagerId())
                .plannedStartDate(e.getPlannedStartDate())
                .targetCompletionDate(e.getTargetCompletionDate())
                .actualCompletionDate(e.getActualCompletionDate())
                .completionSummary(e.getCompletionSummary())
                .overallOutcome(e.getOverallOutcome())
                .version(e.getVersion())
                .createdById(e.getCreatedById())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .objectives(Collections.emptyList())
                .actions(Collections.emptyList())
                .evidenceReferences(Collections.emptyList())
                .assessments(Collections.emptyList())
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

    private void sendNotification(Long userId, String title, String message, String planId) {
        try {
            if (notificationService != null && userId != null) {
                CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                        .userId(userId)
                        .type(NotificationType.GENERAL)
                        .title(title)
                        .message(message)
                        .idempotencyKey("QIP-NOTIF-" + planId + "-" + System.currentTimeMillis())
                        .build();
                notificationService.createNotification(cmd);
            }
        } catch (Exception ex) {
            log.warn("Failed to send notification for QIP plan {}: {}", planId, ex.getMessage());
        }
    }
}

