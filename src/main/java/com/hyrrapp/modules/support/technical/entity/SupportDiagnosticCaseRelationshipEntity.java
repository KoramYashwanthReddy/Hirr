package com.hyrrapp.modules.support.technical.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_diagnostic_case_relationships",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sdcr_rel_id", columnNames = {"relationship_id"}),
                @UniqueConstraint(name = "uq_sdcr_source_target_type", columnNames = {"source_case_id", "target_case_id", "relationship_type"})
        },
        indexes = {
                @Index(name = "idx_sdcr_source_case", columnList = "source_case_id"),
                @Index(name = "idx_sdcr_target_case", columnList = "target_case_id"),
                @Index(name = "idx_sdcr_rel_type", columnList = "relationship_type")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportDiagnosticCaseRelationshipEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "relationship_id", nullable = false, unique = true, length = 64)
    private String relationshipId;

    @Column(name = "source_case_id", nullable = false, length = 64)
    private String sourceCaseId;

    @Column(name = "target_case_id", nullable = false, length = 64)
    private String targetCaseId;

    @Column(name = "relationship_type", nullable = false, length = 64)
    private String relationshipType;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

