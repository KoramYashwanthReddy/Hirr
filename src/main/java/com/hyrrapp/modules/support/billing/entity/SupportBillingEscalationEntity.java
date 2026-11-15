package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_billing_escalations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sbesc_ref", columnNames = {"escalation_reference"})
        },
        indexes = {
                @Index(name = "idx_sbesc_case_id", columnList = "case_id"),
                @Index(name = "idx_sbesc_status", columnList = "escalation_status"),
                @Index(name = "idx_sbesc_target_team", columnList = "target_team"),
                @Index(name = "idx_sbesc_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportBillingEscalationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "escalation_reference", nullable = false, unique = true, length = 64)
    private String escalationReference;

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(name = "escalation_type", nullable = false, length = 64)
    private String escalationType;

    @Column(name = "target_team", nullable = false, length = 64)
    private String targetTeam;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "blocker_details", columnDefinition = "TEXT")
    private String blockerDetails;

    @Column(name = "evidence_references", columnDefinition = "TEXT")
    private String evidenceReferences;

    @Column(name = "escalation_status", nullable = false, length = 40)
    @Builder.Default
    private String escalationStatus = "PENDING";

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "escalated_by_id", nullable = false, length = 64)
    private String escalatedById;

    @Column(name = "escalated_by_name", nullable = false, length = 255)
    private String escalatedByName;

    @Column(name = "handled_by_id", length = 64)
    private String handledById;

    @Column(name = "handled_by_name", length = 255)
    private String handledByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;
}

