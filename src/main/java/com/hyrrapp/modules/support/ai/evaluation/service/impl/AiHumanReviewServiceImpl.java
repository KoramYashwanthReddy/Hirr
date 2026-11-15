package com.hyrrapp.modules.support.ai.evaluation.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.ai.evaluation.dto.AiReviewDecisionDto;
import com.hyrrapp.modules.support.ai.evaluation.dto.AiReviewRequestDto;
import com.hyrrapp.modules.support.ai.evaluation.dto.AssignReviewerRequest;
import com.hyrrapp.modules.support.ai.evaluation.dto.SubmitReviewDecisionRequest;
import com.hyrrapp.modules.support.ai.evaluation.entity.AiReviewDecisionEntity;
import com.hyrrapp.modules.support.ai.evaluation.entity.AiReviewRequestEntity;
import com.hyrrapp.modules.support.ai.evaluation.repository.AiReviewDecisionRepository;
import com.hyrrapp.modules.support.ai.evaluation.repository.AiReviewRequestRepository;
import com.hyrrapp.modules.support.ai.evaluation.service.AiHumanReviewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiHumanReviewServiceImpl implements AiHumanReviewService {

    private final AiReviewRequestRepository reviewRepository;
    private final AiReviewDecisionRepository decisionRepository;

    @Override
    @Transactional
    public AiReviewRequestDto createReviewRequest(AiReviewRequestDto request) {
        String reviewId = "REV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String warningsStr = request.getValidationWarnings() != null ?
                String.join(" | ", request.getValidationWarnings()) : null;

        AiReviewRequestEntity entity = AiReviewRequestEntity.builder()
                .reviewId(reviewId)
                .evaluationId(request.getEvaluationId())
                .ticketReference(request.getTicketReference())
                .operationType(request.getOperationType())
                .companyId(request.getCompanyId())
                .policyId(request.getPolicyId())
                .policyVersion(request.getPolicyVersion() != null ? request.getPolicyVersion() : 1)
                .reviewReason(request.getReviewReason() != null ? request.getReviewReason() : "AI Confidence below acceptance threshold")
                .priority(request.getPriority() != null ? request.getPriority() : "MEDIUM")
                .confidenceScore(request.getConfidenceScore())
                .proposedOutput(request.getProposedOutput())
                .validationWarnings(warningsStr)
                .supportingEvidence(request.getSupportingEvidence())
                .status("PENDING")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        AiReviewRequestEntity saved = reviewRepository.save(entity);
        log.info("Created AI human review request: {} for ticket: {} operation: {}",
                reviewId, request.getTicketReference(), request.getOperationType());
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiReviewRequestDto> getReviewQueue(String status, String operationType) {
        List<AiReviewRequestEntity> list;
        if (status != null && !status.isBlank()) {
            list = reviewRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase());
        } else {
            list = reviewRepository.findTop50ByOrderByCreatedAtDesc();
        }

        return list.stream()
                .filter(r -> operationType == null || operationType.isBlank() || operationType.equalsIgnoreCase(r.getOperationType()))
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public AiReviewRequestDto getReview(String reviewId) {
        AiReviewRequestEntity entity = reviewRepository.findByReviewId(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review request not found: " + reviewId));
        return toDto(entity);
    }

    @Override
    @Transactional
    public AiReviewRequestDto assignReviewer(String reviewId, AssignReviewerRequest request, UserPrincipal principal) {
        AiReviewRequestEntity entity = reviewRepository.findByReviewId(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review request not found: " + reviewId));

        entity.setAssignedReviewerId(request.getReviewerId());
        entity.setAssignedReviewerName(request.getReviewerName() != null ? request.getReviewerName() : "Support Reviewer");
        entity.setStatus("ASSIGNED");
        entity.setUpdatedAt(LocalDateTime.now());

        AiReviewRequestEntity saved = reviewRepository.save(entity);
        log.info("Assigned AI review {} to reviewer {}", reviewId, request.getReviewerId());
        return toDto(saved);
    }

    @Override
    @Transactional
    public AiReviewRequestDto claimReview(String reviewId, UserPrincipal principal) {
        AiReviewRequestEntity entity = reviewRepository.findByReviewId(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review request not found: " + reviewId));

        String reviewerId = principal != null ? String.valueOf(principal.getId()) : "current_agent";
        String reviewerName = principal != null ? principal.getUsername() : "Support Agent";

        entity.setAssignedReviewerId(reviewerId);
        entity.setAssignedReviewerName(reviewerName);
        entity.setStatus("IN_REVIEW");
        entity.setUpdatedAt(LocalDateTime.now());

        AiReviewRequestEntity saved = reviewRepository.save(entity);
        log.info("Claimed AI review {} by reviewer {}", reviewId, reviewerId);
        return toDto(saved);
    }

    @Override
    @Transactional
    public AiReviewDecisionDto submitDecision(String reviewId, SubmitReviewDecisionRequest request, UserPrincipal principal) {
        AiReviewRequestEntity entity = reviewRepository.findByReviewId(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review request not found: " + reviewId));

        if ("APPROVED".equalsIgnoreCase(entity.getStatus()) || "REJECTED".equalsIgnoreCase(entity.getStatus()) || "CANCELLED".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Review has already reached a terminal state: " + entity.getStatus());
        }

        String decisionUpper = request.getDecision().toUpperCase();
        String targetStatus;
        switch (decisionUpper) {
            case "APPROVE":
            case "EDIT_AND_APPROVE":
                targetStatus = "APPROVED";
                break;
            case "REJECT":
                targetStatus = "REJECTED";
                break;
            case "REQUEST_CHANGES":
                targetStatus = "CHANGES_REQUESTED";
                break;
            case "CANCEL":
                targetStatus = "CANCELLED";
                break;
            default:
                throw new IllegalArgumentException("Invalid review decision: " + request.getDecision());
        }

        String decisionId = "DEC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String reviewerId = principal != null ? String.valueOf(principal.getId()) : "reviewer";
        String reviewerName = principal != null ? principal.getUsername() : "Support Lead";
        String reviewerRole = (principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()) ?
                principal.getAuthorities().iterator().next().getAuthority() : "ROLE_SUPPORT_LEAD";

        AiReviewDecisionEntity decisionEntity = AiReviewDecisionEntity.builder()
                .decisionId(decisionId)
                .reviewId(reviewId)
                .reviewerId(reviewerId)
                .reviewerName(reviewerName)
                .reviewerRole(reviewerRole)
                .decision(decisionUpper)
                .feedbackCode(request.getFeedbackCode().toUpperCase())
                .decisionReason(request.getDecisionReason())
                .editedContent(request.getEditedContent())
                .policyVersionApplied(entity.getPolicyVersion())
                .createdAt(LocalDateTime.now())
                .build();

        decisionRepository.save(decisionEntity);

        entity.setStatus(targetStatus);
        entity.setUpdatedAt(LocalDateTime.now());
        reviewRepository.save(entity);

        log.info("Recorded review decision: {} ({}) for review: {} by: {}. No-Auto-Dispatch invariant enforced.",
                decisionId, decisionUpper, reviewId, reviewerName);

        return toDecisionDto(decisionEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiReviewDecisionDto> getReviewHistory(String reviewId) {
        return decisionRepository.findByReviewIdOrderByCreatedAtDesc(reviewId).stream()
                .map(this::toDecisionDto)
                .collect(Collectors.toList());
    }

    private AiReviewRequestDto toDto(AiReviewRequestEntity entity) {
        List<String> warnings = entity.getValidationWarnings() != null ?
                Arrays.asList(entity.getValidationWarnings().split(" \\| ")) : Collections.emptyList();

        return AiReviewRequestDto.builder()
                .reviewId(entity.getReviewId())
                .evaluationId(entity.getEvaluationId())
                .ticketReference(entity.getTicketReference())
                .operationType(entity.getOperationType())
                .companyId(entity.getCompanyId())
                .policyId(entity.getPolicyId())
                .policyVersion(entity.getPolicyVersion())
                .reviewReason(entity.getReviewReason())
                .priority(entity.getPriority())
                .confidenceScore(entity.getConfidenceScore())
                .proposedOutput(entity.getProposedOutput())
                .validationWarnings(warnings)
                .supportingEvidence(entity.getSupportingEvidence())
                .status(entity.getStatus())
                .assignedReviewerId(entity.getAssignedReviewerId())
                .assignedReviewerName(entity.getAssignedReviewerName())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private AiReviewDecisionDto toDecisionDto(AiReviewDecisionEntity entity) {
        return AiReviewDecisionDto.builder()
                .decisionId(entity.getDecisionId())
                .reviewId(entity.getReviewId())
                .reviewerId(entity.getReviewerId())
                .reviewerName(entity.getReviewerName())
                .reviewerRole(entity.getReviewerRole())
                .decision(entity.getDecision())
                .feedbackCode(entity.getFeedbackCode())
                .decisionReason(entity.getDecisionReason())
                .editedContent(entity.getEditedContent())
                .policyVersionApplied(entity.getPolicyVersionApplied())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

