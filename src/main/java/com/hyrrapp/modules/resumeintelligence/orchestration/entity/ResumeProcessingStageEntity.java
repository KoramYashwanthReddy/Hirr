package com.hyrrapp.modules.resumeintelligence.orchestration.entity;

import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "resume_processing_stages", uniqueConstraints = {
        @UniqueConstraint(name = "uk_proc_job_stage", columnNames = {"job_id", "stage_type"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumeProcessingStageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ResumeProcessingJobEntity job;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage_type", nullable = false, length = 50)
    private ProcessingStageType stageType;

    @Column(name = "sequence_order", nullable = false)
    private int sequenceOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private ProcessingStageStatus status = ProcessingStageStatus.PENDING;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private int retryCount = 0;

    @Column(name = "duration_ms")
    @Builder.Default
    private long durationMs = 0L;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "skip_reason", length = 500)
    private String skipReason;

    @Column(name = "prerequisites_json", columnDefinition = "TEXT")
    private String prerequisitesJson;

    @Column(name = "diagnostics_json", columnDefinition = "TEXT")
    private String diagnosticsJson;
}

