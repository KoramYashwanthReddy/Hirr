package com.hyrrapp.modules.fraudring.dto;

import com.hyrrapp.modules.fraudring.model.EntityType;
import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GraphNodeDto {
    private String id;
    private EntityType entityType;
    private String entityId;
    private String displayLabel;
    private Map<String, Object> metadata;
}

