package com.hyrrapp.modules.company.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "verification_audit_events",
        indexes = {
                @Index(name = "idx_verif_audit_case_id", columnList = "verification_case_id"),
                @Index(name = "idx_verif_audit_stage_id", columnList = "verification_stage_id"),
                @Index(name = "idx_verif_audit_created", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationAuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "verification_case_id", nullable = false)
    private CompanyVerificationCase verificationCase;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verification_stage_id")
    private VerificationStage verificationStage;

    @Column(name = "actor_email", nullable = false, length = 100)
    private String actorEmail;

    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_type", length = 50)
    private String actorType;

    @Column(name = "action", nullable = false, length = 50)
    private String action;

    @Column(name = "stage", length = 50)
    private String stage;

    @Column(name = "previous_status", length = 50)
    private String previousStatus;

    @Column(name = "new_status", length = 50)
    private String newStatus;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
