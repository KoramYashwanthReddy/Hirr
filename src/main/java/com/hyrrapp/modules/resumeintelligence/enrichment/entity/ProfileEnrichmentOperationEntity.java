package com.hyrrapp.modules.resumeintelligence.enrichment.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentOperationStatus;
import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.user.entity.UserDocument;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "profile_enrichment_operations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileEnrichmentOperationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrichment_key", nullable = false, unique = true, length = 64)
    private String enrichmentKey;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User candidate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "staging_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ResumeExtractionStagingEntity staging;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_version_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ResumeVersion resumeVersion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private UserDocument document;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private EnrichmentOperationStatus status = EnrichmentOperationStatus.PENDING;

    @Column(name = "fields_examined_count", nullable = false)
    @Builder.Default
    private int fieldsExaminedCount = 0;

    @Column(name = "fields_added_count", nullable = false)
    @Builder.Default
    private int fieldsAddedCount = 0;

    @Column(name = "fields_updated_count", nullable = false)
    @Builder.Default
    private int fieldsUpdatedCount = 0;

    @Column(name = "conflicts_count", nullable = false)
    @Builder.Default
    private int conflictsCount = 0;

    @Column(name = "duplicates_skipped_count", nullable = false)
    @Builder.Default
    private int duplicatesSkippedCount = 0;

    @Column(name = "failures_count", nullable = false)
    @Builder.Default
    private int failuresCount = 0;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "credit_operation_reference", length = 64)
    private String creditOperationReference;

    @Column(name = "billing_mode", length = 40)
    private String billingMode;

    @Column(name = "credit_reservation_reference", length = 64)
    private String creditReservationReference;

    @Column(name = "credit_consumption_tx_ref", length = 64)
    private String creditConsumptionTxRef;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "enrichment", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ProfileEnrichmentFieldChangeEntity> fieldChanges = new ArrayList<>();

    @OneToMany(mappedBy = "enrichment", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ProfileEnrichmentConflictEntity> conflicts = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

