package com.hyrrapp.modules.fraudring.entity;

import com.hyrrapp.modules.fraudring.model.ClusterSeverity;
import com.hyrrapp.modules.fraudring.model.ClusterStatus;
import com.hyrrapp.modules.fraudring.model.FraudRingPatternCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "fraud_ring_clusters")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRingClusterEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cluster_reference", nullable = false, unique = true, length = 64)
    private String clusterReference;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "analysis_run_id")
    private FraudRingAnalysisRunEntity analysisRun;

    @Column(name = "cluster_name", nullable = false)
    private String clusterName;

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_pattern", nullable = false, length = 64)
    private FraudRingPatternCategory primaryPattern;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 32)
    @Builder.Default
    private ClusterSeverity severity = ClusterSeverity.MEDIUM;

    @Column(name = "risk_score", nullable = false)
    @Builder.Default
    private Integer riskScore = 50;

    @Column(name = "confidence_score", nullable = false)
    @Builder.Default
    private Double confidenceScore = 0.50;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private ClusterStatus status = ClusterStatus.DETECTED;

    @Column(name = "member_count", nullable = false)
    @Builder.Default
    private Integer memberCount = 0;

    @Column(name = "evidence_count", nullable = false)
    @Builder.Default
    private Integer evidenceCount = 0;

    @Column(name = "detection_reasons_json", columnDefinition = "TEXT")
    private String detectionReasonsJson;

    @Column(name = "supporting_signals_json", columnDefinition = "TEXT")
    private String supportingSignalsJson;

    @Column(name = "suggested_action")
    private String suggestedAction;

    @Column(name = "cluster_version", nullable = false)
    @Builder.Default
    private Integer clusterVersion = 1;

    @Column(name = "detected_at", nullable = false)
    @Builder.Default
    private LocalDateTime detectedAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "cluster", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<FraudRingClusterMemberEntity> members = new ArrayList<>();

    @OneToMany(mappedBy = "cluster", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<FraudRingRelationshipEvidenceEntity> evidence = new ArrayList<>();
}

