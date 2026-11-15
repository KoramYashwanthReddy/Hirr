package com.hyrrapp.modules.support.triage.service.impl;

import com.hyrrapp.modules.support.assignment.dto.AssignTicketRequest;
import com.hyrrapp.modules.support.assignment.dto.CurrentAssignmentDto;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.triage.dto.DecisionRoutingRecommendationRequest;
import com.hyrrapp.modules.support.triage.dto.TicketRoutingRecommendationResponse;
import com.hyrrapp.modules.support.triage.entity.TicketRoutingRecommendationEntity;
import com.hyrrapp.modules.support.triage.entity.TicketTriageAuditLogEntity;
import com.hyrrapp.modules.support.triage.repository.TicketRoutingRecommendationRepository;
import com.hyrrapp.modules.support.triage.repository.TicketTriageAuditLogRepository;
import com.hyrrapp.modules.support.triage.service.TicketRoutingRecommendationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketRoutingRecommendationServiceImpl implements TicketRoutingRecommendationService {

    private final TicketRoutingRecommendationRepository recommendationRepository;
    private final TicketTriageAuditLogRepository auditLogRepository;
    private final SupportTicketService supportTicketService;
    private final SupportQueueService supportQueueService;
    private final SupportAssignmentService supportAssignmentService;

    @Override
    @Transactional
    public List<TicketRoutingRecommendationResponse> generateRecommendations(String ticketReference, String actorUserId, String actorRole) {
        log.info("Generating routing recommendations for ticket: {} by actor: {}", ticketReference, actorUserId);
        TicketDto ticket = supportTicketService.findTicketByReference(ticketReference)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + ticketReference));

        List<SupportQueueDto> queues = supportQueueService.getAllQueues(ticket.getCompanyId(), true);
        List<TicketRoutingRecommendationEntity> recommendations = new ArrayList<>();

        if (queues == null || queues.isEmpty()) {
            log.warn("No queues configured in system. Storing fallback routing recommendation.");
            TicketRoutingRecommendationEntity fallback = TicketRoutingRecommendationEntity.builder()
                    .ticketId(ticket.getId())
                    .ticketReference(ticket.getPublicReference())
                    .companyId(ticket.getCompanyId())
                    .recommendedQueueId("QUEUE-GENERAL-TRIAGE")
                    .recommendedQueueName("General Triage Queue")
                    .recommendedTeamId("TEAM-TIER1-SUPPORT")
                    .recommendedTeamName("Tier 1 Support Team")
                    .routingScore(new BigDecimal("0.7000"))
                    .recommendationBasis("CATEGORY_MATCH")
                    .rationale("General triage fallback queue assignment.")
                    .status("GENERATED")
                    .build();
            recommendations.add(recommendationRepository.save(fallback));
        } else {
            for (SupportQueueDto queue : queues) {
                if (!queue.isEnabled()) continue;

                // Category or Skill matching
                double score = 0.65;
                String basis = "WORKLOAD_BALANCED";
                String rationale = "Balanced queue routing based on current capacity.";

                if (ticket.getCategoryName() != null && queue.getName() != null &&
                        queue.getName().toLowerCase().contains(ticket.getCategoryName().toLowerCase().split(" ")[0])) {
                    score = 0.95;
                    basis = "CATEGORY_MATCH";
                    rationale = "Direct category match with queue specialization.";
                } else if (ticket.getPriority() != null && "P1".equalsIgnoreCase(ticket.getPriority())) {
                    score = 0.85;
                    basis = "SKILL_MATCH";
                    rationale = "Urgent P1 priority requires specialist escalation queue.";
                }

                TicketRoutingRecommendationEntity entity = TicketRoutingRecommendationEntity.builder()
                        .ticketId(ticket.getId())
                        .ticketReference(ticket.getPublicReference())
                        .companyId(ticket.getCompanyId())
                        .recommendedQueueId(queue.getQueueId())
                        .recommendedQueueName(queue.getName())
                        .recommendedTeamId(queue.getDepartmentId() != null ? queue.getDepartmentId() : "TEAM-SUPPORT")
                        .recommendedTeamName(queue.getName() + " Specialists")
                        .routingScore(BigDecimal.valueOf(score))
                        .recommendationBasis(basis)
                        .rationale(rationale)
                        .status("GENERATED")
                        .build();

                recommendations.add(recommendationRepository.save(entity));
            }
        }

        auditLogRepository.save(TicketTriageAuditLogEntity.builder()
                .ticketReference(ticket.getPublicReference())
                .actionType("ROUTING_RECOMMENDATIONS_GENERATED")
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .details("Generated " + recommendations.size() + " routing recommendations.")
                .build());

        return recommendations.stream()
                .sorted(Comparator.comparing(TicketRoutingRecommendationEntity::getRoutingScore).reversed())
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketRoutingRecommendationResponse> getRecommendations(String ticketReference) {
        return recommendationRepository.findByTicketReferenceOrderByRoutingScoreDesc(ticketReference).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public TicketRoutingRecommendationResponse decideRecommendation(
            String ticketReference,
            Long recommendationId,
            DecisionRoutingRecommendationRequest request,
            String actorUserId,
            String actorRole
    ) {
        TicketRoutingRecommendationEntity recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new IllegalArgumentException("Routing recommendation not found: " + recommendationId));

        if (!recommendation.getTicketReference().equalsIgnoreCase(ticketReference)) {
            throw new IllegalArgumentException("Ticket reference mismatch.");
        }

        String decision = request.getDecision().toUpperCase();
        if (!List.of("ACCEPTED", "REJECTED").contains(decision)) {
            throw new IllegalArgumentException("Invalid routing decision: " + decision);
        }

        recommendation.setStatus(decision);
        recommendation.setDecisionByUserId(actorUserId);
        recommendation.setDecisionAt(LocalDateTime.now());
        recommendation.setDecisionNotes(request.getDecisionNotes());

        if ("ACCEPTED".equals(decision)) {
            // Invariant: Acceptance revalidates eligibility and invokes canonical assignment service!
            log.info("Accepting routing recommendation {} for ticket {}. Invoking SupportAssignmentService.",
                    recommendationId, ticketReference);
            AssignTicketRequest assignReq = AssignTicketRequest.builder()
                    .queueId(recommendation.getRecommendedQueueId())
                    .reason("Accepted AI routing recommendation: " + recommendation.getRationale())
                    .build();

            Long actorIdNum = 1L;
            try {
                actorIdNum = Long.parseLong(actorUserId);
            } catch (Exception ignored) {}

            CurrentAssignmentDto assignment = supportAssignmentService.assignTicket(
                    ticketReference,
                    assignReq,
                    actorIdNum,
                    "actor@hyrrapp.internal"
            );

            if (assignment != null) {
                recommendation.setResultingAssignmentId(assignment.getAssignedQueueId() != null ? assignment.getAssignedQueueId() : "ASSIGNED");
            }

            // Mark other open recommendations for this ticket as SUPERSEDED
            List<TicketRoutingRecommendationEntity> others = recommendationRepository.findByTicketReferenceOrderByRoutingScoreDesc(ticketReference);
            for (TicketRoutingRecommendationEntity o : others) {
                if (!o.getId().equals(recommendation.getId()) && "GENERATED".equals(o.getStatus())) {
                    o.setStatus("SUPERSEDED");
                    recommendationRepository.save(o);
                }
            }
        }

        TicketRoutingRecommendationEntity saved = recommendationRepository.save(recommendation);

        auditLogRepository.save(TicketTriageAuditLogEntity.builder()
                .ticketReference(ticketReference)
                .actionType("ROUTING_DECIDED")
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .details("Routing recommendation " + decision + " for queue: " + recommendation.getRecommendedQueueName())
                .build());

        return mapToResponse(saved);
    }

    private TicketRoutingRecommendationResponse mapToResponse(TicketRoutingRecommendationEntity entity) {
        return TicketRoutingRecommendationResponse.builder()
                .id(entity.getId())
                .ticketId(entity.getTicketId())
                .ticketReference(entity.getTicketReference())
                .companyId(entity.getCompanyId())
                .recommendedQueueId(entity.getRecommendedQueueId())
                .recommendedQueueName(entity.getRecommendedQueueName())
                .recommendedTeamId(entity.getRecommendedTeamId())
                .recommendedTeamName(entity.getRecommendedTeamName())
                .recommendedSpecialistId(entity.getRecommendedSpecialistId())
                .recommendedSpecialistName(entity.getRecommendedSpecialistName())
                .routingScore(entity.getRoutingScore())
                .recommendationBasis(entity.getRecommendationBasis())
                .rationale(entity.getRationale())
                .status(entity.getStatus())
                .decisionByUserId(entity.getDecisionByUserId())
                .decisionAt(entity.getDecisionAt())
                .decisionNotes(entity.getDecisionNotes())
                .resultingAssignmentId(entity.getResultingAssignmentId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
