package com.hyrrapp.modules.support.improvement.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "qip_coaching_sessions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CoachingSessionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, unique = true, length = 64)
    private String sessionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plan_id", referencedColumnName = "plan_id")
    private ImprovementPlanEntity plan;

    @Column(name = "coach_id", nullable = false)
    private Long coachId;

    @Column(name = "agent_id", nullable = false)
    private Long agentId;

    @Column(name = "session_title", nullable = false)
    private String sessionTitle;

    @Column(name = "session_type", nullable = false, length = 64)
    private String sessionType; // QUALITY_REVIEW_COACHING, TROUBLESHOOTING_COACHING, COMMUNICATION_COACHING, etc.

    @Column(name = "scheduled_start_time", nullable = false)
    private LocalDateTime scheduledStartTime;

    @Column(name = "scheduled_end_time", nullable = false)
    private LocalDateTime scheduledEndTime;

    @Column(name = "timezone", nullable = false, length = 64)
    @Builder.Default
    private String timezone = "UTC";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "SCHEDULED"; // PLANNED, SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED, RESCHEDULED

    @Column(name = "agenda", columnDefinition = "TEXT")
    private String agenda;

    @Column(name = "private_notes", columnDefinition = "TEXT")
    private String privateNotes;

    @Column(name = "agent_visible_notes", columnDefinition = "TEXT")
    private String agentVisibleNotes;

    @Column(name = "agreed_actions", columnDefinition = "TEXT")
    private String agreedActions;

    @Column(name = "follow_up_date")
    private LocalDate followUpDate;

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "reschedule_reason", columnDefinition = "TEXT")
    private String rescheduleReason;

    @Column(name = "outcome_summary", columnDefinition = "TEXT")
    private String outcomeSummary;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
}

