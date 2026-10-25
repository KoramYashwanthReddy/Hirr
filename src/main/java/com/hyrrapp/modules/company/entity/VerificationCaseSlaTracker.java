package com.hyrrapp.modules.company.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "verification_case_sla_trackers",
        indexes = {
                @Index(name = "idx_case_sla_case_id", columnList = "verification_case_id", unique = true),
                @Index(name = "idx_case_sla_status", columnList = "status"),
                @Index(name = "idx_case_sla_deadline", columnList = "sla_deadline"),
                @Index(name = "idx_case_sla_escalation", columnList = "escalation_level"),
                @Index(name = "idx_case_sla_reminder", columnList = "reminder_sent")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationCaseSlaTracker {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "verification_case_id", nullable = false, unique = true)
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
    private CompanyVerificationCase verificationCase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "policy_id")
    private VerificationSlaPolicy policy;

    @Column(name = "sla_start_time", nullable = false)
    private LocalDateTime slaStartTime;

    @Column(name = "sla_deadline", nullable = false)
    private LocalDateTime slaDeadline;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private VerificationSlaStatus status = VerificationSlaStatus.ON_TRACK;

    @Enumerated(EnumType.STRING)
    @Column(name = "escalation_level", nullable = false, length = 30)
    @Builder.Default
    private VerificationEscalationLevel escalationLevel = VerificationEscalationLevel.NONE;

    @Column(name = "reminder_sent", nullable = false)
    @Builder.Default
    private boolean reminderSent = false;

    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    @Column(name = "is_escalated", nullable = false)
    @Builder.Default
    private boolean escalated = false;

    @Column(name = "escalated_at")
    private LocalDateTime escalatedAt;

    @Column(name = "is_paused", nullable = false)
    @Builder.Default
    private boolean paused = false;

    @Column(name = "paused_at")
    private LocalDateTime pausedAt;

    @Column(name = "total_paused_duration_minutes", nullable = false)
    @Builder.Default
    private long totalPausedDurationMinutes = 0L;

    @Column(name = "actual_completed_at")
    private LocalDateTime actualCompletedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.slaStartTime == null) {
            this.slaStartTime = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
