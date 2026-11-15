package com.hyrrapp.modules.support.technical.troubleshooting.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_troubleshooting_step_results",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_stsr_result_id", columnNames = {"result_id"}),
                @UniqueConstraint(name = "uq_stsr_attempt_step", columnNames = {"attempt_id", "step_id"})
        },
        indexes = {
                @Index(name = "idx_stsr_result_id", columnList = "result_id"),
                @Index(name = "idx_stsr_attempt_id", columnList = "attempt_id"),
                @Index(name = "idx_stsr_step_id", columnList = "step_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTroubleshootingStepResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "result_id", nullable = false, unique = true, length = 64)
    private String resultId;

    @Column(name = "attempt_id", nullable = false, length = 64)
    private String attemptId;

    @Column(name = "step_id", nullable = false, length = 64)
    private String stepId;

    @Column(name = "step_order", nullable = false)
    private Integer stepOrder;

    @Column(name = "outcome", nullable = false, length = 32)
    private String outcome;

    @Column(name = "engineer_notes", columnDefinition = "TEXT")
    private String engineerNotes;

    @Column(name = "recorded_by", nullable = false, length = 128)
    private String recordedBy;

    @CreationTimestamp
    @Column(name = "recorded_at", nullable = false, updatable = false)
    private LocalDateTime recordedAt;
}

