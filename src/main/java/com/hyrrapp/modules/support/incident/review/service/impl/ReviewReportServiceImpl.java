package com.hyrrapp.modules.support.incident.review.service.impl;

import com.hyrrapp.modules.support.incident.review.dto.ReviewReportApprovalRequest;
import com.hyrrapp.modules.support.incident.review.dto.ReviewReportVersionResponse;
import com.hyrrapp.modules.support.incident.review.dto.SaveReportDraftRequest;
import com.hyrrapp.modules.support.incident.review.dto.SubmitReportForApprovalRequest;
import com.hyrrapp.modules.support.incident.review.entity.PostIncidentReviewEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewAuditLogEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewReportVersionEntity;
import com.hyrrapp.modules.support.incident.review.repository.CorrectivePreventiveActionRepository;
import com.hyrrapp.modules.support.incident.review.repository.PostIncidentReviewRepository;
import com.hyrrapp.modules.support.incident.review.repository.ReviewAuditLogRepository;
import com.hyrrapp.modules.support.incident.review.repository.ReviewReportVersionRepository;
import com.hyrrapp.modules.support.incident.review.service.ReviewReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewReportServiceImpl implements ReviewReportService {

    private final ReviewReportVersionRepository reportVersionRepository;
    private final PostIncidentReviewRepository reviewRepository;
    private final CorrectivePreventiveActionRepository actionRepository;
    private final ReviewAuditLogRepository auditLogRepository;

    @Override
    @Transactional
    public ReviewReportVersionResponse saveReportDraft(Long reviewId, SaveReportDraftRequest request, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + reviewId));

        Optional<ReviewReportVersionEntity> latestOpt = reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(reviewId);

        ReviewReportVersionEntity targetReport;

        if (latestOpt.isPresent() && "DRAFT".equalsIgnoreCase(latestOpt.get().getStatus())) {
            // Update existing draft
            targetReport = latestOpt.get();
            applyReportFields(targetReport, request);
            targetReport.setAuthoredByUserId(actorUserId);
        } else {
            // Create next version
            int nextVersion = latestOpt.map(r -> r.getVersionNumber() + 1).orElse(1);

            // If prior version was APPROVED or PENDING_APPROVAL, mark SUPERSEDED if appropriate
            if (latestOpt.isPresent() && "APPROVED".equalsIgnoreCase(latestOpt.get().getStatus())) {
                log.info("Creating new report version {} for review {} after prior approved version", nextVersion, reviewId);
            }

            targetReport = ReviewReportVersionEntity.builder()
                    .reviewId(review.getId())
                    .reviewReference(review.getReviewReference())
                    .versionNumber(nextVersion)
                    .approvalStatus("DRAFT")
                    .authorUserId(actorUserId != null ? actorUserId : "SYSTEM")
                    .authorName(actorUserId != null ? actorUserId : "Reviewer")
                    .build();
            applyReportFields(targetReport, request);
        }

        ReviewReportVersionEntity saved = reportVersionRepository.save(targetReport);

        // Update review status to REPORT_DRAFT if it was INITIATED or INVESTIGATING
        if ("INITIATED".equalsIgnoreCase(review.getStatus()) || "INVESTIGATING".equalsIgnoreCase(review.getStatus())) {
            review.setStatus("REPORT_DRAFT");
            reviewRepository.save(review);
        }

        recordAudit(reviewId, "REPORT_DRAFT_SAVED", "ReviewReportVersion", saved.getId(),
                "Saved draft version " + saved.getVersionNumber() + " (" + saved.getReportTitle() + ")",
                null, "DRAFT", actorUserId);

        return toReportResponse(saved);
    }

    @Override
    @Transactional
    public ReviewReportVersionResponse submitReportForApproval(Long reviewId, SubmitReportForApprovalRequest request, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + reviewId));

        ReviewReportVersionEntity report = reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(reviewId)
                .orElseThrow(() -> new IllegalStateException("No report draft exists to submit for review id: " + reviewId));

        if (!"DRAFT".equalsIgnoreCase(report.getStatus()) && !"REJECTED".equalsIgnoreCase(report.getStatus())) {
            throw new IllegalStateException("Only DRAFT or REJECTED reports can be submitted for approval. Current status: " + report.getStatus());
        }

        String prevStatus = report.getStatus();
        report.setStatus("PENDING_APPROVAL");
        report.setSubmittedByUserId(actorUserId);
        report.setSubmittedAt(LocalDateTime.now());
        if (request != null && request.getSubmissionNotes() != null) {
            report.setChangeLog((report.getChangeLog() != null ? report.getChangeLog() + "\n" : "") +
                    "Submission note: " + request.getSubmissionNotes());
        }

        ReviewReportVersionEntity saved = reportVersionRepository.save(report);

        // Update review status to PENDING_APPROVAL
        review.setStatus("PENDING_APPROVAL");
        reviewRepository.save(review);

        recordAudit(reviewId, "REPORT_SUBMITTED_FOR_APPROVAL", "ReviewReportVersion", saved.getId(),
                "Submitted report version " + saved.getVersionNumber() + " for peer/manager approval",
                prevStatus, "PENDING_APPROVAL", actorUserId);

        return toReportResponse(saved);
    }

    @Override
    @Transactional
    public ReviewReportVersionResponse processReportApproval(Long reviewId, ReviewReportApprovalRequest request, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + reviewId));

        ReviewReportVersionEntity report = reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(reviewId)
                .orElseThrow(() -> new IllegalStateException("No report exists for review id: " + reviewId));

        if (!"PENDING_APPROVAL".equalsIgnoreCase(report.getStatus())) {
            throw new IllegalStateException("Only reports in PENDING_APPROVAL status can be approved or rejected. Current status: " + report.getStatus());
        }

        String prevStatus = report.getStatus();
        if (Boolean.TRUE.equals(request.getApproved())) {
            report.setStatus("APPROVED");
            report.setApprovedByUserId(actorUserId);
            report.setApprovedAt(LocalDateTime.now());
            report.setApprovalNotes(request.getReviewNotes() != null ? request.getReviewNotes() : "Approved without notes.");

            // Update parent review status
            long openActions = actionRepository.countOpenActionsForReview(reviewId);
            if (openActions > 0) {
                review.setStatus("ACTIONS_IN_PROGRESS");
            } else {
                review.setStatus("APPROVED");
            }
            reviewRepository.save(review);

            recordAudit(reviewId, "REPORT_APPROVED", "ReviewReportVersion", report.getId(),
                    "Report version " + report.getVersionNumber() + " approved. Notes: " + report.getApprovalNotes(),
                    prevStatus, "APPROVED", actorUserId);
        } else {
            if (request.getRejectionReason() == null || request.getRejectionReason().trim().isEmpty()) {
                throw new IllegalArgumentException("Rejection reason is required when rejecting a post-incident review report.");
            }
            report.setStatus("REJECTED");
            report.setApprovalNotes("Rejection reason: " + request.getRejectionReason());

            review.setStatus("REPORT_DRAFT");
            reviewRepository.save(review);

            recordAudit(reviewId, "REPORT_REJECTED", "ReviewReportVersion", report.getId(),
                    "Report version " + report.getVersionNumber() + " rejected. Reason: " + request.getRejectionReason(),
                    prevStatus, "REJECTED", actorUserId);
        }

        ReviewReportVersionEntity saved = reportVersionRepository.save(report);
        return toReportResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewReportVersionResponse getLatestReport(Long reviewId) {
        ReviewReportVersionEntity report = reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("No report version found for review id: " + reviewId));
        return toReportResponse(report);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewReportVersionResponse> getReportVersionHistory(Long reviewId) {
        return reportVersionRepository.findByReviewIdOrderByVersionNumberDesc(reviewId)
                .stream()
                .map(this::toReportResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewReportVersionResponse getReportByVersion(Long reviewId, Integer versionNumber) {
        ReviewReportVersionEntity report = reportVersionRepository.findByReviewIdAndVersionNumber(reviewId, versionNumber)
                .orElseThrow(() -> new IllegalArgumentException("Report version " + versionNumber + " not found for review: " + reviewId));
        return toReportResponse(report);
    }

    private void applyReportFields(ReviewReportVersionEntity report, SaveReportDraftRequest request) {
        report.setReportTitle(request.getReportTitle());
        if (request.getExecutiveSummary() != null) report.setExecutiveSummary(request.getExecutiveSummary());
        if (request.getIncidentOverview() != null) report.setIncidentOverview(request.getIncidentOverview());
        if (request.getRootCauseAnalysis() != null) report.setRootCauseAnalysis(request.getRootCauseAnalysis());
        if (request.getImpactSummary() != null) report.setImpactSummary(request.getImpactSummary());
        if (request.getResponseEvaluation() != null) report.setResponseEvaluation(request.getResponseEvaluation());
        if (request.getWhatWentWell() != null) report.setWhatWentWell(request.getWhatWentWell());
        if (request.getWhatWentWrong() != null) report.setWhatWentWrong(request.getWhatWentWrong());
        if (request.getWhereWeGotLucky() != null) report.setWhereWeGotLucky(request.getWhereWeGotLucky());
        if (request.getLessonsLearned() != null) report.setLessonsLearned(request.getLessonsLearned());
        if (request.getDetectionEvaluation() != null) report.setDetectionEvaluation(request.getDetectionEvaluation());
        if (request.getContainmentEvaluation() != null) report.setContainmentEvaluation(request.getContainmentEvaluation());
        if (request.getCommunicationEvaluation() != null) report.setCommunicationEvaluation(request.getCommunicationEvaluation());
        if (request.getTechnicalDetailsJson() != null) report.setTechnicalDetailsJson(request.getTechnicalDetailsJson());
        if (request.getRecommendationsJson() != null) report.setRecommendationsJson(request.getRecommendationsJson());
        if (request.getChangeLog() != null) report.setChangeLog(request.getChangeLog());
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

    private ReviewReportVersionResponse toReportResponse(ReviewReportVersionEntity entity) {
        return ReviewReportVersionResponse.builder()
                .id(entity.getId())
                .reviewId(entity.getReviewId())
                .versionNumber(entity.getVersionNumber())
                .status(entity.getStatus())
                .reportTitle(entity.getReportTitle())
                .executiveSummary(entity.getExecutiveSummary())
                .incidentOverview(entity.getIncidentOverview())
                .rootCauseAnalysis(entity.getRootCauseAnalysis())
                .impactSummary(entity.getImpactSummary())
                .responseEvaluation(entity.getResponseEvaluation())
                .whatWentWell(entity.getWhatWentWell())
                .whatWentWrong(entity.getWhatWentWrong())
                .whereWeGotLucky(entity.getWhereWeGotLucky())
                .lessonsLearned(entity.getLessonsLearned())
                .detectionEvaluation(entity.getDetectionEvaluation())
                .containmentEvaluation(entity.getContainmentEvaluation())
                .communicationEvaluation(entity.getCommunicationEvaluation())
                .technicalDetailsJson(entity.getTechnicalDetailsJson())
                .recommendationsJson(entity.getRecommendationsJson())
                .changeLog(entity.getChangeLog())
                .authoredByUserId(entity.getAuthoredByUserId())
                .submittedByUserId(entity.getSubmittedByUserId())
                .submittedAt(entity.getSubmittedAt())
                .approvedByUserId(entity.getApprovedByUserId())
                .approvedAt(entity.getApprovedAt())
                .approvalNotes(entity.getApprovalNotes())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

