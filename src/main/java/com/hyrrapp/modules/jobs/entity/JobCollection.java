package com.hyrrapp.modules.jobs.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * User-owned job collection for organizing starred jobs into custom categories (Module 23).
 */
@Entity
@Table(
        name = "job_collections",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_job_collections_user_name", columnNames = {"user_id", "name"})
        },
        indexes = {
                @Index(name = "idx_job_collections_user", columnList = "user_id"),
                @Index(name = "idx_job_collections_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobCollection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "color", length = 30)
    @Builder.Default
    private String color = "#2563eb";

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
