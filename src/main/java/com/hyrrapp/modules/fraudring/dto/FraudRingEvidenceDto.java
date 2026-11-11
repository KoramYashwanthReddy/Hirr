package com.hyrrapp.modules.fraudring.dto;

import com.hyrrapp.modules.fraudring.model.RelationshipType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRingEvidenceDto {
    private Long id;
    private Long clusterId;
    private String sourceEntityId;
    private String targetEntityId;
    private RelationshipType relationshipType;
    private Double evidenceStrength;
    private String provenanceType;
    private String provenanceReference;
    private String evidenceMetadataJson;
    private LocalDateTime observedAt;
}

