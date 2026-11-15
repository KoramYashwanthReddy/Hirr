package com.hyrrapp.modules.support.incident.review.service.impl;

import com.hyrrapp.modules.support.incident.review.dto.*;
import com.hyrrapp.modules.support.incident.review.entity.CorrectivePreventiveActionEntity;
import com.hyrrapp.modules.support.incident.review.entity.PostIncidentReviewEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewAuditLogEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewFindingEntity;
import com.hyrrapp.modules.support.incident.review.repository.CorrectivePreventiveActionRepository;
import com.hyrrapp.modules.support.incident.review.repository.PostIncidentReviewRepository;
import com.hyrrapp.modules.support.incident.review.repository.ReviewAuditLogRepository;
import com.hyrrapp.modules.support.incident.review.repository.ReviewFindingRepository;
import com.hyrrapp.modules.support.incident.review.service.CorrectiveActionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CorrectiveActionServiceImpl implements CorrectiveActionService {

    private final CorrectivePreventiveActionRepository actionRepository;
    private final PostIncidentReviewRepository reviewRepository;
    private final ReviewFindingRepository findingRepository;
    private final ReviewAuditLogRepository auditLogRepository;

    @Override
    @Transactional
    public CorrectivePreventiveActionResponse createAction(Long reviewId, CreateCorrectiveActionRequest request, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + reviewId));

        if (request.getFindingId() != null) {
            findingRepository.findById(request.getFindingId())
                    .orElseThrow(() -> new IllegalArgumentException("Finding not found with id: " + request.getFindingId()));
        }

        int year = Year.now().getValue();
        long nextVal = actionRepository.count() + 1;
        String reference = String.format("ACT-%d-%04d", year, nextVal);

        int suffix = 1;
        while (actionRepository.findByActionReference(reference).isPresent()) {
            reference = String.format("ACT-%d-%04d", year, nextVal + suffix);
            suffix++;
        }

        String initialStatus = (request.getOwnerUserId() != null && !request.getOwnerUserId().isBlank())
                ? "IN_PROGRESS" : "PENDING_ASSIGNMENT";

        CorrectivePreventiveActionEntity action = CorrectivePreventiveActionEntity.builder()
                .reviewId(review.getId())
                .reviewReference(review.getReviewReference())
                .findingId(request.getFindingId())
                .actionReference(reference)
                .actionCategory(request.getActionType() != null ? request.getActionType().toUpperCase() : "CORRECTIVE")
                .title(request.getTitle())
                .description(request.getDescription() != null ? request.getDescription() : request.getTitle())
                .rationale(request.getRationale())
                .priority(request.getPriority() != null ? request.getPriority().toUpperCase() : "MEDIUM")
                .isMandatoryForReviewClosure(request.getIsMandatoryForReviewClosure() != null ? request.getIsMandatoryForReviewClosure() : true)
                .responsibleDepartment(request.getTargetDepartment())
                .ownerUserId(request.getOwnerUserId())
                .ownerName(request.getOwnerName())
                .ownerEmail(request.getOwnerEmail())
                .dueDate(request.getDueDate() != null ? request.getDueDate() : LocalDateTime.now().plusDays(30))
                .trackingTicketUrl(request.getTrackingTicketUrl())
                .status(initialStatus)
                .verificationOutcome("NOT_YET_VERIFIED")
                .requiresRework(false)
                .createdByUserId(actorUserId)
                .build();

        CorrectivePreventiveActionEntity saved = actionRepository.save(action);

        recordAudit(review.getId(), "ACTION_CREATED", "CorrectivePreventiveAction", saved.getId(),
                "Created action " + reference + " (" + saved.getTitle() + ") assigned to " +
                        (saved.getOwnerName() != null ? saved.getOwnerName() : "unassigned"),
                null, saved.getStatus(), actorUserId);

        return toActionResponse(saved);
    }

    @Override
    @Transactional
    public CorrectivePreventiveActionResponse updateAction(Long actionId, UpdateCorrectiveActionRequest request, String actorUserId) {
        CorrectivePreventiveActionEntity action = actionRepository.findById(actionId)
                .orElseThrow(() -> new IllegalArgumentException("Action not found with id: " + actionId));

        String prevStatus = action.getStatus();

        if (request.getTitle() != null) action.setTitle(request.getTitle());
        if (request.getDescription() != null) action.setDescription(request.getDescription());
        if (request.getRationale() != null) action.setRationale(request.getRationale());
        if (request.getPriority() != null) action.setPriority(request.getPriority().toUpperCase());
        if (request.getIsMandatoryForReviewClosure() != null) action.setIsMandatoryForReviewClosure(request.getIsMandatoryForReviewClosure());
        if (request.getTargetDepartment() != null) action.setTargetDepartment(request.getTargetDepartment());
        if (request.getOwnerUserId() != null) action.setOwnerUserId(request.getOwnerUserId());
        if (request.getOwnerName() != null) action.setOwnerName(request.getOwnerName());
        if (request.getOwnerEmail() != null) action.setOwnerEmail(request.getOwnerEmail());
        if (request.getDueDate() != null) action.setDueDate(request.getDueDate());
        if (request.getTrackingTicketUrl() != null) action.setTrackingTicketUrl(request.getTrackingTicketUrl());
        if (request.getStatus() != null && !request.getStatus().isBlank()) action.setStatus(request.getStatus().toUpperCase());
        if (request.getBlockerReason() != null) action.setBlockerReason(request.getBlockerReason());
        if (request.getImplementationNotes() != null) action.setImplementationNotes(request.getImplementationNotes());
        if (request.getEvidenceOfCompletion() != null) action.setEvidenceOfCompletion(request.getEvidenceOfCompletion());

        CorrectivePreventiveActionEntity saved = actionRepository.save(action);

        recordAudit(saved.getReviewId(), "ACTION_UPDATED", "CorrectivePreventiveAction", saved.getId(),
                "Updated action " + saved.getActionReference(), prevStatus, saved.getStatus(), actorUserId);

        return toActionResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CorrectivePreventiveActionResponse getActionById(Long actionId) {
        CorrectivePreventiveActionEntity action = actionRepository.findById(actionId)
                .orElseThrow(() -> new IllegalArgumentException("Action not found with id: " + actionId));
        return toActionResponse(action);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorrectivePreventiveActionResponse> listActionsForReview(Long reviewId) {
        return actionRepository.findByReviewIdOrderByCreatedAtAsc(reviewId)
                .stream()
                .map(this::toActionResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CorrectivePreventiveActionResponse> listActions(String status, String priority, String ownerUserId, Long reviewId, Pageable pageable) {
        List<CorrectivePreventiveActionEntity> all = (reviewId != null)
                ? actionRepository.findByReviewIdOrderByCreatedAtAsc(reviewId)
                : actionRepository.findAll();

        List<CorrectivePreventiveActionEntity> filtered = all.stream()
                .filter(a -> status == null || status.isBlank() || a.getStatus().equalsIgnoreCase(status))
                .filter(a -> priority == null || priority.isBlank() || a.getPriority().equalsIgnoreCase(priority))
                .filter(a -> ownerUserId == null || ownerUserId.isBlank() || (a.getOwnerUserId() != null && a.getOwnerUserId().equalsIgnoreCase(ownerUserId)))
                .sorted(Comparator.comparing(CorrectivePreventiveActionEntity::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), filtered.size());
        List<CorrectivePreventiveActionResponse> pagedResponses = (start <= end)
                ? filtered.subList(start, end).stream().map(this::toActionResponse).collect(Collectors.toList())
                : Collections.emptyList();

        return new PageImpl<>(pagedResponses, pageable, filtered.size());
    }

    @Override
    @Transactional
    public CorrectivePreventiveActionResponse submitForVerification(Long actionId, SubmitActionForVerificationRequest request, String actorUserId) {
        CorrectivePreventiveActionEntity action = actionRepository.findById(actionId)
                .orElseThrow(() -> new IllegalArgumentException("Action not found with id: " + actionId));

        if (!"IN_PROGRESS".equalsIgnoreCase(action.getStatus()) && !"REWORK_REQUIRED".equalsIgnoreCase(action.getStatus())) {
            throw new IllegalStateException("Only actions in IN_PROGRESS or REWORK_REQUIRED can be submitted for verification. Current status: " + action.getStatus());
        }

        String prevStatus = action.getStatus();
        action.setStatus("COMPLETED_PENDING_VERIFICATION");
        action.setImplementationNotes(request.getImplementationNotes());
        if (request.getEvidenceOfCompletion() != null) {
            action.setEvidenceOfCompletion(request.getEvidenceOfCompletion());
        }
        action.setCompletedAt(LocalDateTime.now());

        CorrectivePreventiveActionEntity saved = actionRepository.save(action);

        recordAudit(saved.getReviewId(), "ACTION_SUBMITTED_FOR_VERIFICATION", "CorrectivePreventiveAction", saved.getId(),
                "Action " + saved.getActionReference() + " completed and submitted for independent verification",
                prevStatus, "COMPLETED_PENDING_VERIFICATION", actorUserId);

        return toActionResponse(saved);
    }

    @Override
    @Transactional
    public CorrectivePreventiveActionResponse verifyAction(Long actionId, VerifyCorrectiveActionRequest request, String actorUserId) {
        CorrectivePreventiveActionEntity action = actionRepository.findById(actionId)
                .orElseThrow(() -> new IllegalArgumentException("Action not found with id: " + actionId));

        // INVARIANT: Separation of duties — Action owner cannot verify their own action
        if (action.getOwnerUserId() != null && action.getOwnerUserId().equalsIgnoreCase(actorUserId)) {
            throw new IllegalStateException("Independent verification required: Action owner cannot verify their own action.");
        }

        if (!"COMPLETED_PENDING_VERIFICATION".equalsIgnoreCase(action.getStatus())) {
            throw new IllegalStateException("Only actions in COMPLETED_PENDING_VERIFICATION status can be verified. Current status: " + action.getStatus());
        }

        String prevStatus = action.getStatus();
        String rating = request.getEffectiveness().toUpperCase();
        boolean requiresRework = Boolean.TRUE.equals(request.getRequiresRework()) || "INEFFECTIVE".equalsIgnoreCase(rating);

        action.setEffectiveness(rating);
        action.setVerificationNotes(request.getVerificationNotes());
        action.setVerifiedByUserId(actorUserId);
        action.setVerifiedAt(LocalDateTime.now());
        action.setRequiresRework(requiresRework);

        if (requiresRework) {
            action.setStatus("REWORK_REQUIRED");
            action.setReworkGuidance(request.getReworkGuidance() != null ? request.getReworkGuidance() : "Rework required: Action did not achieve effective outcome.");
        } else if ("EFFECTIVE".equalsIgnoreCase(rating) || "PARTIALLY_EFFECTIVE".equalsIgnoreCase(rating)) {
            action.setStatus("VERIFIED_EFFECTIVE");
            action.setReworkGuidance(null);
        } else {
            action.setStatus("VERIFIED_EFFECTIVE");
        }

        CorrectivePreventiveActionEntity saved = actionRepository.save(action);

        recordAudit(saved.getReviewId(), "ACTION_VERIFIED", "CorrectivePreventiveAction", saved.getId(),
                "Action " + saved.getActionReference() + " evaluated as " + rating +
                        (requiresRework ? " (REWORK REQUIRED)" : " (VERIFIED)"),
                prevStatus, saved.getStatus(), actorUserId);

        return toActionResponse(saved);
    }

    @Override
    @Transactional
    public void deleteAction(Long actionId, String actorUserId) {
        CorrectivePreventiveActionEntity action = actionRepository.findById(actionId)
                .orElseThrow(() -> new IllegalArgumentException("Action not found with id: " + actionId));

        actionRepository.delete(action);

        recordAudit(action.getReviewId(), "ACTION_DELETED", "CorrectivePreventiveAction", actionId,
                "Deleted action " + action.getActionReference(), action.getStatus(), null, actorUserId);
    }

    private void recordAudit(Long reviewId, String action, String entityType, Long entityId,
                             String details, String previousState, String newState, String actorUserId) {
        ReviewAuditLogEntity audit = ReviewAuditLogEntity.builder()
                .reviewId(reviewId)
                .reviewReference("PIR-" + reviewId)
                .actionType(action)
                .entityType(entityType)
                .entityId(entityId)
                .description(details)
                .previousState(previousState)
                .newState(newState)
                .actorUserId(actorUserId != null ? actorUserId : "SYSTEM")
                .actorName(actorUserId != null ? actorUserId : "SYSTEM")
                .createdAt(LocalDateTime.now())
                .build();
        auditLogRepository.save(audit);
    }

    private CorrectivePreventiveActionResponse toActionResponse(CorrectivePreventiveActionEntity entity) {
        String findingRef = null;
        if (entity.getFindingId() != null) {
            findingRef = findingRepository.findById(entity.getFindingId())
                    .map(ReviewFindingEntity::getFindingReference)
                    .orElse(null);
        }

        boolean isOverdue = entity.getDueDate() != null &&
                entity.getDueDate().isBefore(LocalDateTime.now()) &&
                !"VERIFIED_EFFECTIVE".equalsIgnoreCase(entity.getStatus()) &&
                !"CANCELLED".equalsIgnoreCase(entity.getStatus());

        return CorrectivePreventiveActionResponse.builder()
                .id(entity.getId())
                .reviewId(entity.getReviewId())
                .findingId(entity.getFindingId())
                .findingReference(findingRef)
                .actionReference(entity.getActionReference())
                .actionType(entity.getActionType())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .rationale(entity.getRationale())
                .priority(entity.getPriority())
                .isMandatoryForReviewClosure(entity.getIsMandatoryForReviewClosure())
                .targetDepartment(entity.getTargetDepartment())
                .ownerUserId(entity.getOwnerUserId())
                .ownerName(entity.getOwnerName())
                .ownerEmail(entity.getOwnerEmail())
                .dueDate(entity.getDueDate())
                .trackingTicketUrl(entity.getTrackingTicketUrl())
                .status(entity.getStatus())
                .blockerReason(entity.getBlockerReason())
                .implementationNotes(entity.getImplementationNotes())
                .evidenceOfCompletion(entity.getEvidenceOfCompletion())
                .completedAt(entity.getCompletedAt())
                .verifiedByUserId(entity.getVerifiedByUserId())
                .verifiedAt(entity.getVerifiedAt())
                .effectiveness(entity.getEffectiveness())
                .verificationNotes(entity.getVerificationNotes())
                .requiresRework(entity.getRequiresRework())
                .reworkGuidance(entity.getReworkGuidance())
                .isOverdue(isOverdue)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

