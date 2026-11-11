package com.hyrrapp.modules.fraudring.entity;

import com.hyrrapp.modules.fraudring.model.RelationshipType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_ring_relationship_evidence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRingRelationshipEvidenceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cluster_id", nullable = false)
    private FraudRingClusterEntity cluster;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "source_entity_id", nullable = false, length = 100)
    private String sourceEntityId;

    @Column(name = "target_entity_id", nullable = false, length = 100)
    private String targetEntityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "relationship_type", nullable = false, length = 64)
    private RelationshipType relationshipType;

    @Column(name = "evidence_strength", nullable = false)
    @Builder.Default
    private Double evidenceStrength = 0.50;

    @Column(name = "provenance_type", length = 64)
    private String provenanceType;

    @Column(name = "provenance_reference", length = 128)
    private String provenanceReference;

    @Column(name = "evidence_metadata_json", columnDefinition = "TEXT")
    private String evidenceMetadataJson;

    @Column(name = "observed_at", nullable = false)
    @Builder.Default
    private LocalDateTime observedAt = LocalDateTime.now();
}

