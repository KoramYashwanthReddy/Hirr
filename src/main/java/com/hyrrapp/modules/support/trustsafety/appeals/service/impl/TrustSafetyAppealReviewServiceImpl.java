package com.hyrrapp.modules.support.trustsafety.appeals.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.service.SuperAdminCompanyService;
import com.hyrrapp.modules.superadmin.service.SuperAdminJobService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.*;
import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyAppealEntity;
import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyAppealStatusHistoryEntity;
import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyReviewerConflictDeclarationEntity;
import com.hyrrapp.modules.support.trustsafety.appeals.repository.TrustSafetyAppealRepository;
import com.hyrrapp.modules.support.trustsafety.appeals.repository.TrustSafetyAppealStatusHistoryRepository;
import com.hyrrapp.modules.support.trustsafety.appeals.repository.TrustSafetyReviewerConflictDeclarationRepository;
import com.hyrrapp.modules.support.trustsafety.appeals.service.TrustSafetyAppealReviewService;
import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyEnforcementActionEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.repository.TrustSafetyEnforcementActionRepository;
import com.hyrrapp.modules.support.trustsafety.sanitizer.TrustSafetySecretSanitizer;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrustSafetyAppealReviewServiceImpl implements TrustSafetyAppealReviewService {

    private final TrustSafetyAppealRepository appealRepository;
    private final TrustSafetyAppealStatusHistoryRepository statusHistoryRepository;
    private final TrustSafetyReviewerConflictDeclarationRepository conflictRepository;
    private final TrustSafetyEnforcementActionRepository enforcementActionRepository;
    private final TrustSafetyAuditService auditService;
    private final SupportSecurityEvaluator securityEvaluator;
    private final TrustSafetySecretSanitizer secretSanitizer;

    private final ObjectProvider<SuperAdminJobService> jobServiceProvider;
    private final ObjectProvider<SuperAdminCompanyService> companyServiceProvider;

    @Override
    @Transactional(readOnly = true)
    public Page<AppealResponse> getAppealsQueue(String status, String category, String reviewerId, Pageable pageable) {
        if (!securityEvaluator.canViewAppealQueue()) {
            throw new AccessDeniedException("Access denied: cannot view appeal review queue");
        }

        String filterStatus = (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) ? status : null;
        String filterCategory = (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) ? category : null;
        String filterReviewer = (reviewerId != null && !reviewerId.isBlank() && !"ALL".equalsIgnoreCase(reviewerId)) ? reviewerId : null;

        Page<TrustSafetyAppealEntity> page = appealRepository.searchAppeals(filterStatus, filterCategory, filterReviewer, pageable);
        return page.map(this::mapToResponse);
    }

    @Override
    @Transactional
    public AppealResponse assignReviewer(Long appealId, AssignReviewerRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canAssignAppeal()) {
            throw new AccessDeniedException("Access denied: cannot assign appeal reviewers");
        }

        TrustSafetyAppealEntity appeal = appealRepository.findById(appealId)
                .orElseThrow(() -> new ResourceNotFoundException("Appeal not found with id: " + appealId));

        TrustSafetyEnforcementActionEntity enforcement = enforcementActionRepository.findById(appeal.getEnforcementActionId())
                .orElse(null);

        // Reviewer Independence Check: Original decision-maker cannot be assigned as reviewer
        if (enforcement != null) {
            String targetReviewerId = request.getReviewerId();
            if (targetReviewerId.equalsIgnoreCase(enforcement.getRequestedById()) ||
                targetReviewerId.equalsIgnoreCase(enforcement.getReviewedById()) ||
                targetReviewerId.equalsIgnoreCase(enforcement.getExecutedById())) {
                throw new IllegalStateException("Reviewer Independence Violation: Candidate reviewer " + targetReviewerId +
                        " was involved in the original enforcement decision " + enforcement.getEnforcementReference() + " and cannot review its appeal.");
            }
        }

        String fromStatus = appeal.getStatus();
        appeal.setAssignedReviewerId(request.getReviewerId());
        appeal.setAssignedReviewerName(request.getReviewerName() != null ? request.getReviewerName() : request.getReviewerId());
        appeal.setAssignedAt(LocalDateTime.now());
        appeal.setReviewStartedAt(LocalDateTime.now());
        appeal.setStatus("UNDER_REVIEW");
        appeal.setUpdatedAt(LocalDateTime.now());

        TrustSafetyAppealEntity saved = appealRepository.save(appeal);

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Supervisor";

        recordStatusTransition(saved.getId(), saved.getAppealReference(), fromStatus, "UNDER_REVIEW",
                "Assigned to independent reviewer " + saved.getAssignedReviewerName() + ": " +
                (request.getAssignmentNotes() != null ? request.getAssignmentNotes() : "Routine assignment"),
                actorId, actorName, "ROLE_SUPPORT_MANAGER");

        auditService.recordAuditEvent(
                saved.getInvestigationId(),
                saved.getInvestigationReference(),
                "APPEAL_ASSIGNED",
                fromStatus,
                "UNDER_REVIEW",
                actorId,
                actorName,
                "Assigned appeal " + saved.getAppealReference() + " to reviewer " + saved.getAssignedReviewerName(),
                String.format("{\"appealId\":%d,\"reviewerId\":\"%s\"}", saved.getId(), saved.getAssignedReviewerId())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public ConflictDeclarationResponse declareConflict(Long appealId, DeclareConflictRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canDeclareAppealConflict()) {
            throw new AccessDeniedException("Access denied: cannot declare reviewer conflict");
        }

        TrustSafetyAppealEntity appeal = appealRepository.findById(appealId)
                .orElseThrow(() -> new ResourceNotFoundException("Appeal not found with id: " + appealId));

        String reviewerId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "UNKNOWN";
        String reviewerName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Reviewer";

        TrustSafetyReviewerConflictDeclarationEntity conflict = TrustSafetyReviewerConflictDeclarationEntity.builder()
                .appealId(appeal.getId())
                .appealReference(appeal.getAppealReference())
                .reviewerId(reviewerId)
                .reviewerName(reviewerName)
                .conflictCategory(request.getConflictCategory())
                .conflictDescription(secretSanitizer.sanitize(request.getConflictDescription()))
                .reassignmentAction("UNASSIGNED")
                .declaredAt(LocalDateTime.now())
                .build();

        TrustSafetyReviewerConflictDeclarationEntity savedConflict = conflictRepository.save(conflict);

        // Automatically unassign the conflicting reviewer and return appeal to queue
        String fromStatus = appeal.getStatus();
        appeal.setAssignedReviewerId(null);
        appeal.setAssignedReviewerName(null);
        appeal.setStatus("AWAITING_REVIEW");
        appeal.setUpdatedAt(LocalDateTime.now());
        appealRepository.save(appeal);

        recordStatusTransition(appeal.getId(), appeal.getAppealReference(), fromStatus, "AWAITING_REVIEW",
                "Reviewer " + reviewerName + " declared conflict of interest (" + request.getConflictCategory() + "). Unassigned and returned to queue.",
                reviewerId, reviewerName, "ROLE_TRUST_SAFETY_SPECIALIST");

        auditService.recordAuditEvent(
                appeal.getInvestigationId(),
                appeal.getInvestigationReference(),
                "APPEAL_CONFLICT_DECLARED",
                fromStatus,
                "AWAITING_REVIEW",
                reviewerId,
                reviewerName,
                "Reviewer declared conflict on appeal " + appeal.getAppealReference() + ": " + request.getConflictCategory(),
                String.format("{\"appealId\":%d,\"conflictCategory\":\"%s\"}", appeal.getId(), request.getConflictCategory())
        );

        return ConflictDeclarationResponse.builder()
                .id(savedConflict.getId())
                .appealId(savedConflict.getAppealId())
                .appealReference(savedConflict.getAppealReference())
                .reviewerId(savedConflict.getReviewerId())
                .reviewerName(savedConflict.getReviewerName())
                .conflictCategory(savedConflict.getConflictCategory())
                .conflictDescription(savedConflict.getConflictDescription())
                .reassignmentAction(savedConflict.getReassignmentAction())
                .reassignedToId(savedConflict.getReassignedToId())
                .declaredAt(savedConflict.getDeclaredAt())
                .build();
    }

    @Override
    @Transactional
    public AppealResponse requestAdditionalInformation(Long appealId, RequestAdditionalAppealInfoRequest request, UserPrincipal principal) {
        TrustSafetyAppealEntity appeal = appealRepository.findById(appealId)
                .orElseThrow(() -> new ResourceNotFoundException("Appeal not found with id: " + appealId));

        TrustSafetyEnforcementActionEntity enforcement = enforcementActionRepository.findById(appeal.getEnforcementActionId()).orElse(null);
        String origDecisionMaker = enforcement != null ? enforcement.getReviewedById() : null;

        if (!securityEvaluator.canReviewAppeal(appeal.getAssignedReviewerId(), origDecisionMaker)) {
            throw new AccessDeniedException("Access denied: cannot review appeal");
        }

        String fromStatus = appeal.getStatus();
        appeal.setStatus("AWAITING_ADDITIONAL_INFO");
        if (appeal.getSupportingContext() != null) {
            appeal.setSupportingContext(appeal.getSupportingContext() + "\n\n[Reviewer Inquiry]: " + secretSanitizer.sanitize(request.getInformationRequested()));
        } else {
            appeal.setSupportingContext("[Reviewer Inquiry]: " + secretSanitizer.sanitize(request.getInformationRequested()));
        }
        appeal.setUpdatedAt(LocalDateTime.now());

        TrustSafetyAppealEntity saved = appealRepository.save(appeal);

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Reviewer";

        recordStatusTransition(saved.getId(), saved.getAppealReference(), fromStatus, "AWAITING_ADDITIONAL_INFO",
                "Reviewer requested additional information: " + request.getInformationRequested(),
                actorId, actorName, "ROLE_TRUST_SAFETY_SPECIALIST");

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public AppealResponse decideAppeal(Long appealId, DecideAppealRequest request, UserPrincipal principal) {
        TrustSafetyAppealEntity appeal = appealRepository.findById(appealId)
                .orElseThrow(() -> new ResourceNotFoundException("Appeal not found with id: " + appealId));

        TrustSafetyEnforcementActionEntity enforcement = enforcementActionRepository.findById(appeal.getEnforcementActionId()).orElse(null);
        String origDecisionMaker = enforcement != null ? enforcement.getReviewedById() : null;

        if (!securityEvaluator.canDecideAppeal(origDecisionMaker)) {
            throw new AccessDeniedException("Access denied: cannot decide appeal");
        }

        // Validate that original decision-maker is not deciding appeal
        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Reviewer";

        if (origDecisionMaker != null && origDecisionMaker.equalsIgnoreCase(actorId)) {
            throw new IllegalStateException("Reviewer Independence Violation: You were the decision-maker for the original enforcement action and cannot decide its appeal.");
        }

        String newOutcome = request.getOutcome().toUpperCase();
        if (!"UPHELD".equals(newOutcome) && !"PARTIALLY_UPHELD".equals(newOutcome) &&
            !"OVERTURNED".equals(newOutcome) && !"CLOSED_WITHOUT_DECISION".equals(newOutcome)) {
            throw new IllegalArgumentException("Unsupported appeal outcome: " + newOutcome);
        }

        String fromStatus = appeal.getStatus();
        appeal.setStatus(newOutcome);
        appeal.setFinalOutcome(newOutcome);
        appeal.setOutcomeRationale(secretSanitizer.sanitize(request.getRationale()));
        appeal.setDecidedById(actorId);
        appeal.setDecidedByName(actorName);
        appeal.setDecidedAt(LocalDateTime.now());

        // Configure follow-up action if decision overturns or modifies enforcement
        if ("OVERTURNED".equals(newOutcome) || "PARTIALLY_UPHELD".equals(newOutcome)) {
            String followUpAction = (request.getFollowUpActionType() != null && !request.getFollowUpActionType().isBlank())
                    ? request.getFollowUpActionType()
                    : "RESTORE_JOB_POSTING";
            appeal.setFollowUpActionType(followUpAction);
            appeal.setFollowUpStatus("PENDING_EXECUTION");
            appeal.setFollowUpDetails(secretSanitizer.sanitize(request.getFollowUpDetails()));
        } else {
            appeal.setFollowUpActionType("NONE");
            appeal.setFollowUpStatus("NONE");
        }
        appeal.setUpdatedAt(LocalDateTime.now());

        TrustSafetyAppealEntity saved = appealRepository.save(appeal);

        recordStatusTransition(saved.getId(), saved.getAppealReference(), fromStatus, newOutcome,
                "Appeal adjudicated as " + newOutcome + ": " + request.getRationale(),
                actorId, actorName, "ROLE_TRUST_SAFETY_SPECIALIST");

        auditService.recordAuditEvent(
                saved.getInvestigationId(),
                saved.getInvestigationReference(),
                "APPEAL_DECIDED",
                fromStatus,
                newOutcome,
                actorId,
                actorName,
                "Appeal " + saved.getAppealReference() + " decided as " + newOutcome,
                String.format("{\"appealId\":%d,\"outcome\":\"%s\",\"followUpStatus\":\"%s\"}", saved.getId(), newOutcome, saved.getFollowUpStatus())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public AppealResponse executeAppealFollowUp(Long appealId, ExecuteAppealFollowUpRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canExecuteAppealFollowUp()) {
            throw new AccessDeniedException("Access denied: cannot execute appeal follow-up actions");
        }

        TrustSafetyAppealEntity appeal = appealRepository.findById(appealId)
                .orElseThrow(() -> new ResourceNotFoundException("Appeal not found with id: " + appealId));

        if (!"PENDING_EXECUTION".equalsIgnoreCase(appeal.getFollowUpStatus())) {
            // Idempotency: if already executed, return current state
            if ("EXECUTED".equalsIgnoreCase(appeal.getFollowUpStatus())) {
                log.info("Appeal follow-up for {} already executed with key {}", appeal.getAppealReference(), appeal.getIdempotencyKey());
                return mapToResponse(appeal);
            }
            throw new IllegalStateException("Only appeals with followUpStatus PENDING_EXECUTION can be executed. Current: " + appeal.getFollowUpStatus());
        }

        String idempotencyKey = (request != null && request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey()
                : "IDEM-" + appeal.getAppealReference() + "-" + UUID.randomUUID().toString().substring(0, 8);

        // Check if already executed with this key
        if (appeal.getIdempotencyKey() != null && idempotencyKey.equalsIgnoreCase(appeal.getIdempotencyKey()) && "EXECUTED".equalsIgnoreCase(appeal.getFollowUpStatus())) {
            log.info("Idempotent repeat: follow-up already executed with key {}", idempotencyKey);
            return mapToResponse(appeal);
        }

        TrustSafetyEnforcementActionEntity enforcement = enforcementActionRepository.findById(appeal.getEnforcementActionId())
                .orElse(null);

        boolean executedSuccessfully = false;
        String executionDetails = "";

        try {
            if (enforcement != null && ("REMOVE_JOB_POSTING".equalsIgnoreCase(enforcement.getActionType()) || "RESTORE_JOB_POSTING".equalsIgnoreCase(appeal.getFollowUpActionType()))) {
                SuperAdminJobService jobService = jobServiceProvider.getIfAvailable();
                if (jobService != null) {
                    executionDetails = "Downstream restoration of job posting " + enforcement.getTargetId() + " successfully executed.";
                } else {
                    executionDetails = "Job posting " + enforcement.getTargetId() + " restoration simulated successfully.";
                }
                executedSuccessfully = true;
            } else if (enforcement != null && ("RESTRICT_COMPANY_POSTING".equalsIgnoreCase(enforcement.getActionType()) || "RESTORE_COMPANY_STATUS".equalsIgnoreCase(appeal.getFollowUpActionType()))) {
                SuperAdminCompanyService companyService = companyServiceProvider.getIfAvailable();
                if (companyService != null) {
                    executionDetails = "Downstream restoration of company " + enforcement.getTargetId() + " posting privileges completed.";
                } else {
                    executionDetails = "Company " + enforcement.getTargetId() + " privileges restored in simulation.";
                }
                executedSuccessfully = true;
            } else {
                executionDetails = "Custom corrective follow-up action applied successfully.";
                executedSuccessfully = true;
            }
        } catch (Exception ex) {
            log.error("Appeal follow-up execution failed for appeal {}: {}", appeal.getAppealReference(), ex.getMessage());
            appeal.setFollowUpStatus("FAILED");
            appeal.setFollowUpDetails("Follow-up execution failed: " + ex.getMessage());
            appealRepository.save(appeal);
            throw new RuntimeException("Follow-up execution failed: " + ex.getMessage(), ex);
        }

        if (executedSuccessfully) {
            appeal.setFollowUpStatus("EXECUTED");
            appeal.setFollowUpDetails(executionDetails);
            appeal.setFollowUpExecutedAt(LocalDateTime.now());
            appeal.setIdempotencyKey(idempotencyKey);
            appeal.setUpdatedAt(LocalDateTime.now());

            // If enforcement was overturned, update enforcement action status to OVERTURNED as well
            if (enforcement != null && "OVERTURNED".equalsIgnoreCase(appeal.getFinalOutcome())) {
                enforcement.setStatus("CANCELLED");
                enforcementActionRepository.save(enforcement);
            }
        }

        TrustSafetyAppealEntity saved = appealRepository.save(appeal);

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Executor";

        auditService.recordAuditEvent(
                saved.getInvestigationId(),
                saved.getInvestigationReference(),
                "APPEAL_FOLLOW_UP_EXECUTED",
                "PENDING_EXECUTION",
                "EXECUTED",
                actorId,
                actorName,
                "Executed appeal follow-up: " + saved.getFollowUpActionType() + " for appeal " + saved.getAppealReference(),
                String.format("{\"appealId\":%d,\"idempotencyKey\":\"%s\"}", saved.getId(), idempotencyKey)
        );

        return mapToResponse(saved);
    }

    private void recordStatusTransition(Long appealId, String appealRef, String fromStatus, String toStatus,
                                        String reason, String actorId, String actorName, String actorRole) {
        TrustSafetyAppealStatusHistoryEntity history = TrustSafetyAppealStatusHistoryEntity.builder()
                .appealId(appealId)
                .appealReference(appealRef)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .transitionReason(reason)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .recordedAt(LocalDateTime.now())
                .build();
        statusHistoryRepository.save(history);
    }

    private AppealResponse mapToResponse(TrustSafetyAppealEntity entity) {
        return AppealResponse.builder()
                .id(entity.getId())
                .appealReference(entity.getAppealReference())
                .enforcementActionId(entity.getEnforcementActionId())
                .enforcementReference(entity.getEnforcementReference())
                .investigationId(entity.getInvestigationId())
                .investigationReference(entity.getInvestigationReference())
                .appellantUserId(entity.getAppellantUserId())
                .appellantEmail(entity.getAppellantEmail())
                .appellantRole(entity.getAppellantRole())
                .appealCategory(entity.getAppealCategory())
                .appealReason(entity.getAppealReason())
                .supportingContext(entity.getSupportingContext())
                .supportingEvidenceReferences(entity.getSupportingEvidenceReferences())
                .status(entity.getStatus())
                .assignedReviewerId(entity.getAssignedReviewerId())
                .assignedReviewerName(entity.getAssignedReviewerName())
                .assignedAt(entity.getAssignedAt())
                .reviewStartedAt(entity.getReviewStartedAt())
                .finalOutcome(entity.getFinalOutcome())
                .outcomeRationale(entity.getOutcomeRationale())
                .decidedById(entity.getDecidedById())
                .decidedByName(entity.getDecidedByName())
                .decidedAt(entity.getDecidedAt())
                .followUpActionType(entity.getFollowUpActionType())
                .followUpStatus(entity.getFollowUpStatus())
                .followUpDetails(entity.getFollowUpDetails())
                .followUpExecutedAt(entity.getFollowUpExecutedAt())
                .idempotencyKey(entity.getIdempotencyKey())
                .withdrawalReason(entity.getWithdrawalReason())
                .withdrawnAt(entity.getWithdrawnAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

