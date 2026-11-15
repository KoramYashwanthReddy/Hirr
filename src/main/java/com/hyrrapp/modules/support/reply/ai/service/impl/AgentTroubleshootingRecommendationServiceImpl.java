package com.hyrrapp.modules.support.reply.ai.service.impl;

import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.reply.ai.dto.AiTroubleshootingRecommendationResponse;
import com.hyrrapp.modules.support.reply.ai.dto.DecisionTroubleshootingRecommendationRequest;
import com.hyrrapp.modules.support.reply.ai.entity.AiTroubleshootingRecommendationEntity;
import com.hyrrapp.modules.support.reply.ai.repository.AiTroubleshootingRecommendationRepository;
import com.hyrrapp.modules.support.reply.ai.service.AgentTroubleshootingRecommendationService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentTroubleshootingRecommendationServiceImpl implements AgentTroubleshootingRecommendationService {

    private final AiTroubleshootingRecommendationRepository recommendationRepository;
    private final SupportTicketService supportTicketService;
    private final SupportKnowledgeArticleRepository articleRepository;

    @Override
    @Transactional
    public List<AiTroubleshootingRecommendationResponse> generateTroubleshootingRecommendations(
            String ticketReference,
            String actorUserId,
            String actorRole,
            String companyScope
    ) {
        log.info("Generating troubleshooting recommendations for ticket: {} by user: {}", ticketReference, actorUserId);

        TicketDto ticket = supportTicketService.findTicketByReference(ticketReference)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + ticketReference));

        List<SupportKnowledgeArticleEntity> publishedArticles = articleRepository.findByLifecycleState("PUBLISHED");

        // Grounding with relevant diagnostic knowledge
        List<AiTroubleshootingRecommendationEntity> recommendations = new ArrayList<>();

        // 1. Primary Category/Diagnostic Check
        String primaryTitle = "Verify " + (ticket.getCategoryName() != null ? ticket.getCategoryName() : "Configuration") + " Prerequisites";
        String primaryDesc = "Inspect user payload, permissions, and service status for category: " + ticket.getCategoryName();
        String articleRef = publishedArticles.stream()
                .filter(a -> ticket.getCategoryName() != null && a.getTitle().toLowerCase().contains(ticket.getCategoryName().toLowerCase().split(" ")[0]))
                .map(SupportKnowledgeArticleEntity::getArticleId)
                .findFirst()
                .orElse(publishedArticles.isEmpty() ? null : publishedArticles.get(0).getArticleId());

        AiTroubleshootingRecommendationEntity rec1 = AiTroubleshootingRecommendationEntity.builder()
                .recommendationId("REC-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                .ticketReference(ticketReference)
                .companyId(ticket.getCompanyId())
                .title(primaryTitle)
                .description(primaryDesc)
                .rationale("Category-specific troubleshooting playbook alignment.")
                .stepsToPerform("1. Check customer permission matrix.\n2. Review audit trail timestamps.\n3. Verify error code.")
                .expectedObservation("Prerequisites confirmed without authorization anomalies.")
                .evidenceToCollect("Screenshots and client network payloads.")
                .referencedArticleId(articleRef)
                .isPreviouslyAttempted(false)
                .isDestructive(false)
                .decisionStatus("PENDING")
                .build();
        recommendations.add(rec1);

        // 2. Gateway/Authentication Step
        AiTroubleshootingRecommendationEntity rec2 = AiTroubleshootingRecommendationEntity.builder()
                .recommendationId("REC-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                .ticketReference(ticketReference)
                .companyId(ticket.getCompanyId())
                .title("Verify Token Expiration & Step-Up Authentication")
                .description("Check if session challenge timed out during request submission.")
                .rationale("High correlation with 504/403 customer error reports.")
                .stepsToPerform("1. Query authentication log for user.\n2. Verify MFA token lifetime.\n3. Request user hard refresh.")
                .expectedObservation("Valid session token active.")
                .evidenceToCollect("Auth request correlation ID.")
                .referencedArticleId(articleRef)
                .isPreviouslyAttempted(ticket.getDescription() != null && ticket.getDescription().toLowerCase().contains("already tried"))
                .isDestructive(false)
                .decisionStatus("PENDING")
                .build();
        recommendations.add(rec2);

        recommendationRepository.saveAll(recommendations);

        return recommendations.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiTroubleshootingRecommendationResponse> getRecommendations(String ticketReference) {
        return recommendationRepository.findByTicketReferenceOrderByCreatedAtDesc(ticketReference).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public AiTroubleshootingRecommendationResponse decideRecommendation(
            String ticketReference,
            String recommendationId,
            DecisionTroubleshootingRecommendationRequest request,
            String actorUserId,
            String actorRole
    ) {
        // Auditor Zero-Mutation Guard
        if (actorRole != null && actorRole.toUpperCase().contains("AUDITOR")) {
            log.warn("Auditor Zero-Mutation Guard: Auditor {} attempted recommendation decision", actorUserId);
            throw new org.springframework.security.access.AccessDeniedException("Auditors have strictly read-only access.");
        }

        AiTroubleshootingRecommendationEntity rec = recommendationRepository.findByRecommendationId(recommendationId)
                .orElseThrow(() -> new IllegalArgumentException("Recommendation not found: " + recommendationId));

        if (!rec.getTicketReference().equalsIgnoreCase(ticketReference)) {
            throw new IllegalArgumentException("Ticket reference mismatch.");
        }

        rec.setDecisionStatus(request.getDecision().toUpperCase());
        rec.setReviewedByUserId(actorUserId);
        rec.setReviewedAt(LocalDateTime.now());
        rec.setReviewNotes(request.getReviewNotes());

        recommendationRepository.save(rec);
        return mapToDto(rec);
    }

    private AiTroubleshootingRecommendationResponse mapToDto(AiTroubleshootingRecommendationEntity e) {
        return AiTroubleshootingRecommendationResponse.builder()
                .recommendationId(e.getRecommendationId())
                .ticketReference(e.getTicketReference())
                .title(e.getTitle())
                .description(e.getDescription())
                .rationale(e.getRationale())
                .stepsToPerform(e.getStepsToPerform())
                .expectedObservation(e.getExpectedObservation())
                .evidenceToCollect(e.getEvidenceToCollect())
                .referencedArticleId(e.getReferencedArticleId())
                .isPreviouslyAttempted(e.getIsPreviouslyAttempted())
                .isDestructive(e.getIsDestructive())
                .decisionStatus(e.getDecisionStatus())
                .reviewedByUserId(e.getReviewedByUserId())
                .reviewedAt(e.getReviewedAt())
                .reviewNotes(e.getReviewNotes())
                .createdAt(e.getCreatedAt())
                .build();
    }
}

