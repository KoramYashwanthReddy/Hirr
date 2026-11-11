package com.hyrrapp.modules.fraudring.model;

import lombok.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GraphEdge {
    private String sourceId;
    private String targetId;
    private RelationshipType relationshipType;

    @Builder.Default
    private double weight = 0.50;

    @Builder.Default
    private LocalDateTime observationTime = LocalDateTime.now();

    private String provenance;

    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();

    public String getEdgeKey() {
        return sourceId + "->" + targetId + ":" + relationshipType.name();
    }
}

