package com.hyrrapp.modules.recruitment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "final_hiring_confirmations",
        indexes = {
                @Index(name = "idx_fhc_workflow_id", columnList = "workflow_id"),
                @Index(name = "idx_fhc_app_id", columnList = "application_id"),
                @Index(name = "idx_fhc_candidate_id", columnList = "candidate_id"),
                @Index(name = "idx_fhc_company_id", columnList = "company_id"),
                @Index(name = "idx_fhc_idempotency_key", columnList = "idempotency_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FinalHiringConfirmation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workflow_id", nullable = false)
    private Long workflowId;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "candidate_id", nullable = false)
    private Long candidateId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "offer_id", nullable = false)
    private Long offerId;

    @Column(name = "offer_version", nullable = false)
    private Integer offerVersion;

    @Column(name = "confirmed_by_user_id", nullable = false)
    private Long confirmedByUserId;

    @Column(name = "confirmed_by_name", length = 150)
    private String confirmedByName;

    @Column(name = "confirmed_at", nullable = false)
    private LocalDateTime confirmedAt;

    @Column(name = "confirmation_notes", columnDefinition = "TEXT")
    private String confirmationNotes;

    @Column(name = "idempotency_key", length = 100, unique = true)
    private String idempotencyKey;

    @Column(name = "downstream_handoff_status", length = 50)
    @Builder.Default
    private String downstreamHandoffStatus = "COMPLETED";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.confirmedAt == null) {
            this.confirmedAt = LocalDateTime.now();
        }
        if (this.downstreamHandoffStatus == null) {
            this.downstreamHandoffStatus = "COMPLETED";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

