package com.hyrrapp.modules.support.technical.reproduction.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_bug_reproduction_attempts",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sbra_attempt_id", columnNames = {"attempt_id"})
        },
        indexes = {
                @Index(name = "idx_sbra_attempt_id", columnList = "attempt_id"),
                @Index(name = "idx_sbra_report_id", columnList = "report_id"),
                @Index(name = "idx_sbra_outcome", columnList = "outcome"),
                @Index(name = "idx_sbra_attempted_at", columnList = "attempted_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportBugReproductionAttemptEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "attempt_id", nullable = false, unique = true, length = 64)
    private String attemptId;

    @Column(name = "report_id", nullable = false, length = 64)
    private String reportId;

    @Column(name = "investigator_id", nullable = false, length = 128)
    private String investigatorId;

    @Column(name = "investigator_name", nullable = false, length = 128)
    private String investigatorName;

    @Column(name = "environment", nullable = false, length = 64)
    @Builder.Default
    private String environment = "PRODUCTION";

    @Column(name = "app_version", length = 64)
    private String appVersion;

    @Column(name = "outcome", nullable = false, length = 64)
    private String outcome;

    @Column(name = "attempt_notes", columnDefinition = "TEXT")
    private String attemptNotes;

    @Column(name = "blockers", columnDefinition = "TEXT")
    private String blockers;

    @CreationTimestamp
    @Column(name = "attempted_at", nullable = false, updatable = false)
    private LocalDateTime attemptedAt;
}

