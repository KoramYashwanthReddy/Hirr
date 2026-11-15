package com.hyrrapp.modules.support.incident.escalation.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "escalation_deadlines",
        indexes = {
                @Index(name = "idx_edl_escalation_id", columnList = "escalation_id"),
                @Index(name = "idx_edl_status", columnList = "status"),
                @Index(name = "idx_edl_target", columnList = "target_deadline_at")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationDeadlineEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "escalation_id", nullable = false)
    private Long escalationId;

    @Column(name = "deadline_type", nullable = false, length = 32)
    private String deadlineType;

    @Column(name = "target_deadline_at", nullable = false)
    private LocalDateTime targetDeadlineAt;

    @Column(name = "actual_completed_at")
    private LocalDateTime actualCompletedAt;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "breach_minutes")
    @Builder.Default
    private Long breachMinutes = 0L;

    @Column(name = "status_change_reason", columnDefinition = "TEXT")
    private String statusChangeReason;

    @Column(name = "last_evaluated_at", nullable = false)
    @Builder.Default
    private LocalDateTime lastEvaluatedAt = LocalDateTime.now();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

