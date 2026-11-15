package com.hyrrapp.modules.support.incident.escalation.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "escalation_ownership_history",
        indexes = {
                @Index(name = "idx_eoh_escalation_id", columnList = "escalation_id"),
                @Index(name = "idx_eoh_new_owner", columnList = "new_owner_id"),
                @Index(name = "idx_eoh_assigned_at", columnList = "assigned_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationOwnershipHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "escalation_id", nullable = false)
    private Long escalationId;

    @Column(name = "previous_owner_id", length = 64)
    private String previousOwnerId;

    @Column(name = "previous_owner_name")
    private String previousOwnerName;

    @Column(name = "new_owner_id", nullable = false, length = 64)
    private String newOwnerId;

    @Column(name = "new_owner_name", nullable = false)
    private String newOwnerName;

    @Column(name = "new_owner_email")
    private String newOwnerEmail;

    @Column(name = "handoff_type", nullable = false, length = 32)
    @Builder.Default
    private String handoffType = "REASSIGNMENT";

    @Column(name = "handoff_reason", nullable = false, columnDefinition = "TEXT")
    private String handoffReason;

    @Column(name = "handoff_summary", columnDefinition = "TEXT")
    private String handoffSummary;

    @Column(name = "pending_tasks", columnDefinition = "TEXT")
    private String pendingTasks;

    @Column(name = "requester_id", nullable = false, length = 64)
    private String requesterId;

    @Column(name = "requester_name", nullable = false)
    private String requesterName;

    @CreationTimestamp
    @Column(name = "assigned_at", nullable = false, updatable = false)
    private LocalDateTime assignedAt;

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @Column(name = "is_acknowledged", nullable = false)
    @Builder.Default
    private Boolean isAcknowledged = false;
}

