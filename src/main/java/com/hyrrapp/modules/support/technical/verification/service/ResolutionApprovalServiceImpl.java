package com.hyrrapp.modules.support.technical.verification.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemCorrectiveActionEntity;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemEntity;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemCorrectiveActionRepository;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import com.hyrrapp.modules.support.technical.verification.dto.*;
import com.hyrrapp.modules.support.technical.verification.entity.*;
import com.hyrrapp.modules.support.technical.verification.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResolutionApprovalServiceImpl implements ResolutionApprovalService {

    private final SupportTechnicalResolutionRepository resolutionRepository;
    private final SupportVerificationPlanRepository planRepository;
    private final SupportVerificationCriterionRepository criterionRepository;
    private final SupportResolutionReviewRepository reviewRepository;
    private final SupportResolutionReopenRepository reopenRepository;
    private final TechnicalResolutionService resolutionService;
    private final SupportProblemCorrectiveActionRepository correctiveActionRepository;
    private final SupportProblemRepository problemRepository;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional
    public TechnicalResolutionResponse approveResolution(Long resolutionId, ApproveResolutionRequest request, UserPrincipal principal) {
        SupportTechnicalResolutionEntity resolution = resolutionRepository.findById(resolutionId)
                .orElseThrow(() -> new IllegalArgumentException("Resolution not found with id: " + resolutionId));

        String actorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Approver";

        // Separation of Duties check: Author cannot approve their own resolution
        if (actorId.equals(resolution.getAuthorId()) || (principal != null && resolution.getAuthorName() != null && resolution.getAuthorName().equalsIgnoreCase(actorName))) {
            throw new IllegalStateException("Separation of duties violation: Author cannot approve their own resolution");
        }

        // Mandatory criteria guard: All mandatory criteria must be executed and PASSED
        SupportVerificationPlanEntity activePlan = planRepository.findFirstByResolutionIdOrderByCreatedAtDesc(resolutionId).orElse(null);
        if (activePlan == null) {
            throw new IllegalStateException("Cannot approve resolution: No verification plan exists for this resolution");
        }

        long mandatoryCount = criterionRepository.countByPlanIdAndIsMandatoryTrue(activePlan.getId());
        if (mandatoryCount == 0) {
            throw new IllegalStateException("Cannot approve resolution without verification criteria");
        }

        long failedMandatory = criterionRepository.countByPlanIdAndIsMandatoryTrueAndStatus(activePlan.getId(), "FAILED");
        long blockedMandatory = criterionRepository.countByPlanIdAndIsMandatoryTrueAndStatus(activePlan.getId(), "BLOCKED");
        long pendingMandatory = criterionRepository.countByPlanIdAndIsMandatoryTrueAndStatus(activePlan.getId(), "PENDING");

        if (failedMandatory > 0 || blockedMandatory > 0 || pendingMandatory > 0) {
            throw new IllegalStateException(String.format(
                    Locale.ROOT,
                    "Cannot approve resolution: %d mandatory criteria failed, %d blocked, %d pending",
                    failedMandatory, blockedMandatory, pendingMandatory
            ));
        }

        // Transition resolution to APPROVED
        String previousStatus = resolution.getStatus();
        resolution.setStatus("APPROVED");
        resolution.setVerificationOutcome("PASSED");
        resolution.setApprovedAt(LocalDateTime.now());
        resolution.setApprovedById(actorId);
        resolution.setApprovedByName(actorName);
        SupportTechnicalResolutionEntity saved = resolutionRepository.save(resolution);

        // Record review
        long reviewCount = reviewRepository.count() + 1;
        String reviewRef = String.format(Locale.ROOT, "REV-%d-%04d", Year.now().getValue(), reviewCount);

        SupportResolutionReviewEntity review = SupportResolutionReviewEntity.builder()
                .reviewReference(reviewRef)
                .resolutionId(saved.getId())
                .decision("APPROVED")
                .reviewerId(actorId)
                .reviewerName(actorName)
                .rationale(secretSanitizer.sanitize(request.getRationale()))
                .conditionsOrLimitations(secretSanitizer.sanitize(request.getConditionsOrLimitations()))
                .build();
        reviewRepository.save(review);

        resolutionService.logEvent(saved.getId(), "RESOLUTION_APPROVED", previousStatus, "APPROVED",
                "Resolution approved: " + request.getRationale(), principal);

        // Synchronize with problem corrective actions and problem status if requested
        if (Boolean.TRUE.equals(request.getSyncProblemAndCase())) {
            syncDownstreamEntities(saved);
        }

        return resolutionService.getResolutionById(saved.getId());
    }

    @Override
    @Transactional
    public TechnicalResolutionResponse rejectResolution(Long resolutionId, RejectResolutionRequest request, UserPrincipal principal) {
        SupportTechnicalResolutionEntity resolution = resolutionRepository.findById(resolutionId)
                .orElseThrow(() -> new IllegalArgumentException("Resolution not found with id: " + resolutionId));

        String actorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Reviewer";

        String previousStatus = resolution.getStatus();
        resolution.setStatus("REJECTED");
        SupportTechnicalResolutionEntity saved = resolutionRepository.save(resolution);

        long reviewCount = reviewRepository.count() + 1;
        String reviewRef = String.format(Locale.ROOT, "REV-%d-%04d", Year.now().getValue(), reviewCount);

        SupportResolutionReviewEntity review = SupportResolutionReviewEntity.builder()
                .reviewReference(reviewRef)
                .resolutionId(saved.getId())
                .decision("REJECTED")
                .reviewerId(actorId)
                .reviewerName(actorName)
                .rationale(secretSanitizer.sanitize(request.getRejectionReason()))
                .conditionsOrLimitations(secretSanitizer.sanitize(request.getFailedCriteriaSummary()))
                .build();
        reviewRepository.save(review);

        resolutionService.logEvent(saved.getId(), "RESOLUTION_REJECTED", previousStatus, "REJECTED",
                "Resolution rejected: " + request.getRejectionReason(), principal);

        return resolutionService.getResolutionById(saved.getId());
    }

    @Override
    @Transactional
    public TechnicalResolutionResponse reopenResolution(Long resolutionId, ReopenResolutionRequest request, UserPrincipal principal) {
        SupportTechnicalResolutionEntity resolution = resolutionRepository.findById(resolutionId)
                .orElseThrow(() -> new IllegalArgumentException("Resolution not found with id: " + resolutionId));

        String actorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Agent";

        String previousStatus = resolution.getStatus();
        resolution.setStatus("REOPENED");
        resolution.setReopenCount(resolution.getReopenCount() != null ? resolution.getReopenCount() + 1 : 1);
        SupportTechnicalResolutionEntity saved = resolutionRepository.save(resolution);

        long reopenCount = reopenRepository.count() + 1;
        String reopenRef = String.format(Locale.ROOT, "REOPEN-%d-%04d", Year.now().getValue(), reopenCount);

        SupportResolutionReopenEntity reopen = SupportResolutionReopenEntity.builder()
                .reopenReference(reopenRef)
                .resolutionId(saved.getId())
                .triggerType(request.getTriggerType() != null ? request.getTriggerType() : "REGRESSION_DETECTED")
                .reason(secretSanitizer.sanitize(request.getReason()))
                .failedCriteriaSummary(secretSanitizer.sanitize(request.getFailedCriteriaSummary()))
                .reopenedById(actorId)
                .reopenedByName(actorName)
                .build();
        reopenRepository.save(reopen);

        resolutionService.logEvent(saved.getId(), "RESOLUTION_REOPENED", previousStatus, "REOPENED",
                "Resolution reopened due to " + reopen.getTriggerType() + ": " + reopen.getReason(), principal);

        return resolutionService.getResolutionById(saved.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResolutionReviewResponse> getReviews(Long resolutionId) {
        return reviewRepository.findByResolutionIdOrderByCreatedAtDesc(resolutionId).stream()
                .map(this::toReviewResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResolutionReopenResponse> getReopens(Long resolutionId) {
        return reopenRepository.findByResolutionIdOrderByCreatedAtDesc(resolutionId).stream()
                .map(this::toReopenResponse)
                .collect(Collectors.toList());
    }

    private void syncDownstreamEntities(SupportTechnicalResolutionEntity resolution) {
        try {
            if (resolution.getCorrectiveActionId() != null) {
                correctiveActionRepository.findById(resolution.getCorrectiveActionId()).ifPresent(action -> {
                    action.setStatus("COMPLETED");
                    action.setCompletionNotes("Completed and verified via resolution " + resolution.getResolutionReference());
                    action.setCompletedAt(LocalDateTime.now());
                    correctiveActionRepository.save(action);
                });
            }

            if (resolution.getProblemId() != null) {
                problemRepository.findById(resolution.getProblemId()).ifPresent(problem -> {
                    if (!"RESOLVED".equalsIgnoreCase(problem.getStatus()) && !"CLOSED".equalsIgnoreCase(problem.getStatus())) {
                        problem.setStatus("RESOLVED");
                        problem.setResolutionSummary("Resolved via resolution " + resolution.getResolutionReference() + ": " + resolution.getTitle());
                        problemRepository.save(problem);
                    }
                });
            }
        } catch (Exception ex) {
            log.warn("Failed to synchronize downstream problem/action for resolution {}: {}", resolution.getResolutionReference(), ex.getMessage());
        }
    }

    private ResolutionReviewResponse toReviewResponse(SupportResolutionReviewEntity r) {
        return ResolutionReviewResponse.builder()
                .id(r.getId())
                .reviewReference(r.getReviewReference())
                .resolutionId(r.getResolutionId())
                .decision(r.getDecision())
                .reviewerId(r.getReviewerId())
                .reviewerName(r.getReviewerName())
                .rationale(r.getRationale())
                .conditionsOrLimitations(r.getConditionsOrLimitations())
                .createdAt(r.getCreatedAt())
                .build();
    }

    private ResolutionReopenResponse toReopenResponse(SupportResolutionReopenEntity ro) {
        return ResolutionReopenResponse.builder()
                .id(ro.getId())
                .reopenReference(ro.getReopenReference())
                .resolutionId(ro.getResolutionId())
                .triggerType(ro.getTriggerType())
                .reason(ro.getReason())
                .failedCriteriaSummary(ro.getFailedCriteriaSummary())
                .reopenedById(ro.getReopenedById())
                .reopenedByName(ro.getReopenedByName())
                .createdAt(ro.getCreatedAt())
                .build();
    }
}
