package com.hyrrapp.modules.support.trustsafety.appeals.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.*;
import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyAppealEntity;
import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyAppealStatusHistoryEntity;
import com.hyrrapp.modules.support.trustsafety.appeals.repository.TrustSafetyAppealRepository;
import com.hyrrapp.modules.support.trustsafety.appeals.repository.TrustSafetyAppealStatusHistoryRepository;
import com.hyrrapp.modules.support.trustsafety.appeals.service.TrustSafetyAppealService;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyEnforcementActionEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.repository.TrustSafetyEnforcementActionRepository;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.sanitizer.TrustSafetySecretSanitizer;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrustSafetyAppealServiceImpl implements TrustSafetyAppealService {

    private final TrustSafetyAppealRepository appealRepository;
    private final TrustSafetyAppealStatusHistoryRepository statusHistoryRepository;
    private final TrustSafetyEnforcementActionRepository enforcementActionRepository;
    private final TrustSafetyInvestigationRepository investigationRepository;
    private final TrustSafetyAuditService auditService;
    private final SupportSecurityEvaluator securityEvaluator;
    private final TrustSafetySecretSanitizer secretSanitizer;

    @Override
    @Transactional
    public AppealResponse submitAppeal(SubmitAppealRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canSubmitAppeal()) {
            throw new AccessDeniedException("Access denied: cannot submit appeals");
        }

        TrustSafetyEnforcementActionEntity enforcement = enforcementActionRepository.findById(request.getEnforcementActionId())
                .orElseThrow(() -> new ResourceNotFoundException("Enforcement action not found with id: " + request.getEnforcementActionId()));

        // Eligibility Check: Decision must have been executed or approved
        if (!"EXECUTED".equalsIgnoreCase(enforcement.getStatus()) && !"APPROVED".equalsIgnoreCase(enforcement.getStatus())) {
            throw new IllegalStateException("Only EXECUTED or APPROVED enforcement decisions are eligible for appeal. Current status: " + enforcement.getStatus());
        }

        // Duplicate Active Appeal Prevention
        long activeAppealsCount = appealRepository.countActiveAppealsForEnforcement(enforcement.getId());
        if (activeAppealsCount > 0) {
            throw new IllegalStateException("An active appeal is already in progress for enforcement action " + enforcement.getEnforcementReference());
        }

        Long appellantUserId = principal != null && principal.getId() != null ? principal.getId() : 0L;
        String appellantEmail = principal != null && principal.getUsername() != null ? principal.getUsername() : "appellant@example.com";
        String appellantRole = principal != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority()
                : "ROLE_USER";

        String appealReference = "APL-" + Year.now().getValue() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        TrustSafetyAppealEntity entity = TrustSafetyAppealEntity.builder()
                .appealReference(appealReference)
                .enforcementActionId(enforcement.getId())
                .enforcementReference(enforcement.getEnforcementReference())
                .investigationId(enforcement.getInvestigationId())
                .investigationReference(enforcement.getInvestigationReference())
                .appellantUserId(appellantUserId)
                .appellantEmail(appellantEmail)
                .appellantRole(appellantRole)
                .appealCategory(request.getAppealCategory())
                .appealReason(secretSanitizer.sanitize(request.getAppealReason()))
                .supportingContext(secretSanitizer.sanitize(request.getSupportingContext()))
                .supportingEvidenceReferences(request.getSupportingEvidenceReferences())
                .status("AWAITING_REVIEW")
                .followUpActionType("NONE")
                .followUpStatus("NONE")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        TrustSafetyAppealEntity saved = appealRepository.save(entity);

        // Record Initial History Transitions
        recordStatusTransition(saved.getId(), saved.getAppealReference(), null, "SUBMITTED",
                "Appeal submitted by appellant " + appellantEmail, String.valueOf(appellantUserId), appellantEmail, appellantRole);

        recordStatusTransition(saved.getId(), saved.getAppealReference(), "SUBMITTED", "AWAITING_REVIEW",
                "Eligibility confirmed; placed in review queue", "SYSTEM", "Trust & Safety Gateway", "ROLE_SYSTEM");

        auditService.recordAuditEvent(
                saved.getInvestigationId(),
                saved.getInvestigationReference(),
                "APPEAL_SUBMITTED",
                null,
                "AWAITING_REVIEW",
                String.valueOf(appellantUserId),
                appellantEmail,
                "Submitted appeal " + saved.getAppealReference() + " challenging " + enforcement.getEnforcementReference(),
                String.format("{\"appealId\":%d,\"category\":\"%s\"}", saved.getId(), saved.getAppealCategory())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserVisibleAppealResponse> getMyAppeals(UserPrincipal principal, Pageable pageable) {
        Long userId = principal != null && principal.getId() != null ? principal.getId() : 0L;
        Page<TrustSafetyAppealEntity> page = appealRepository.findByAppellantUserId(userId, pageable);
        return page.map(this::mapToUserVisibleResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public AppealResponse getAppealById(Long appealId, UserPrincipal principal) {
        TrustSafetyAppealEntity appeal = appealRepository.findById(appealId)
                .orElseThrow(() -> new ResourceNotFoundException("Appeal not found with id: " + appealId));

        if (!securityEvaluator.canViewAppeal(appeal.getAppellantUserId())) {
            throw new AccessDeniedException("Access denied to view appeal " + appeal.getAppealReference());
        }

        return mapToResponse(appeal);
    }

    @Override
    @Transactional(readOnly = true)
    public UserVisibleAppealResponse getMyAppealDetail(Long appealId, UserPrincipal principal) {
        TrustSafetyAppealEntity appeal = appealRepository.findById(appealId)
                .orElseThrow(() -> new ResourceNotFoundException("Appeal not found with id: " + appealId));

        Long userId = principal != null && principal.getId() != null ? principal.getId() : 0L;
        if (!userId.equals(appeal.getAppellantUserId())) {
            throw new AccessDeniedException("Access denied: cannot view another user's appeal");
        }

        return mapToUserVisibleResponse(appeal);
    }

    @Override
    @Transactional
    public AppealResponse withdrawAppeal(Long appealId, WithdrawAppealRequest request, UserPrincipal principal) {
        TrustSafetyAppealEntity appeal = appealRepository.findById(appealId)
                .orElseThrow(() -> new ResourceNotFoundException("Appeal not found with id: " + appealId));

        if (!securityEvaluator.canWithdrawAppeal(appeal.getAppellantUserId())) {
            throw new AccessDeniedException("Access denied: only the appellant can withdraw their appeal");
        }

        if ("UPHELD".equalsIgnoreCase(appeal.getStatus()) || "OVERTURNED".equalsIgnoreCase(appeal.getStatus()) ||
            "CLOSED_WITHOUT_DECISION".equalsIgnoreCase(appeal.getStatus()) || "WITHDRAWN".equalsIgnoreCase(appeal.getStatus())) {
            throw new IllegalStateException("Appeal is already finalized with status: " + appeal.getStatus());
        }

        String fromStatus = appeal.getStatus();
        appeal.setStatus("WITHDRAWN");
        appeal.setFinalOutcome("WITHDRAWN");
        appeal.setWithdrawalReason(secretSanitizer.sanitize(request.getWithdrawalReason()));
        appeal.setWithdrawnAt(LocalDateTime.now());
        appeal.setUpdatedAt(LocalDateTime.now());

        TrustSafetyAppealEntity saved = appealRepository.save(appeal);

        Long actorId = principal != null && principal.getId() != null ? principal.getId() : 0L;
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Appellant";

        recordStatusTransition(saved.getId(), saved.getAppealReference(), fromStatus, "WITHDRAWN",
                "Appeal withdrawn by appellant: " + request.getWithdrawalReason(), String.valueOf(actorId), actorName, "ROLE_USER");

        auditService.recordAuditEvent(
                saved.getInvestigationId(),
                saved.getInvestigationReference(),
                "APPEAL_WITHDRAWN",
                fromStatus,
                "WITHDRAWN",
                String.valueOf(actorId),
                actorName,
                "Appeal " + saved.getAppealReference() + " withdrawn by appellant",
                String.format("{\"appealId\":%d,\"reason\":\"%s\"}", saved.getId(), saved.getWithdrawalReason())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public AppealResponse respondToInformationRequest(Long appealId, RespondAdditionalAppealInfoRequest request, UserPrincipal principal) {
        TrustSafetyAppealEntity appeal = appealRepository.findById(appealId)
                .orElseThrow(() -> new ResourceNotFoundException("Appeal not found with id: " + appealId));

        Long userId = principal != null && principal.getId() != null ? principal.getId() : 0L;
        if (!userId.equals(appeal.getAppellantUserId())) {
            throw new AccessDeniedException("Access denied: only the appellant can respond to information requests");
        }

        if (!"AWAITING_ADDITIONAL_INFO".equalsIgnoreCase(appeal.getStatus())) {
            throw new IllegalStateException("Appeal is not currently awaiting additional information. Current status: " + appeal.getStatus());
        }

        String fromStatus = appeal.getStatus();
        appeal.setStatus("UNDER_REVIEW");
        if (appeal.getSupportingContext() != null) {
            appeal.setSupportingContext(appeal.getSupportingContext() + "\n\n[Appellant Response]: " + secretSanitizer.sanitize(request.getResponseDetails()));
        } else {
            appeal.setSupportingContext("[Appellant Response]: " + secretSanitizer.sanitize(request.getResponseDetails()));
        }
        if (request.getAdditionalEvidenceReferences() != null) {
            appeal.setSupportingEvidenceReferences(
                    (appeal.getSupportingEvidenceReferences() != null ? appeal.getSupportingEvidenceReferences() + "," : "") +
                    request.getAdditionalEvidenceReferences()
            );
        }
        appeal.setUpdatedAt(LocalDateTime.now());

        TrustSafetyAppealEntity saved = appealRepository.save(appeal);

        recordStatusTransition(saved.getId(), saved.getAppealReference(), fromStatus, "UNDER_REVIEW",
                "Appellant responded to information request; resumed review", String.valueOf(userId), principal.getUsername(), "ROLE_USER");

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

    private UserVisibleAppealResponse mapToUserVisibleResponse(TrustSafetyAppealEntity entity) {
        String publicSummary = "Appeal is currently " + entity.getStatus().replace('_', ' ').toLowerCase();
        if ("UPHELD".equalsIgnoreCase(entity.getFinalOutcome())) {
            publicSummary = "Following review, the original enforcement action was upheld based on platform policy.";
        } else if ("OVERTURNED".equalsIgnoreCase(entity.getFinalOutcome())) {
            publicSummary = "Following independent review, the original enforcement action has been overturned. Any applicable restorations are scheduled.";
        } else if ("PARTIALLY_UPHELD".equalsIgnoreCase(entity.getFinalOutcome())) {
            publicSummary = "The appeal was partially upheld; specific modifications have been applied.";
        } else if ("WITHDRAWN".equalsIgnoreCase(entity.getFinalOutcome())) {
            publicSummary = "Appeal withdrawn by appellant.";
        }

        return UserVisibleAppealResponse.builder()
                .appealReference(entity.getAppealReference())
                .enforcementReference(entity.getEnforcementReference())
                .appealCategory(entity.getAppealCategory())
                .appealReason(entity.getAppealReason())
                .status(entity.getStatus())
                .finalOutcome(entity.getFinalOutcome())
                .publicOutcomeSummary(publicSummary)
                .followUpStatus(entity.getFollowUpStatus())
                .submittedAt(entity.getCreatedAt())
                .decidedAt(entity.getDecidedAt())
                .build();
    }
}

