package com.hyrrapp.modules.jobs.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Structured user feedback / report for job listings (Module 23).
 */
@Entity
@Table(
        name = "job_feedbacks",
        indexes = {
                @Index(name = "idx_job_feedbacks_user", columnList = "user_id"),
                @Index(name = "idx_job_feedbacks_job", columnList = "job_id"),
                @Index(name = "idx_job_feedbacks_status", columnList = "status"),
                @Index(name = "idx_job_feedbacks_category", columnList = "category")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 100)
    private JobFeedbackCategory category;

    @Column(name = "message", length = 2000)
    private String message;

    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = LocalDateTime.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
