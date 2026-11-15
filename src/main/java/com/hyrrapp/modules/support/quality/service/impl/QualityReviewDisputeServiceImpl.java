package com.hyrrapp.modules.support.quality.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.quality.dto.AdjudicateDisputeRequest;
import com.hyrrapp.modules.support.quality.dto.CreateReviewDisputeRequest;
import com.hyrrapp.modules.support.quality.dto.QualityReviewDisputeDto;
import com.hyrrapp.modules.support.quality.entity.QualityAuditEventEntity;
import com.hyrrapp.modules.support.quality.entity.QualityReviewDisputeEntity;
import com.hyrrapp.modules.support.quality.entity.QualityReviewEntity;
import com.hyrrapp.modules.support.quality.repository.QualityAuditEventRepository;
import com.hyrrapp.modules.support.quality.repository.QualityReviewDisputeRepository;
import com.hyrrapp.modules.support.quality.repository.QualityReviewRepository;
import com.hyrrapp.modules.support.quality.service.QualityReviewDisputeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class QualityReviewDisputeServiceImpl implements QualityReviewDisputeService {

    private final QualityReviewDisputeRepository disputeRepository;
    private final QualityReviewRepository reviewRepository;
    private final QualityAuditEventRepository auditEventRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<QualityReviewDisputeDto> searchDisputes(String status, Long agentId, Pageable pageable) {
        return disputeRepository.searchDisputes(status, agentId, pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public QualityReviewDisputeDto getDispute(String disputeId) {
        QualityReviewDisputeEntity entity = disputeRepository.findByDisputeId(disputeId)
                .orElseThrow(() -> new IllegalArgumentException("Quality dispute not found: " + disputeId));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<QualityReviewDisputeDto> getDisputesForReview(String reviewId) {
        return disputeRepository.findByReviewId(reviewId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public QualityReviewDisputeDto submitDispute(String reviewId, CreateReviewDisputeRequest request, UserPrincipal principal) {
        QualityReviewEntity review = reviewRepository.findByReviewId(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Quality review not found: " + reviewId));

        if (!List.of("SUBMITTED", "APPROVED").contains(review.getStatus())) {
            throw new IllegalStateException("Cannot dispute review in status: " + review.getStatus());
        }

        Long agentId = principal != null ? principal.getId() : review.getAgentId();
        String agentName = principal != null ? principal.getUsername() : review.getAgentName();

        String disputeId = "DSP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        QualityReviewDisputeEntity dispute = QualityReviewDisputeEntity.builder()
                .disputeId(disputeId)
                .reviewId(reviewId)
                .disputingAgentId(agentId)
                .disputingAgentName(agentName)
                .disputeReason(request.getDisputeReason())
                .supportingEvidence(request.getSupportingEvidence())
                .status("SUBMITTED")
                .submittedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        QualityReviewDisputeEntity saved = disputeRepository.save(dispute);

        // Put review in DISPUTED status while preserving original scores and findings
        review.setStatus("DISPUTED");
        review.setUpdatedAt(LocalDateTime.now());
        reviewRepository.save(review);

        recordAudit("DISPUTE", disputeId, "DISPUTE_SUBMITTED", agentId, agentName, "Submitted dispute for review " + reviewId);
        log.info("Submitted dispute {} for review {} by agent {}", disputeId, reviewId, agentId);
        return toDto(saved);
    }

    @Override
    @Transactional
    public QualityReviewDisputeDto adjudicateDispute(String disputeId, AdjudicateDisputeRequest request, UserPrincipal principal) {
        QualityReviewDisputeEntity dispute = disputeRepository.findByDisputeId(disputeId)
                .orElseThrow(() -> new IllegalArgumentException("Quality dispute not found: " + disputeId));

        QualityReviewEntity review = reviewRepository.findByReviewId(dispute.getReviewId())
                .orElseThrow(() -> new IllegalArgumentException("Quality review not found: " + dispute.getReviewId()));

        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "Quality Lead";

        String outcome = request.getAdjudicationOutcome().toUpperCase();
        dispute.setAdjudicatorId(actorId);
        dispute.setAdjudicatorName(actorName);
        dispute.setAdjudicationOutcome(outcome);
        dispute.setAdjudicationNotes(request.getAdjudicationNotes());
        dispute.setAdjudicatedAt(LocalDateTime.now());
        dispute.setUpdatedAt(LocalDateTime.now());

        if ("UPHELD_ORIGINAL".equals(outcome) || "UPHELD".equals(outcome)) {
            dispute.setStatus("UPHELD");
            review.setStatus("APPROVED"); // Restore approved state
        } else if ("SCORE_REVISED".equals(outcome) || "REVISED".equals(outcome)) {
            dispute.setStatus("REVISED");
            if (request.getRevisedScore() != null) {
                review.setFinalScore(request.getRevisedScore());
                review.setPassed(request.getRevisedScore() >= 85.0);
            }
            review.setStatus("APPROVED");
        } else if ("REVIEW_OVERTURNED".equals(outcome) || "OVERTURNED".equals(outcome)) {
            dispute.setStatus("OVERTURNED");
            review.setStatus("CANCELLED");
        } else {
            dispute.setStatus("CANCELLED");
            review.setStatus("APPROVED");
        }

        review.setUpdatedAt(LocalDateTime.now());
        reviewRepository.save(review);
        QualityReviewDisputeEntity saved = disputeRepository.save(dispute);

        recordAudit("DISPUTE", disputeId, "DISPUTE_ADJUDICATED", actorId, actorName, "Adjudicated dispute: " + outcome);
        log.info("Adjudicated dispute {} as {} by {}", disputeId, outcome, actorId);
        return toDto(saved);
    }

    private void recordAudit(String entityType, String entityId, String action, Long actorId, String actorName, String details) {
        QualityAuditEventEntity event = QualityAuditEventEntity.builder()
                .eventId("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType(entityType)
                .entityId(entityId)
                .action(action)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole("QUALITY_LEAD")
                .detailsJson(details)
                .createdAt(LocalDateTime.now())
                .build();
        auditEventRepository.save(event);
    }

    private QualityReviewDisputeDto toDto(QualityReviewDisputeEntity entity) {
        String ticketRef = reviewRepository.findByReviewId(entity.getReviewId())
                .map(QualityReviewEntity::getTicketReference)
                .orElse("");

        return QualityReviewDisputeDto.builder()
                .disputeId(entity.getDisputeId())
                .reviewId(entity.getReviewId())
                .ticketReference(ticketRef)
                .disputingAgentId(entity.getDisputingAgentId())
                .disputingAgentName(entity.getDisputingAgentName())
                .disputeReason(entity.getDisputeReason())
                .supportingEvidence(entity.getSupportingEvidence())
                .status(entity.getStatus())
                .adjudicatorId(entity.getAdjudicatorId())
                .adjudicatorName(entity.getAdjudicatorName())
                .adjudicationOutcome(entity.getAdjudicationOutcome())
                .adjudicationNotes(entity.getAdjudicationNotes())
                .submittedAt(entity.getSubmittedAt())
                .adjudicatedAt(entity.getAdjudicatedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

