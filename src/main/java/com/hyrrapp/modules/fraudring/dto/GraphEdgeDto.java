package com.hyrrapp.modules.fraudring.dto;

import com.hyrrapp.modules.fraudring.model.RelationshipType;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GraphEdgeDto {
    private String sourceId;
    private String targetId;
    private RelationshipType relationshipType;
    private Double weight;
    private LocalDateTime observationTime;
    private String provenance;
    private Map<String, Object> metadata;
}

