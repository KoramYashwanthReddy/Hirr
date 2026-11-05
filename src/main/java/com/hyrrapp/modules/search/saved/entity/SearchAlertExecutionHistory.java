package com.hyrrapp.modules.search.saved.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Historical audit log of automated and manual saved search alert evaluations (Module 72).
 */
@Entity
@Table(
        name = "search_alert_execution_history",
        indexes = {
                @Index(name = "idx_alert_hist_search_started", columnList = "saved_search_id, started_at"),
                @Index(name = "idx_alert_hist_user", columnList = "user_id"),
                @Index(name = "idx_alert_hist_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchAlertExecutionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "execution_id", nullable = false, unique = true, length = 64)
    private String executionId;

    @Column(name = "saved_search_id", nullable = false)
    private Long savedSearchId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Builder.Default
    @Column(name = "status", nullable = false, length = 50)
    private String status = "PENDING"; // PENDING, RUNNING, COMPLETED, COMPLETED_WITH_ERRORS, FAILED, SKIPPED, CANCELLED

    @Builder.Default
    @Column(name = "total_matches", nullable = false)
    private Integer totalMatches = 0;

    @Builder.Default
    @Column(name = "new_matches_count", nullable = false)
    private Integer newMatchesCount = 0;

    @Builder.Default
    @Column(name = "notification_status", nullable = false, length = 50)
    private String notificationStatus = "NOT_SENT"; // SENT, NOT_SENT, FAILED, SKIPPED

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.startedAt == null) {
            this.startedAt = now;
        }
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.executionId == null || this.executionId.isBlank()) {
            this.executionId = "exec_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
    }
}

