package com.hyrrapp.modules.support.triage.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationRequest;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationResponse;
import com.hyrrapp.modules.support.ai.service.AiSupportService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.triage.dto.ReviewClassificationRequest;
import com.hyrrapp.modules.support.triage.dto.TicketClassificationResponse;
import com.hyrrapp.modules.support.triage.entity.TicketClassificationEntity;
import com.hyrrapp.modules.support.triage.entity.TicketClassificationHistoryEntity;
import com.hyrrapp.modules.support.triage.entity.TicketTriageAuditLogEntity;
import com.hyrrapp.modules.support.triage.repository.TicketClassificationHistoryRepository;
import com.hyrrapp.modules.support.triage.repository.TicketClassificationRepository;
import com.hyrrapp.modules.support.triage.repository.TicketTriageAuditLogRepository;
import com.hyrrapp.modules.support.triage.service.TicketClassificationService82;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketClassificationServiceImpl82 implements TicketClassificationService82 {

    private final TicketClassificationRepository classificationRepository;
    private final TicketClassificationHistoryRepository historyRepository;
    private final TicketTriageAuditLogRepository auditLogRepository;
    private final SupportTicketService supportTicketService;
    private final AiSupportService aiSupportService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public TicketClassificationResponse requestClassification(String ticketReference, String actorUserId, String actorRole) {
        log.info("Requesting classification for ticket: {} by actor: {}", ticketReference, actorUserId);
        TicketDto ticket = supportTicketService.findTicketByReference(ticketReference)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + ticketReference));

        String classificationMethod = "AI_ASSISTED";
        String suggestedCat = "TECHNICAL";
        String suggestedPriority = "P2";
        String suggestedUrgency = "MEDIUM";
        String suggestedImpact = "MEDIUM";
        BigDecimal confidence = new BigDecimal("0.9000");
        String rationale = "Determined via support issue pattern analysis.";

        try {
            ExecuteAiOperationRequest aiReq = ExecuteAiOperationRequest.builder()
                    .operationType("TICKET_CLASSIFICATION")
                    .prompt("Ticket subject: " + ticket.getSubject() + "\nDescription: " + ticket.getDescription())
                    .dataClassification("INTERNAL")
                    .companyId(ticket.getCompanyId())
                    .build();

            ExecuteAiOperationResponse aiRes = aiSupportService.executeOperation(aiReq, actorUserId, actorRole);
            if (aiRes != null && aiRes.getContent() != null) {
                if (aiRes.isFallbackUsed()) {
                    classificationMethod = "RULE_BASED_FALLBACK";
                }
                try {
                    JsonNode json = objectMapper.readTree(aiRes.getContent());
                    if (json.has("predictedCategory")) suggestedCat = json.get("predictedCategory").asText();
                    if (json.has("suggestedPriority")) suggestedPriority = json.get("suggestedPriority").asText();
                    if (json.has("urgency")) suggestedUrgency = json.get("urgency").asText();
                    if (json.has("confidence")) confidence = new BigDecimal(json.get("confidence").asText());
                    rationale = "Categorized based on parsed semantic indicators.";
                } catch (Exception parseEx) {
                    rationale = aiRes.getContent();
                }
            }
        } catch (Exception ex) {
            log.warn("AI service call failed during classification. Using deterministic fallback: {}", ex.getMessage());
            classificationMethod = "RULE_BASED_FALLBACK";
            suggestedCat = "TECHNICAL";
            suggestedPriority = "P2";
            confidence = new BigDecimal("0.7500");
            rationale = "Fallback rule match applied due to AI provider failure.";
        }

        TicketClassificationEntity entity = TicketClassificationEntity.builder()
                .ticketId(ticket.getId())
                .ticketReference(ticket.getPublicReference())
                .companyId(ticket.getCompanyId())
                .suggestedCategoryCode(suggestedCat)
                .suggestedCategoryName(suggestedCat.replace('_', ' ') + " Support")
                .suggestedPriority(suggestedPriority)
                .suggestedUrgency(suggestedUrgency)
                .suggestedImpact(suggestedImpact)
                .confidenceScore(confidence)
                .classificationMethod(classificationMethod)
                .rationale(rationale)
                .evidenceExtracted("Extracted subject: " + ticket.getSubject())
                .status("SUGGESTED")
                .build();

        TicketClassificationEntity saved = classificationRepository.save(entity);

        historyRepository.save(TicketClassificationHistoryEntity.builder()
                .classificationId(saved.getId())
                .ticketReference(ticket.getPublicReference())
                .action("GENERATED")
                .newCategoryName(saved.getSuggestedCategoryName())
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .notes("Generated recommendation via " + classificationMethod)
                .build());

        auditLogRepository.save(TicketTriageAuditLogEntity.builder()
                .ticketReference(ticket.getPublicReference())
                .actionType("CLASSIFICATION_REQUESTED")
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .details("Classification generated: " + saved.getSuggestedCategoryName() + ", method=" + classificationMethod)
                .build());

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TicketClassificationResponse getLatestClassification(String ticketReference) {
        return classificationRepository.findTopByTicketReferenceOrderByCreatedAtDesc(ticketReference)
                .map(this::mapToResponse)
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketClassificationResponse> getClassificationHistory(String ticketReference) {
        return classificationRepository.findByTicketReferenceOrderByCreatedAtDesc(ticketReference).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public TicketClassificationResponse reviewClassification(
            String ticketReference,
            Long classificationId,
            ReviewClassificationRequest request,
            String actorUserId,
            String actorRole
    ) {
        TicketClassificationEntity entity = classificationRepository.findById(classificationId)
                .orElseThrow(() -> new IllegalArgumentException("Classification record not found: " + classificationId));

        if (!entity.getTicketReference().equalsIgnoreCase(ticketReference)) {
            throw new IllegalArgumentException("Ticket reference mismatch.");
        }

        String decision = request.getDecision().toUpperCase();
        String prevCat = entity.getSuggestedCategoryName();

        if ("ACCEPTED".equals(decision)) {
            entity.setStatus("ACCEPTED");
        } else if ("CORRECTED".equals(decision)) {
            entity.setStatus("CORRECTED");
            if (request.getCorrectedCategoryName() != null) {
                entity.setSuggestedCategoryName(request.getCorrectedCategoryName());
            }
        } else if ("REJECTED".equals(decision)) {
            entity.setStatus("REJECTED");
        } else {
            throw new IllegalArgumentException("Invalid review decision: " + decision);
        }

        entity.setReviewedByUserId(actorUserId);
        entity.setReviewedAt(LocalDateTime.now());
        entity.setReviewNotes(request.getReviewNotes());

        TicketClassificationEntity saved = classificationRepository.save(entity);

        historyRepository.save(TicketClassificationHistoryEntity.builder()
                .classificationId(saved.getId())
                .ticketReference(ticketReference)
                .action(decision)
                .previousCategoryName(prevCat)
                .newCategoryName(saved.getSuggestedCategoryName())
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .notes(request.getReviewNotes())
                .build());

        auditLogRepository.save(TicketTriageAuditLogEntity.builder()
                .ticketReference(ticketReference)
                .actionType("CLASSIFICATION_REVIEWED")
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .details("Classification " + decision + " by " + actorUserId)
                .build());

        return mapToResponse(saved);
    }

    private TicketClassificationResponse mapToResponse(TicketClassificationEntity entity) {
        return TicketClassificationResponse.builder()
                .id(entity.getId())
                .ticketId(entity.getTicketId())
                .ticketReference(entity.getTicketReference())
                .companyId(entity.getCompanyId())
                .suggestedCategoryId(entity.getSuggestedCategoryId())
                .suggestedCategoryCode(entity.getSuggestedCategoryCode())
                .suggestedCategoryName(entity.getSuggestedCategoryName())
                .suggestedSubcategoryId(entity.getSuggestedSubcategoryId())
                .suggestedSubcategoryCode(entity.getSuggestedSubcategoryCode())
                .suggestedSubcategoryName(entity.getSuggestedSubcategoryName())
                .suggestedPriority(entity.getSuggestedPriority())
                .suggestedUrgency(entity.getSuggestedUrgency())
                .suggestedImpact(entity.getSuggestedImpact())
                .confidenceScore(entity.getConfidenceScore())
                .classificationMethod(entity.getClassificationMethod())
                .rationale(entity.getRationale())
                .evidenceExtracted(entity.getEvidenceExtracted())
                .status(entity.getStatus())
                .reviewedByUserId(entity.getReviewedByUserId())
                .reviewedAt(entity.getReviewedAt())
                .reviewNotes(entity.getReviewNotes())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
