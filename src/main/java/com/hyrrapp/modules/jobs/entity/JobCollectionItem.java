package com.hyrrapp.modules.jobs.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Membership relation associating a JobPosting with a JobCollection (Module 23).
 */
@Entity
@Table(
        name = "job_collection_items",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_job_collection_items_collection_job", columnNames = {"collection_id", "job_id"})
        },
        indexes = {
                @Index(name = "idx_job_collection_items_collection", columnList = "collection_id"),
                @Index(name = "idx_job_collection_items_job", columnList = "job_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobCollectionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "collection_id", nullable = false)
    private Long collectionId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "added_at", nullable = false, updatable = false)
    private LocalDateTime addedAt;

    @PrePersist
    protected void onCreate() {
        if (this.addedAt == null) {
            this.addedAt = LocalDateTime.now();
        }
    }
}
