package com.hyrrapp.modules.recruitment.calibration.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "calibration_consensus_history",
        indexes = {
                @Index(name = "idx_calibration_history_workspace", columnList = "workspace_id, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CalibrationConsensusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "actor_user_id", nullable = false)
    private Long actorUserId;

    @Column(name = "previous_status", length = 50)
    private String previousStatus;

    @Column(name = "new_status", nullable = false, length = 50)
    private String newStatus;

    @Column(name = "consensus_outcome", length = 50)
    private String consensusOutcome;

    @Column(name = "rationale", nullable = false, columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "participating_reviewers_json", columnDefinition = "TEXT")
    private String participatingReviewersJson;

    @Column(name = "outstanding_reviewers_json", columnDefinition = "TEXT")
    private String outstandingReviewersJson;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
