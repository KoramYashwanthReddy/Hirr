package com.hyrrapp.modules.recruitment.calibration.entity;

import com.hyrrapp.modules.recruitment.calibration.enums.ConsensusOutcome;
import com.hyrrapp.modules.recruitment.calibration.enums.ConsensusStatus;
import com.hyrrapp.modules.recruitment.calibration.enums.DecisionReadinessStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
        name = "hiring_calibration_workspaces",
        indexes = {
                @Index(name = "uq_calibration_workspace_app", columnList = "company_id, application_id", unique = true),
                @Index(name = "idx_calibration_workspace_company_job", columnList = "company_id, job_id"),
                @Index(name = "idx_calibration_workspace_status", columnList = "company_id, consensus_status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HiringCalibrationWorkspace {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Enumerated(EnumType.STRING)
    @Column(name = "consensus_status", nullable = false, length = 50)
    @Builder.Default
    private ConsensusStatus consensusStatus = ConsensusStatus.PENDING_REVIEWS;

    @Enumerated(EnumType.STRING)
    @Column(name = "consensus_outcome", length = 50)
    private ConsensusOutcome consensusOutcome;

    @Column(name = "consensus_rationale", columnDefinition = "TEXT")
    private String consensusRationale;

    @Column(name = "consensus_recorded_by_user_id")
    private Long consensusRecordedByUserId;

    @Column(name = "consensus_recorded_at")
    private LocalDateTime consensusRecordedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision_readiness_status", nullable = false, length = 50)
    @Builder.Default
    private DecisionReadinessStatus decisionReadinessStatus = DecisionReadinessStatus.NOT_READY;

    @Column(name = "decision_blockers_json", columnDefinition = "TEXT")
    private String decisionBlockersJson;

    @Column(name = "hiring_decision_id")
    private Long hiringDecisionId;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 1L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "workspace", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<CalibrationDiscussionTopic> discussionTopics = new ArrayList<>();

    @OneToMany(mappedBy = "workspace", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<CalibrationActionItem> actionItems = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.consensusStatus == null) this.consensusStatus = ConsensusStatus.PENDING_REVIEWS;
        if (this.decisionReadinessStatus == null) this.decisionReadinessStatus = DecisionReadinessStatus.NOT_READY;
        if (this.version == null) this.version = 1L;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
