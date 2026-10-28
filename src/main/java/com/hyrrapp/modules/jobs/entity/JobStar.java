package com.hyrrapp.modules.jobs.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Authoritative GitHub-style Star entity for job postings (Module 03).
 * Replaces legacy Likes/Dislikes with a dedicated user-job engagement model.
 * Enforces exactly one active star per user/job pair via unique constraint.
 */
@Entity
@Table(
        name = "job_stars",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_job_stars_user_job", columnNames = {"user_id", "job_id"})
        },
        indexes = {
                @Index(name = "idx_job_stars_user_created", columnList = "user_id, created_at"),
                @Index(name = "idx_job_stars_job_id", columnList = "job_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobStar {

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
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
