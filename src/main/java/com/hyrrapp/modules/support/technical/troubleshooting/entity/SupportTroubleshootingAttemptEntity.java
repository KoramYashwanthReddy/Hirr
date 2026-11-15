package com.hyrrapp.modules.support.technical.troubleshooting.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_troubleshooting_attempts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sta_attempt_id", columnNames = {"attempt_id"})
        },
        indexes = {
                @Index(name = "idx_sta_attempt_id", columnList = "attempt_id"),
                @Index(name = "idx_sta_case_id", columnList = "case_id"),
                @Index(name = "idx_sta_playbook_id", columnList = "playbook_id"),
                @Index(name = "idx_sta_status", columnList = "status"),
                @Index(name = "idx_sta_eng_id", columnList = "initiating_engineer_id"),
                @Index(name = "idx_sta_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTroubleshootingAttemptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "attempt_id", nullable = false, unique = true, length = 64)
    private String attemptId;

    @Column(name = "case_id", nullable = false, length = 64)
    private String caseId;

    @Column(name = "playbook_id", nullable = false, length = 64)
    private String playbookId;

    @Column(name = "playbook_version", nullable = false)
    @Builder.Default
    private Integer playbookVersion = 1;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "IN_PROGRESS";

    @Column(name = "final_outcome", length = 64)
    private String finalOutcome;

    @Column(name = "outcome_notes", columnDefinition = "TEXT")
    private String outcomeNotes;

    @Column(name = "initiating_engineer_id", nullable = false, length = 128)
    private String initiatingEngineerId;

    @Column(name = "initiating_engineer_name", nullable = false, length = 128)
    private String initiatingEngineerName;

    @Column(name = "started_at", nullable = false)
    @Builder.Default
    private LocalDateTime startedAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}

