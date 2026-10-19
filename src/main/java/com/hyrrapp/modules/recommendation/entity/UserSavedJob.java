package com.hyrrapp.modules.recommendation.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Persistent record of a job posting bookmarked / saved by a job seeker.
 */
@Entity
@Table(
        name = "user_saved_jobs",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_user_saved_jobs",
                        columnNames = {"user_id", "job_id"}
                )
        },
        indexes = {
                @Index(name = "idx_saved_jobs_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_saved_jobs_job_id", columnList = "job_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSavedJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
