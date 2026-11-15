package com.hyrrapp.modules.support.improvement.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.support.improvement.dto.CreateProcessProposalRequest;
import com.hyrrapp.modules.support.improvement.dto.ProcessInitiativeDto;
import com.hyrrapp.modules.support.improvement.dto.ReviewProcessProposalRequest;
import com.hyrrapp.modules.support.improvement.dto.RollbackProcessRequest;
import com.hyrrapp.modules.support.improvement.entity.ImprovementAuditEventEntity;
import com.hyrrapp.modules.support.improvement.entity.ProcessApprovalEntity;
import com.hyrrapp.modules.support.improvement.entity.ProcessInitiativeEntity;
import com.hyrrapp.modules.support.improvement.entity.ProcessRollbackEntity;
import com.hyrrapp.modules.support.improvement.repository.ImprovementAuditEventRepository;
import com.hyrrapp.modules.support.improvement.repository.ProcessApprovalRepository;
import com.hyrrapp.modules.support.improvement.repository.ProcessInitiativeRepository;
import com.hyrrapp.modules.support.improvement.repository.ProcessRollbackRepository;
import com.hyrrapp.modules.support.improvement.service.ProcessOptimizationService;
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

@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessOptimizationServiceImpl implements ProcessOptimizationService {

    private final ProcessInitiativeRepository initiativeRepository;
    private final ProcessApprovalRepository approvalRepository;
    private final ProcessRollbackRepository rollbackRepository;
    private final ImprovementAuditEventRepository auditEventRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public ProcessInitiativeDto createProposal(CreateProcessProposalRequest request, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "Proposer";

        String initiativeId = "QPI-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ProcessInitiativeEntity entity = ProcessInitiativeEntity.builder()
                .initiativeId(initiativeId)
                .title(request.getTitle())
                .problemStatement(request.getProblemStatement())
                .businessJustification(request.getBusinessJustification())
                .affectedProcess(request.getAffectedProcess())
                .companyId(request.getCompanyId() != null ? request.getCompanyId() : "ALL")
                .affectedQueueOrTeam(request.getAffectedQueueOrTeam())
                .proposedChange(request.getProposedChange())
                .expectedBenefits(request.getExpectedBenefits())
                .riskAssessment(request.getRiskAssessment())
                .dependencies(request.getDependencies())
                .successCriteria(request.getSuccessCriteria())
                .pilotScope(request.getPilotScope())
                .status("UNDER_REVIEW")
                .proposerId(actorId)
                .plannedStartDate(request.getPlannedStartDate() != null ? request.getPlannedStartDate() : LocalDate.now())
                .targetCompletionDate(request.getTargetCompletionDate() != null ? request.getTargetCompletionDate() : LocalDate.now().plusDays(60))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ProcessInitiativeEntity saved = initiativeRepository.save(entity);

        recordAudit("PROCESS_INITIATIVE", initiativeId, "PROPOSAL_CREATED", actorId, actorName,
                "Created process improvement proposal: " + entity.getTitle());

        return toDto(saved);
    }

    @Override
    @Transactional
    public ProcessInitiativeDto reviewProposal(String initiativeId, ReviewProcessProposalRequest request, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "Approver";

        ProcessInitiativeEntity entity = initiativeRepository.findByInitiativeId(initiativeId)
                .orElseThrow(() -> new IllegalArgumentException("Process initiative not found: " + initiativeId));

        // Separation of duties: Proposer cannot approve their own process change proposal
        if (actorId != null && actorId.equals(entity.getProposerId())) {
            throw new IllegalStateException("Separation of duties violation: Proposer cannot approve their own process improvement proposal.");
        }

        String decision = request.getDecision().toUpperCase();
        String approvalId = "APV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ProcessApprovalEntity approval = ProcessApprovalEntity.builder()
                .approvalId(approvalId)
                .initiative(entity)
                .decision(decision)
                .approverId(actorId)
                .approverName(actorName)
                .decisionReason(request.getDecisionReason())
                .conditions(request.getConditions())
                .decidedAt(LocalDateTime.now())
                .build();
        approvalRepository.save(approval);

        if ("APPROVED".equals(decision)) {
            entity.setStatus("APPROVED");
            entity.setApproverId(actorId);
        } else if ("REJECTED".equals(decision)) {
            entity.setStatus("REJECTED");
        } else {
            entity.setStatus("UNDER_REVIEW");
        }

        entity.setUpdatedAt(LocalDateTime.now());
        ProcessInitiativeEntity saved = initiativeRepository.save(entity);

        recordAudit("PROCESS_INITIATIVE", initiativeId, "PROPOSAL_REVIEWED", actorId, actorName,
                "Reviewed proposal with decision: " + decision + ". Reason: " + request.getDecisionReason());

        sendNotification(entity.getProposerId(), "Process Initiative " + decision,
                "Initiative '" + entity.getTitle() + "' was reviewed with decision: " + decision, initiativeId);

        return toDto(saved);
    }

    @Override
    @Transactional
    public ProcessInitiativeDto startPilot(String initiativeId, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ProcessInitiativeEntity entity = initiativeRepository.findByInitiativeId(initiativeId)
                .orElseThrow(() -> new IllegalArgumentException("Process initiative not found: " + initiativeId));

        if (!"APPROVED".equals(entity.getStatus())) {
            throw new IllegalStateException("Only APPROVED initiatives can enter pilot/in-progress state. Current: " + entity.getStatus());
        }

        entity.setStatus("IN_PROGRESS");
        entity.setUpdatedAt(LocalDateTime.now());
        ProcessInitiativeEntity saved = initiativeRepository.save(entity);

        recordAudit("PROCESS_INITIATIVE", initiativeId, "PILOT_STARTED", actorId, actorName,
                "Started rollout/pilot for process initiative");

        return toDto(saved);
    }

    @Override
    @Transactional
    public ProcessInitiativeDto completeInitiative(String initiativeId, String outcomeSummary, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ProcessInitiativeEntity entity = initiativeRepository.findByInitiativeId(initiativeId)
                .orElseThrow(() -> new IllegalArgumentException("Process initiative not found: " + initiativeId));

        if (!"IN_PROGRESS".equals(entity.getStatus()) && !"VALIDATING".equals(entity.getStatus())) {
            throw new IllegalStateException("Only IN_PROGRESS or VALIDATING initiatives can be completed. Current: " + entity.getStatus());
        }

        entity.setStatus("COMPLETED");
        entity.setOutcomeSummary(outcomeSummary != null ? outcomeSummary : "Completed successfully");
        entity.setActualCompletionDate(LocalDate.now());
        entity.setUpdatedAt(LocalDateTime.now());
        ProcessInitiativeEntity saved = initiativeRepository.save(entity);

        recordAudit("PROCESS_INITIATIVE", initiativeId, "INITIATIVE_COMPLETED", actorId, actorName,
                "Completed process improvement initiative: " + outcomeSummary);

        return toDto(saved);
    }

    @Override
    @Transactional
    public ProcessInitiativeDto rollbackInitiative(String initiativeId, RollbackProcessRequest request, UserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "System";

        ProcessInitiativeEntity entity = initiativeRepository.findByInitiativeId(initiativeId)
                .orElseThrow(() -> new IllegalArgumentException("Process initiative not found: " + initiativeId));

        String rollbackId = "RB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ProcessRollbackEntity rollback = ProcessRollbackEntity.builder()
                .rollbackId(rollbackId)
                .initiative(entity)
                .rollbackReason(request.getRollbackReason())
                .actorId(actorId)
                .actorName(actorName)
                .rollbackTimestamp(LocalDateTime.now())
                .outcomeNotes(request.getOutcomeNotes())
                .build();
        rollbackRepository.save(rollback);

        entity.setStatus("ROLLED_BACK");
        entity.setOutcomeSummary("Rolled back: " + request.getRollbackReason());
        entity.setUpdatedAt(LocalDateTime.now());
        ProcessInitiativeEntity saved = initiativeRepository.save(entity);

        recordAudit("PROCESS_INITIATIVE", initiativeId, "INITIATIVE_ROLLED_BACK", actorId, actorName,
                "Initiative rolled back. Reason: " + request.getRollbackReason());

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ProcessInitiativeDto getInitiative(String initiativeId) {
        ProcessInitiativeEntity entity = initiativeRepository.findByInitiativeId(initiativeId)
                .orElseThrow(() -> new IllegalArgumentException("Process initiative not found: " + initiativeId));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProcessInitiativeDto> searchInitiatives(String companyId, String status, Pageable pageable) {
        return initiativeRepository.searchInitiatives(companyId, status, pageable)
                .map(this::toDto);
    }

    private ProcessInitiativeDto toDto(ProcessInitiativeEntity e) {
        if (e == null) return null;
        return ProcessInitiativeDto.builder()
                .initiativeId(e.getInitiativeId())
                .title(e.getTitle())
                .problemStatement(e.getProblemStatement())
                .businessJustification(e.getBusinessJustification())
                .affectedProcess(e.getAffectedProcess())
                .companyId(e.getCompanyId())
                .affectedQueueOrTeam(e.getAffectedQueueOrTeam())
                .proposedChange(e.getProposedChange())
                .expectedBenefits(e.getExpectedBenefits())
                .riskAssessment(e.getRiskAssessment())
                .dependencies(e.getDependencies())
                .successCriteria(e.getSuccessCriteria())
                .pilotScope(e.getPilotScope())
                .status(e.getStatus())
                .proposerId(e.getProposerId())
                .approverId(e.getApproverId())
                .plannedStartDate(e.getPlannedStartDate())
                .targetCompletionDate(e.getTargetCompletionDate())
                .actualCompletionDate(e.getActualCompletionDate())
                .outcomeSummary(e.getOutcomeSummary())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .approvals(Collections.emptyList())
                .rollbacks(Collections.emptyList())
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

    private void sendNotification(Long userId, String title, String message, String initiativeId) {
        try {
            if (notificationService != null && userId != null) {
                CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                        .userId(userId)
                        .type(NotificationType.GENERAL)
                        .title(title)
                        .message(message)
                        .idempotencyKey("QPI-NOTIF-" + initiativeId + "-" + System.currentTimeMillis())
                        .build();
                notificationService.createNotification(cmd);
            }
        } catch (Exception ex) {
            log.warn("Failed to send notification for process initiative {}: {}", initiativeId, ex.getMessage());
        }
    }
}

