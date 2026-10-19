package com.hyrrapp.modules.company.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "company_verification_sync_events",
        indexes = {
                @Index(name = "idx_verif_sync_company_case", columnList = "company_id, case_id"),
                @Index(name = "idx_verif_sync_created_at", columnList = "created_at DESC"),
                @Index(name = "idx_verif_sync_idempotency", columnList = "idempotency_key", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyVerificationSyncEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 100)
    private String eventId;

    @Column(name = "case_id", nullable = false)
    private Long caseId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 50)
    private VerificationCaseStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 50)
    private VerificationCaseStatus toStatus;

    @Column(name = "aggregate_version", nullable = false)
    private Long aggregateVersion;

    @Column(name = "actor_email", length = 150)
    private String actorEmail;

    @Column(name = "sync_status", nullable = false, length = 30)
    @Builder.Default
    private String syncStatus = "SUCCESS";

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "idempotency_key", length = 150, unique = true)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.syncStatus == null) {
            this.syncStatus = "SUCCESS";
        }
    }
}
