package com.hyrrapp.modules.fraudring.model;

import lombok.*;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GraphNode {
    private String id;
    private EntityType entityType;
    private String entityId;
    private String displayLabel;

    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();

    public static String buildId(EntityType type, Object id) {
        return type.name() + ":" + id;
    }
}

