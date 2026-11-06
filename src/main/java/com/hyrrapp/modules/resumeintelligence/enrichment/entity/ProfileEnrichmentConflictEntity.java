package com.hyrrapp.modules.resumeintelligence.enrichment.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentConflictCategory;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentConflictStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "profile_enrichment_conflicts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileEnrichmentConflictEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "enrichment_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private ProfileEnrichmentOperationEntity enrichment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User candidate;

    @Column(name = "section_name", nullable = false, length = 60)
    private String sectionName;

    @Column(name = "field_identifier", nullable = false, length = 120)
    private String fieldIdentifier;

    @Column(name = "existing_value", columnDefinition = "TEXT")
    private String existingValue;

    @Column(name = "proposed_value", columnDefinition = "TEXT")
    private String proposedValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "conflict_category", nullable = false, length = 60)
    private EnrichmentConflictCategory conflictCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private EnrichmentConflictStatus status = EnrichmentConflictStatus.UNRESOLVED;

    @Column(name = "resolution_strategy", length = 60)
    private String resolutionStrategy;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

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

