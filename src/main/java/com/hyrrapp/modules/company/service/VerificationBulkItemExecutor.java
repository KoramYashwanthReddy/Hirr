package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.BulkActionRequest;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationStageRepository;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class VerificationBulkItemExecutor {

    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationStageRepository stageRepository;
    private final CompanyWorkflowEngineService workflowEngine;

    @Getter
    @Builder
    public static class ItemExecutionResult {
        private final Long caseId;
        private final String caseNumber;
        private final String companyName;
        private final VerificationBulkItemStatus status;
        private final String message;
        private final boolean retryEligible;

        public static ItemExecutionResult success(Long caseId, String caseNumber, String companyName, String message) {
            return ItemExecutionResult.builder()
                    .caseId(caseId)
                    .caseNumber(caseNumber)
                    .companyName(companyName)
                    .status(VerificationBulkItemStatus.SUCCESS)
                    .message(message)
                    .retryEligible(false)
                    .build();
        }

        public static ItemExecutionResult failed(Long caseId, String caseNumber, String companyName, String message, boolean retryEligible) {
            return ItemExecutionResult.builder()
                    .caseId(caseId)
                    .caseNumber(caseNumber)
                    .companyName(companyName)
                    .status(VerificationBulkItemStatus.FAILED)
                    .message(message)
                    .retryEligible(retryEligible)
                    .build();
        }

        public static ItemExecutionResult skipped(Long caseId, String caseNumber, String companyName, String message) {
            return ItemExecutionResult.builder()
                    .caseId(caseId)
                    .caseNumber(caseNumber)
                    .companyName(companyName)
                    .status(VerificationBulkItemStatus.SKIPPED)
                    .message(message)
                    .retryEligible(false)
                    .build();
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ItemExecutionResult processSingleCase(Long caseId, BulkActionRequest request, User admin, User targetReviewer) {
        CompanyVerificationCase vCase = caseRepository.findById(caseId).orElse(null);
        if (vCase == null) {
            return ItemExecutionResult.failed(caseId, "UNKNOWN", "UNKNOWN", "Verification case not found with ID: " + caseId, false);
        }

        String caseNumber = vCase.getCaseNumber();
        String companyName = vCase.getCompany() != null ? vCase.getCompany().getName() : "Company #" + caseId;

        try {
            return switch (request.getAction()) {
                case ASSIGN_REVIEWER, REASSIGN_REVIEWER -> executeAssignReviewer(vCase, admin, targetReviewer);
                case APPROVE -> executeApprove(vCase, admin);
                case REJECT -> executeReject(vCase, admin, request.getReason());
                case REQUEST_CORRECTIONS -> executeRequestCorrections(vCase, admin, request);
                case ESCALATE -> executeEscalate(vCase, admin, request.getReason());
                case EXPORT -> ItemExecutionResult.skipped(caseId, caseNumber, companyName, "Export is handled as an aggregate batch");
            };
        } catch (BusinessException be) {
            log.warn("Business rule violation processing bulk action {} on case {}: {}", request.getAction(), caseId, be.getMessage());
            return ItemExecutionResult.failed(caseId, caseNumber, companyName, be.getMessage(), true);
        } catch (Exception ex) {
            log.error("Unexpected error processing bulk action {} on case {}: {}", request.getAction(), caseId, ex.getMessage(), ex);
            return ItemExecutionResult.failed(caseId, caseNumber, companyName, "Operation failed: " + ex.getMessage(), true);
        }
    }

    private ItemExecutionResult executeAssignReviewer(CompanyVerificationCase vCase, User admin, User targetReviewer) {
        if (targetReviewer == null) {
            return ItemExecutionResult.failed(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(), "Target reviewer must be specified", false);
        }

        User currentReviewer = vCase.getAssignedReviewer();
        if (currentReviewer != null && currentReviewer.getId().equals(targetReviewer.getId())) {
            return ItemExecutionResult.skipped(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(),
                    "Already assigned to " + targetReviewer.getEmail());
        }

        workflowEngine.assignReviewer(vCase.getId(), admin, targetReviewer);
        return ItemExecutionResult.success(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(),
                "Assigned to reviewer: " + targetReviewer.getEmail());
    }

    private ItemExecutionResult executeApprove(CompanyVerificationCase vCase, User admin) {
        if (vCase.getStatus() == VerificationCaseStatus.APPROVED) {
            return ItemExecutionResult.skipped(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(), "Already approved");
        }
        if (vCase.getStatus() == VerificationCaseStatus.REJECTED) {
            return ItemExecutionResult.failed(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(),
                    "Cannot approve a rejected case without reopening", false);
        }

        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());
        if (stages.isEmpty()) {
            return ItemExecutionResult.failed(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(),
                    "No verification stages configured for case", false);
        }

        boolean allMandatoryCompleted = stages.stream()
                .filter(s -> s.isMandatory() && s.isApplicable())
                .allMatch(s -> s.getStatus() == VerificationStageStatus.APPROVED
                        || s.getStatus() == VerificationStageStatus.COMPLETED
                        || s.getStatus() == VerificationStageStatus.NOT_REQUIRED);

        if (allMandatoryCompleted) {
            workflowEngine.activateCompany(vCase, admin);
            return ItemExecutionResult.success(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(),
                    "All stages verified; company activated successfully");
        }

        // If not all completed, check if current stage is ready for review approval
        VerificationStage currentStage = stages.stream()
                .filter(s -> s.getStageType() == vCase.getCurrentStage())
                .findFirst().orElse(null);

        if (currentStage != null && (currentStage.getStatus() == VerificationStageStatus.SUBMITTED
                || currentStage.getStatus() == VerificationStageStatus.UNDER_REVIEW)) {
            workflowEngine.approveStage(vCase.getId(), currentStage.getStageType(), admin, "Bulk approved by compliance admin");
            return ItemExecutionResult.success(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(),
                    "Stage " + currentStage.getStageType() + " approved");
        }

        return ItemExecutionResult.failed(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(),
                "Case is at " + vCase.getStatus() + " with stage status " + (currentStage != null ? currentStage.getStatus() : "N/A") + " - cannot bypass mandatory workflow", true);
    }

    private ItemExecutionResult executeReject(CompanyVerificationCase vCase, User admin, String reason) {
        if (reason == null || reason.trim().isBlank()) {
            return ItemExecutionResult.failed(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(), "Rejection reason is required", false);
        }
        if (vCase.getStatus() == VerificationCaseStatus.APPROVED) {
            return ItemExecutionResult.failed(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(), "Cannot reject an already approved company", false);
        }
        if (vCase.getStatus() == VerificationCaseStatus.REJECTED) {
            return ItemExecutionResult.skipped(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(), "Already rejected");
        }

        workflowEngine.rejectCase(vCase.getId(), admin, reason.trim());
        return ItemExecutionResult.success(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(), "Case rejected successfully");
    }

    private ItemExecutionResult executeRequestCorrections(CompanyVerificationCase vCase, User admin, BulkActionRequest request) {
        String reason = request.getReason();
        if (reason == null || reason.trim().isBlank()) {
            return ItemExecutionResult.failed(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(), "Correction reason is required", false);
        }
        if (vCase.getStatus() == VerificationCaseStatus.APPROVED || vCase.getStatus() == VerificationCaseStatus.REJECTED) {
            return ItemExecutionResult.failed(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(),
                    "Cannot request corrections on terminal case status: " + vCase.getStatus(), false);
        }

        VerificationStageType stageType = request.getStageType() != null ? request.getStageType() : vCase.getCurrentStage();
        String notes = request.getNotes() != null ? request.getNotes() : "Bulk correction request";
        String category = request.getCategory() != null ? request.getCategory() : "GENERAL";

        workflowEngine.requestChangesWithCategory(
                vCase.getId(),
                stageType,
                category,
                request.getRequestedFields(),
                reason.trim(),
                notes,
                admin
        );

        return ItemExecutionResult.success(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(),
                "Changes requested on stage " + stageType);
    }

    private ItemExecutionResult executeEscalate(CompanyVerificationCase vCase, User admin, String reason) {
        String escalationReason = (reason != null && !reason.trim().isBlank()) ? reason.trim() : "Bulk escalation by compliance administration";
        workflowEngine.escalateCase(vCase.getId(), admin, escalationReason);
        return ItemExecutionResult.success(vCase.getId(), vCase.getCaseNumber(), vCase.getCompany().getName(), "Case escalated successfully");
    }
}
