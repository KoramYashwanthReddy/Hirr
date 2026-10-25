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
                @Index(name = "idx_verif_audit_created", columnList = "created_at DESC"),
                @Index(name = "idx_verif_audit_category", columnList = "verification_case_id, event_category"),
                @Index(name = "idx_verif_audit_facing", columnList = "verification_case_id, is_company_facing"),
                @Index(name = "idx_verif_audit_doc_id", columnList = "document_id")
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
    @org.hibernate.annotations.OnDelete(action = org.hibernate.annotations.OnDeleteAction.CASCADE)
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

    @Column(name = "event_category", length = 50)
    @Builder.Default
    private String eventCategory = "GENERAL";

    @Column(name = "field_name", length = 500)
    private String fieldName;

    @Column(name = "previous_value", columnDefinition = "TEXT")
    private String previousValue;

    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    @Column(name = "outcome", length = 30)
    @Builder.Default
    private String outcome = "SUCCESS";

    @Column(name = "document_id")
    private Long documentId;

    @Column(name = "document_version")
    private Integer documentVersion;

    @Column(name = "document_checksum", length = 64)
    private String documentChecksum;

    @Column(name = "evidence_snapshot", columnDefinition = "TEXT")
    private String evidenceSnapshot;

    @Column(name = "is_company_facing", nullable = false)
    @Builder.Default
    private boolean isCompanyFacing = true;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.eventCategory == null || this.eventCategory.isBlank()) {
            this.eventCategory = "GENERAL";
        }
        if (this.outcome == null || this.outcome.isBlank()) {
            this.outcome = "SUCCESS";
        }
    }
}
