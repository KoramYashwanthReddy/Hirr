package com.hyrrapp.modules.support.triage.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ticket_routing_recommendations",
        indexes = {
                @Index(name = "idx_strr_ticket_ref", columnList = "ticket_reference"),
                @Index(name = "idx_strr_queue_id", columnList = "recommended_queue_id"),
                @Index(name = "idx_strr_status", columnList = "status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketRoutingRecommendationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_id", nullable = false)
    private Long ticketId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "company_id", length = 64)
    private String companyId;

    @Column(name = "recommended_queue_id", length = 64)
    private String recommendedQueueId;

    @Column(name = "recommended_queue_name", length = 128)
    private String recommendedQueueName;

    @Column(name = "recommended_team_id", length = 64)
    private String recommendedTeamId;

    @Column(name = "recommended_team_name", length = 128)
    private String recommendedTeamName;

    @Column(name = "recommended_specialist_id", length = 64)
    private String recommendedSpecialistId;

    @Column(name = "recommended_specialist_name", length = 255)
    private String recommendedSpecialistName;

    @Column(name = "routing_score", precision = 5, scale = 4, nullable = false)
    private BigDecimal routingScore;

    @Column(name = "recommendation_basis", nullable = false, length = 64)
    private String recommendationBasis; // CATEGORY_MATCH, SKILL_MATCH, WORKLOAD_BALANCED

    @Column(name = "rationale", columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "GENERATED"; // GENERATED, ACCEPTED, REJECTED, SUPERSEDED

    @Column(name = "decision_by_user_id", length = 64)
    private String decisionByUserId;

    @Column(name = "decision_at")
    private LocalDateTime decisionAt;

    @Column(name = "decision_notes", columnDefinition = "TEXT")
    private String decisionNotes;

    @Column(name = "resulting_assignment_id", length = 64)
    private String resultingAssignmentId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

