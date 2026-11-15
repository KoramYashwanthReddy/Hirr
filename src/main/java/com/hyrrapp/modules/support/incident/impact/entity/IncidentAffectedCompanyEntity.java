package com.hyrrapp.modules.support.incident.impact.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "incident_affected_companies",
        indexes = {
                @Index(name = "idx_iac_assessment_id", columnList = "assessment_id"),
                @Index(name = "idx_iac_company_id", columnList = "company_id"),
                @Index(name = "idx_iac_association_status", columnList = "association_status"),
                @Index(name = "idx_iac_is_removed", columnList = "is_removed")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentAffectedCompanyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assessment_id", nullable = false)
    private Long assessmentId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "company_name", nullable = false, length = 255)
    private String companyName;

    @Column(name = "association_status", nullable = false, length = 32)
    @Builder.Default
    private String associationStatus = "PROVISIONAL";

    @Column(name = "inclusion_basis", nullable = false, columnDefinition = "TEXT")
    private String inclusionBasis;

    @Column(name = "assessment_source", nullable = false, length = 128)
    @Builder.Default
    private String assessmentSource = "INTERNAL_TELEMETRY";

    @Column(name = "is_removed", nullable = false)
    @Builder.Default
    private Boolean isRemoved = false;

    @Column(name = "removal_reason", columnDefinition = "TEXT")
    private String removalReason;

    @Column(name = "removed_by_id", length = 64)
    private String removedById;

    @Column(name = "removed_by_name", length = 255)
    private String removedByName;

    @Column(name = "removed_at")
    private LocalDateTime removedAt;

    @Column(name = "created_by_id", nullable = false, length = 64)
    private String createdById;

    @Column(name = "created_by_name", nullable = false, length = 255)
    private String createdByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

