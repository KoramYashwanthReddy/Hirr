package com.hyrrapp.modules.support.workload.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_routing_decisions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_srd_decision_id", columnNames = {"decision_id"})
        },
        indexes = {
                @Index(name = "idx_srd_decision_id", columnList = "decision_id"),
                @Index(name = "idx_srd_ticket_ref", columnList = "ticket_reference"),
                @Index(name = "idx_srd_outcome", columnList = "outcome"),
                @Index(name = "idx_srd_agent", columnList = "selected_agent_id"),
                @Index(name = "idx_srd_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRoutingDecisionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "decision_id", nullable = false, unique = true, length = 64)
    private String decisionId;

    @Column(name = "ticket_reference", nullable = false, length = 64)
    private String ticketReference;

    @Column(name = "policy_id", length = 64)
    private String policyId;

    @Column(name = "policy_name", length = 128)
    private String policyName;

    @Column(name = "selected_agent_id")
    private Long selectedAgentId;

    @Column(name = "selected_agent_email", length = 128)
    private String selectedAgentEmail;

    @Column(name = "previous_agent_id")
    private Long previousAgentId;

    @Column(name = "assigned_queue_id", length = 64)
    private String assignedQueueId;

    @Column(name = "assigned_department_id", length = 64)
    private String assignedDepartmentId;

    @Column(name = "outcome", nullable = false, length = 32)
    private String outcome;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "candidate_count", nullable = false)
    @Builder.Default
    private int candidateCount = 0;

    @Column(name = "top_candidate_score", precision = 6, scale = 2)
    private BigDecimal topCandidateScore;

    @Column(name = "score_summary", columnDefinition = "TEXT")
    private String scoreSummary;

    @Column(name = "actor", nullable = false, length = 128)
    @Builder.Default
    private String actor = "ROUTING_ENGINE";

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

