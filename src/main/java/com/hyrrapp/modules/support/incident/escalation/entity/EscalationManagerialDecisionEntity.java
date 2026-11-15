package com.hyrrapp.modules.support.incident.escalation.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "escalation_managerial_decisions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_emd_ref", columnNames = {"decision_reference"})
        },
        indexes = {
                @Index(name = "idx_emd_ref", columnList = "decision_reference"),
                @Index(name = "idx_emd_escalation_id", columnList = "escalation_id"),
                @Index(name = "idx_emd_complaint_id", columnList = "complaint_id"),
                @Index(name = "idx_emd_type", columnList = "decision_type"),
                @Index(name = "idx_emd_status", columnList = "decision_status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationManagerialDecisionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "decision_reference", nullable = false, unique = true, length = 64)
    private String decisionReference;

    @Column(name = "escalation_id")
    private Long escalationId;

    @Column(name = "complaint_id")
    private Long complaintId;

    @Column(name = "decision_type", nullable = false, length = 64)
    private String decisionType;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "rationale", nullable = false, columnDefinition = "TEXT")
    private String rationale;

    @Column(name = "follow_up_requirements", columnDefinition = "TEXT")
    private String followUpRequirements;

    @Column(name = "evidence_references", columnDefinition = "TEXT")
    private String evidenceReferences;

    @Column(name = "decision_status", nullable = false, length = 32)
    @Builder.Default
    private String decisionStatus = "ACTIVE";

    @Column(name = "superseded_by_id")
    private Long supersededById;

    @Column(name = "decision_maker_id", nullable = false, length = 64)
    private String decisionMakerId;

    @Column(name = "decision_maker_name", nullable = false)
    private String decisionMakerName;

    @Column(name = "decision_maker_role", length = 64)
    private String decisionMakerRole;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

