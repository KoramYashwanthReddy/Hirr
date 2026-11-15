package com.hyrrapp.modules.support.technical.reproduction.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_engineering_handoff_clarifications",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sehc_clarif_id", columnNames = {"clarification_id"})
        },
        indexes = {
                @Index(name = "idx_sehc_clarif_id", columnList = "clarification_id"),
                @Index(name = "idx_sehc_handoff_id", columnList = "handoff_id"),
                @Index(name = "idx_sehc_status", columnList = "status"),
                @Index(name = "idx_sehc_requested_at", columnList = "requested_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportEngineeringHandoffClarificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "clarification_id", nullable = false, unique = true, length = 64)
    private String clarificationId;

    @Column(name = "handoff_id", nullable = false, length = 64)
    private String handoffId;

    @Column(name = "question", nullable = false, columnDefinition = "TEXT")
    private String question;

    @Column(name = "requested_by_id", nullable = false, length = 128)
    private String requestedById;

    @Column(name = "requested_by_name", nullable = false, length = 128)
    private String requestedByName;

    @CreationTimestamp
    @Column(name = "requested_at", nullable = false, updatable = false)
    private LocalDateTime requestedAt;

    @Column(name = "response", columnDefinition = "TEXT")
    private String response;

    @Column(name = "responded_by_id", length = 128)
    private String respondedById;

    @Column(name = "responded_by_name", length = 128)
    private String respondedByName;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "attached_evidence_id", length = 64)
    private String attachedEvidenceId;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PENDING";
}

