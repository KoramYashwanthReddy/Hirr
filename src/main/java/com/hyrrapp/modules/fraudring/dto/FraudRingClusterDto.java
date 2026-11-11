package com.hyrrapp.modules.fraudring.dto;

import com.hyrrapp.modules.fraudring.model.ClusterSeverity;
import com.hyrrapp.modules.fraudring.model.ClusterStatus;
import com.hyrrapp.modules.fraudring.model.FraudRingPatternCategory;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRingClusterDto {
    private Long id;
    private String clusterReference;
    private Long companyId;
    private Long analysisRunId;
    private String clusterName;
    private FraudRingPatternCategory primaryPattern;
    private ClusterSeverity severity;
    private Integer riskScore;
    private Double confidenceScore;
    private ClusterStatus status;
    private Integer memberCount;
    private Integer evidenceCount;
    private String detectionReasonsJson;
    private String supportingSignalsJson;
    private String suggestedAction;
    private Integer clusterVersion;
    private LocalDateTime detectedAt;
    private LocalDateTime updatedAt;
}

