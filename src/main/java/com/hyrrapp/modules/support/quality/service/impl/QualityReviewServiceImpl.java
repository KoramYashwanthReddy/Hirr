package com.hyrrapp.modules.support.quality.service.impl;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.quality.dto.*;
import com.hyrrapp.modules.support.quality.entity.*;
import com.hyrrapp.modules.support.quality.repository.*;
import com.hyrrapp.modules.support.quality.service.QualityReviewService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class QualityReviewServiceImpl implements QualityReviewService {

    private final QualityReviewRepository reviewRepository;
    private final QualityCriterionResponseRepository responseRepository;
    private final QualityFormRepository formRepository;
    private final QualityCriterionRepository criterionRepository;
    private final QualityAuditEventRepository auditEventRepository;
    private final SupportTicketService ticketService;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<QualityReviewDto> searchReviews(String query, String status, Long agentId, Long reviewerId, String accuracy, Long companyId, Pageable pageable) {
        return reviewRepository.searchReviews(query, status, agentId, reviewerId, accuracy, companyId, pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public QualityReviewDto getReview(String reviewId) {
        QualityReviewEntity entity = reviewRepository.findByReviewId(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Quality review not found: " + reviewId));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<QualityReviewDto> getReviewsForTicket(String ticketReference) {
        return reviewRepository.findByTicketReferenceOrderByCreatedAtDesc(ticketReference).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public QualityReviewDto assignReview(AssignQualityReviewRequest request, UserPrincipal principal) {
        TicketDto ticket = ticketService.findTicketByReference(request.getTicketReference())
                .orElseThrow(() -> new IllegalArgumentException("Canonical ticket not found for reference: " + request.getTicketReference()));

        Long agentId = ticket.getAssignedAgentId();
        if (agentId == null) {
            agentId = ticket.getRequesterUserId(); // Fallback if no agent was assigned
        }

        // Separation of duties: Reviewer cannot review their own work
        if (request.getReviewerId().equals(agentId)) {
            throw new IllegalStateException("Reviewer cannot review their own ticket interaction (reviewerId == agentId)");
        }

        // Check if an active review already exists
        if (reviewRepository.existsByTicketReferenceAndStatusNotIn(request.getTicketReference(), List.of("CANCELLED", "REJECTED"))) {
            throw new IllegalStateException("An active quality review already exists for ticket: " + request.getTicketReference());
        }

        // Resolve Form
        QualityFormEntity form;
        if (request.getFormId() != null && !request.getFormId().isBlank()) {
            form = formRepository.findByFormId(request.getFormId())
                    .orElseThrow(() -> new IllegalArgumentException("Quality form not found: " + request.getFormId()));
        } else {
            form = formRepository.findByFormId("SQF-GENERAL-SUPPORT")
                    .or(() -> formRepository.findByStatus("PUBLISHED").stream().findFirst())
                    .orElseThrow(() -> new IllegalStateException("No published quality form available for assignment"));
        }

        int formVersion = request.getFormVersion() != null ? request.getFormVersion() : form.getCurrentVersion();
        String reviewerName = request.getReviewerName();
        if (reviewerName == null || reviewerName.isBlank()) {
            reviewerName = userRepository.findById(request.getReviewerId())
                    .map(u -> (u.getFirstName() != null ? u.getFirstName() + " " : "") + (u.getLastName() != null ? u.getLastName() : ""))
                    .filter(s -> !s.isBlank())
                    .orElse("Reviewer #" + request.getReviewerId());
        }

        String reviewId = "QR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;

        Long companyIdLong = null;
        if (ticket.getCompanyId() != null) {
            try {
                companyIdLong = Long.parseLong(ticket.getCompanyId());
            } catch (NumberFormatException ignored) {}
        }

        QualityReviewEntity review = QualityReviewEntity.builder()
                .reviewId(reviewId)
                .ticketReference(ticket.getPublicReference())
                .ticketId(ticket.getId())
                .companyId(companyIdLong)
                .companyName(ticket.getRequesterName())
                .agentId(agentId)
                .agentName(ticket.getAssignedAgentName() != null ? ticket.getAssignedAgentName() : "Support Agent #" + agentId)
                .reviewerId(request.getReviewerId())
                .reviewerName(reviewerName)
                .formId(form.getFormId())
                .formVersion(formVersion)
                .status("ASSIGNED")
                .criticalFailure(false)
                .resolutionAccuracy("ACCURATE")
                .assignedAt(LocalDateTime.now())
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        QualityReviewEntity saved = reviewRepository.save(review);
        recordAudit("REVIEW", reviewId, "REVIEW_ASSIGNED", actorId, principal != null ? principal.getUsername() : "Admin", "Assigned quality review to " + reviewerName);
        log.info("Assigned quality review {} for ticket {} to reviewer {}", reviewId, request.getTicketReference(), request.getReviewerId());
        return toDto(saved);
    }

    @Override
    @Transactional
    public QualityReviewDto saveDraft(String reviewId, SaveReviewDraftRequest request, UserPrincipal principal) {
        QualityReviewEntity review = reviewRepository.findByReviewId(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Quality review not found: " + reviewId));

        if (List.of("SUBMITTED", "APPROVED", "CANCELLED").contains(review.getStatus())) {
            throw new IllegalStateException("Cannot edit review in status: " + review.getStatus());
        }

        if (review.getStartedAt() == null) {
            review.setStartedAt(LocalDateTime.now());
        }
        review.setStatus("IN_PROGRESS");

        if (request.getReviewSummary() != null) review.setReviewSummary(request.getReviewSummary());
        if (request.getReviewerNotes() != null) review.setReviewerNotes(request.getReviewerNotes());
        if (request.getResolutionAccuracy() != null) review.setResolutionAccuracy(request.getResolutionAccuracy().toUpperCase());
        if (request.getAccuracyNotes() != null) review.setAccuracyNotes(request.getAccuracyNotes());

        if (request.getResponses() != null && !request.getResponses().isEmpty()) {
            persistCriterionResponses(review, request.getResponses());
        }

        review.setUpdatedAt(LocalDateTime.now());
        QualityReviewEntity saved = reviewRepository.save(review);
        return toDto(saved);
    }

    @Override
    @Transactional
    public QualityReviewDto submitReview(String reviewId, SubmitQualityReviewRequest request, UserPrincipal principal) {
        QualityReviewEntity review = reviewRepository.findByReviewId(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Quality review not found: " + reviewId));

        if (List.of("SUBMITTED", "APPROVED", "CANCELLED").contains(review.getStatus())) {
            throw new IllegalStateException("Review has already been submitted or finalized: " + review.getStatus());
        }

        QualityFormEntity form = formRepository.findByFormId(review.getFormId())
                .orElseThrow(() -> new IllegalArgumentException("Form not found: " + review.getFormId()));

        List<QualityCriterionEntity> criteria = criterionRepository.findByForm_FormIdOrderByDisplayOrderAsc(form.getFormId());

        // Validate all required criteria have responses
        Map<String, SaveReviewDraftRequest.CriterionResponseInput> responseMap = new HashMap<>();
        if (request.getResponses() != null) {
            for (var r : request.getResponses()) {
                if (r.getCriterionId() != null) {
                    responseMap.put(r.getCriterionId(), r);
                }
            }
        }

        for (QualityCriterionEntity c : criteria) {
            if (Boolean.TRUE.equals(c.getRequiredFlag())) {
                if (!responseMap.containsKey(c.getCriterionId())) {
                    throw new IllegalStateException("Required criterion missing response: " + c.getTitle() + " (" + c.getCriterionId() + ")");
                }
            }
        }

        // Persist criterion responses and calculate deterministic score
        List<QualityCriterionResponseEntity> savedResponses = persistCriterionResponses(review, request.getResponses());

        // Deterministic Server-Side Scoring Engine:
        // Normalized score = (earned weighted points / applicable weighted maximum points) * 100
        // Exclude not-applicable criteria from both earned and max points!
        double earnedPoints = 0.0;
        double applicableMaxPoints = 0.0;
        boolean criticalFailureOccurred = false;
        StringBuilder criticalReasons = new StringBuilder();

        for (QualityCriterionResponseEntity resp : savedResponses) {
            if (Boolean.TRUE.equals(resp.getIsNotApplicable())) {
                continue; // Non-applicable criteria completely excluded from denominator & numerator
            }

            applicableMaxPoints += resp.getMaxPoints();
            earnedPoints += resp.getAwardedPoints();

            if (Boolean.TRUE.equals(resp.getCriticalFailureFlag())) {
                criticalFailureOccurred = true;
                if (criticalReasons.length() > 0) criticalReasons.append("; ");
                criticalReasons.append(resp.getCriterionTitle()).append(": ").append(resp.getReviewerComment() != null ? resp.getReviewerComment() : "Critical failure recorded");
            }
        }

        double calculatedScore = 0.0;
        if (applicableMaxPoints > 0.0) {
            double raw = (earnedPoints / applicableMaxPoints) * 100.0;
            calculatedScore = BigDecimal.valueOf(raw).setScale(2, RoundingMode.HALF_UP).doubleValue();
        }

        if (criticalFailureOccurred) {
            review.setCriticalFailure(true);
            review.setCriticalFailureReason(criticalReasons.toString());
            calculatedScore = Math.min(calculatedScore, 0.0); // Fail review
        } else {
            review.setCriticalFailure(false);
            review.setCriticalFailureReason(null);
        }

        boolean passed = calculatedScore >= form.getPassThreshold() && !criticalFailureOccurred;

        if (request.getReviewSummary() != null) review.setReviewSummary(request.getReviewSummary());
        if (request.getReviewerNotes() != null) review.setReviewerNotes(request.getReviewerNotes());
        if (request.getResolutionAccuracy() != null) review.setResolutionAccuracy(request.getResolutionAccuracy().toUpperCase());
        if (request.getAccuracyNotes() != null) review.setAccuracyNotes(request.getAccuracyNotes());

        review.setFinalScore(calculatedScore);
        review.setPassed(passed);
        review.setStatus("SUBMITTED");
        review.setSubmittedAt(LocalDateTime.now());
        review.setUpdatedAt(LocalDateTime.now());

        QualityReviewEntity saved = reviewRepository.save(review);
        Long actorId = principal != null ? principal.getId() : 1L;
        recordAudit("REVIEW", reviewId, "REVIEW_SUBMITTED", actorId, principal != null ? principal.getUsername() : "Reviewer", "Submitted review with score: " + calculatedScore + "% (Passed=" + passed + ")");
        log.info("Submitted quality review {} with score {}%", reviewId, calculatedScore);
        return toDto(saved);
    }

    @Override
    @Transactional
    public QualityReviewDto approveReview(String reviewId, ApproveQualityReviewRequest request, UserPrincipal principal) {
        QualityReviewEntity review = reviewRepository.findByReviewId(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Quality review not found: " + reviewId));

        if (!"SUBMITTED".equals(review.getStatus())) {
            throw new IllegalStateException("Only SUBMITTED reviews can be approved. Current status: " + review.getStatus());
        }

        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "Quality Lead";

        // Separation of duties: Reviewer cannot approve their own review
        if (review.getReviewerId().equals(actorId)) {
            throw new IllegalStateException("Separation of duties violation: reviewer cannot approve their own review");
        }

        review.setStatus("APPROVED");
        review.setApproverId(actorId);
        review.setApproverName(actorName);
        review.setApprovedAt(LocalDateTime.now());
        if (request != null && request.getApprovalNotes() != null) {
            String existingNotes = review.getReviewerNotes() != null ? review.getReviewerNotes() + "\n" : "";
            review.setReviewerNotes(existingNotes + "[Approved by " + actorName + "]: " + request.getApprovalNotes());
        }
        review.setUpdatedAt(LocalDateTime.now());

        QualityReviewEntity saved = reviewRepository.save(review);
        recordAudit("REVIEW", reviewId, "REVIEW_APPROVED", actorId, actorName, "Approved review with final score " + review.getFinalScore() + "%");
        log.info("Approved quality review {} by approver {}", reviewId, actorId);
        return toDto(saved);
    }

    @Override
    @Transactional
    public QualityReviewDto rejectReview(String reviewId, RejectQualityReviewRequest request, UserPrincipal principal) {
        QualityReviewEntity review = reviewRepository.findByReviewId(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Quality review not found: " + reviewId));

        if (!"SUBMITTED".equals(review.getStatus())) {
            throw new IllegalStateException("Only SUBMITTED reviews can be returned for correction. Current status: " + review.getStatus());
        }

        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "Quality Lead";

        review.setStatus("REJECTED");
        String note = "[Returned for correction by " + actorName + "]: " + request.getRejectionReason();
        review.setReviewerNotes(review.getReviewerNotes() != null ? review.getReviewerNotes() + "\n" + note : note);
        review.setUpdatedAt(LocalDateTime.now());

        QualityReviewEntity saved = reviewRepository.save(review);
        recordAudit("REVIEW", reviewId, "REVIEW_REJECTED", actorId, actorName, "Returned review for correction: " + request.getRejectionReason());
        log.info("Rejected quality review {} for correction by {}", reviewId, actorId);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<QualityCriterionResponseDto> getCriterionResponses(String reviewId) {
        return responseRepository.findByReview_ReviewId(reviewId).stream()
                .map(this::toResponseDto)
                .collect(Collectors.toList());
    }

    private List<QualityCriterionResponseEntity> persistCriterionResponses(
            QualityReviewEntity review,
            List<SaveReviewDraftRequest.CriterionResponseInput> inputs) {

        responseRepository.deleteByReview_ReviewId(review.getReviewId());

        Map<String, QualityCriterionEntity> criterionMap = criterionRepository.findByForm_FormIdOrderByDisplayOrderAsc(review.getFormId()).stream()
                .collect(Collectors.toMap(QualityCriterionEntity::getCriterionId, c -> c));

        List<QualityCriterionResponseEntity> entities = new ArrayList<>();
        for (var input : inputs) {
            QualityCriterionEntity cDef = criterionMap.get(input.getCriterionId());
            if (cDef == null) continue;

            String respId = "RSP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            boolean isNA = Boolean.TRUE.equals(input.getIsNotApplicable());

            double awarded = 0.0;
            boolean critFail = false;

            if (!isNA) {
                awarded = calculateCriterionPoints(cDef, input.getResponseValue());
                if (Boolean.TRUE.equals(cDef.getCriticalFailure())) {
                    if ("PASS_FAIL".equals(cDef.getResponseType()) && "FAIL".equalsIgnoreCase(input.getResponseValue())) {
                        critFail = true;
                    } else if ("YES_NO_NA".equals(cDef.getResponseType()) && "NO".equalsIgnoreCase(input.getResponseValue())) {
                        critFail = true;
                    } else if (awarded < (cDef.getMaxPoints() * 0.5)) {
                        critFail = true;
                    }
                }
            }

            QualityCriterionResponseEntity entity = QualityCriterionResponseEntity.builder()
                    .responseId(respId)
                    .review(review)
                    .criterionId(cDef.getCriterionId())
                    .criterionTitle(cDef.getTitle())
                    .criterionCategory(cDef.getCategory())
                    .responseValue(input.getResponseValue())
                    .awardedPoints(awarded)
                    .maxPoints(cDef.getMaxPoints())
                    .isNotApplicable(isNA)
                    .criticalFailureFlag(critFail)
                    .evidenceReference(input.getEvidenceReference())
                    .evidenceSummary(input.getEvidenceSummary())
                    .reviewerComment(input.getReviewerComment())
                    .createdAt(LocalDateTime.now())
                    .build();
            entities.add(entity);
        }

        return responseRepository.saveAll(entities);
    }

    private double calculateCriterionPoints(QualityCriterionEntity cDef, String value) {
        if (value == null || value.isBlank()) return 0.0;

        String type = cDef.getResponseType();
        double max = cDef.getMaxPoints();

        switch (type) {
            case "PASS_FAIL":
                return "PASS".equalsIgnoreCase(value) ? max : 0.0;
            case "YES_NO_NA":
                if ("YES".equalsIgnoreCase(value)) return max;
                if ("NO".equalsIgnoreCase(value)) return 0.0;
                return 0.0;
            case "RATING":
                try {
                    int rating = Integer.parseInt(value); // 1-5 scale
                    return Math.max(0, Math.min(5, rating)) * (max / 5.0);
                } catch (NumberFormatException e) {
                    return 0.0;
                }
            case "POINTS":
                try {
                    double pts = Double.parseDouble(value);
                    return Math.max(0.0, Math.min(max, pts));
                } catch (NumberFormatException e) {
                    return 0.0;
                }
            case "TEXT_FEEDBACK":
            default:
                return max; // Text feedback doesn't affect numeric score directly
        }
    }

    private void recordAudit(String entityType, String entityId, String action, Long actorId, String actorName, String details) {
        QualityAuditEventEntity event = QualityAuditEventEntity.builder()
                .eventId("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType(entityType)
                .entityId(entityId)
                .action(action)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole("REVIEWER")
                .detailsJson(details)
                .createdAt(LocalDateTime.now())
                .build();
        auditEventRepository.save(event);
    }

    private QualityReviewDto toDto(QualityReviewEntity entity) {
        List<QualityCriterionResponseDto> respDtos = entity.getResponses() != null && !entity.getResponses().isEmpty()
                ? entity.getResponses().stream().map(this::toResponseDto).collect(Collectors.toList())
                : responseRepository.findByReview_ReviewId(entity.getReviewId()).stream().map(this::toResponseDto).collect(Collectors.toList());

        return QualityReviewDto.builder()
                .reviewId(entity.getReviewId())
                .ticketReference(entity.getTicketReference())
                .ticketId(entity.getTicketId())
                .companyId(entity.getCompanyId())
                .companyName(entity.getCompanyName())
                .agentId(entity.getAgentId())
                .agentName(entity.getAgentName())
                .reviewerId(entity.getReviewerId())
                .reviewerName(entity.getReviewerName())
                .formId(entity.getFormId())
                .formVersion(entity.getFormVersion())
                .status(entity.getStatus())
                .finalScore(entity.getFinalScore())
                .passed(entity.getPassed())
                .criticalFailure(entity.getCriticalFailure())
                .criticalFailureReason(entity.getCriticalFailureReason())
                .resolutionAccuracy(entity.getResolutionAccuracy())
                .accuracyNotes(entity.getAccuracyNotes())
                .reviewSummary(entity.getReviewSummary())
                .reviewerNotes(entity.getReviewerNotes())
                .approverId(entity.getApproverId())
                .approverName(entity.getApproverName())
                .assignedAt(entity.getAssignedAt())
                .startedAt(entity.getStartedAt())
                .submittedAt(entity.getSubmittedAt())
                .approvedAt(entity.getApprovedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .responses(respDtos)
                .build();
    }

    private QualityCriterionResponseDto toResponseDto(QualityCriterionResponseEntity entity) {
        return QualityCriterionResponseDto.builder()
                .responseId(entity.getResponseId())
                .reviewId(entity.getReview() != null ? entity.getReview().getReviewId() : null)
                .criterionId(entity.getCriterionId())
                .criterionTitle(entity.getCriterionTitle())
                .criterionCategory(entity.getCriterionCategory())
                .responseValue(entity.getResponseValue())
                .awardedPoints(entity.getAwardedPoints())
                .maxPoints(entity.getMaxPoints())
                .isNotApplicable(entity.getIsNotApplicable())
                .criticalFailureFlag(entity.getCriticalFailureFlag())
                .evidenceReference(entity.getEvidenceReference())
                .evidenceSummary(entity.getEvidenceSummary())
                .reviewerComment(entity.getReviewerComment())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

