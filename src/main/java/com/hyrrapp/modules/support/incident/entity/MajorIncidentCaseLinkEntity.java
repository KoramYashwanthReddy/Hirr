package com.hyrrapp.modules.support.incident.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "major_incident_case_links",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_micl_link_id", columnNames = {"link_id"}),
                @UniqueConstraint(name = "uk_micl_incident_case", columnNames = {"incident_id", "case_id"})
        },
        indexes = {
                @Index(name = "idx_micl_incident_id", columnList = "incident_id"),
                @Index(name = "idx_micl_case_id", columnList = "case_id"),
                @Index(name = "idx_micl_case_reference", columnList = "case_reference")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentCaseLinkEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "link_id", nullable = false, unique = true, length = 64)
    private String linkId;

    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    @Column(name = "case_id", nullable = false, length = 64)
    private String caseId;

    @Column(name = "case_reference", nullable = false, length = 64)
    private String caseReference;

    @Column(name = "case_title", length = 255)
    private String caseTitle;

    @Column(name = "case_type", length = 64)
    @Builder.Default
    private String caseType = "SUPPORT_TICKET";

    @Column(name = "case_status", length = 64)
    private String caseStatus;

    @Column(name = "case_priority", length = 32)
    private String casePriority;

    @Column(name = "association_rationale", columnDefinition = "TEXT")
    private String associationRationale;

    @Column(name = "is_primary", nullable = false)
    @Builder.Default
    private Boolean isPrimary = false;

    @Column(name = "associated_by_id", nullable = false, length = 64)
    private String associatedById;

    @Column(name = "associated_by_name", nullable = false, length = 255)
    private String associatedByName;

    @CreationTimestamp
    @Column(name = "associated_at", nullable = false, updatable = false)
    private LocalDateTime associatedAt;
}

