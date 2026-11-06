package com.hyrrapp.modules.resumeintelligence.enrichment.entity;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentChangeType;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentResolutionMethod;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "profile_enrichment_field_changes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileEnrichmentFieldChangeEntity {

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

    @Column(name = "previous_value", columnDefinition = "TEXT")
    private String previousValue;

    @Column(name = "proposed_value", columnDefinition = "TEXT")
    private String proposedValue;

    @Column(name = "applied_value", columnDefinition = "TEXT")
    private String appliedValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "change_type", nullable = false, length = 50)
    private EnrichmentChangeType changeType;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_method", nullable = false, length = 50)
    private EnrichmentResolutionMethod resolutionMethod;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}

