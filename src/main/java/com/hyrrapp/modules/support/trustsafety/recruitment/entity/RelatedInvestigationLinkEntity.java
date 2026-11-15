package com.hyrrapp.modules.support.trustsafety.recruitment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "trust_safety_related_investigation_links", indexes = {
        @Index(name = "idx_tsril_source", columnList = "source_investigation_id"),
        @Index(name = "idx_tsril_target", columnList = "target_investigation_id")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uq_inv_link", columnNames = {"source_investigation_id", "target_investigation_id", "relationship_type"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RelatedInvestigationLinkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_investigation_id", nullable = false)
    private Long sourceInvestigationId;

    @Column(name = "target_investigation_id", nullable = false)
    private Long targetInvestigationId;

    @Column(name = "relationship_type", nullable = false, length = 64)
    private String relationshipType; // RELATED_TO, SAME_COMPANY, SAME_JOB, SHARED_REPORT, DUPLICATE_REPORT, FOLLOW_UP, REFERRED_FROM, PARENT_INVESTIGATION

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_by_id", nullable = false, length = 64)
    private String createdById;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}

