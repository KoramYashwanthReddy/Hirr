package com.hyrrapp.modules.fraudring.dto;

import com.hyrrapp.modules.fraudring.model.EntityType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRingMemberDto {
    private Long id;
    private Long clusterId;
    private EntityType entityType;
    private String entityId;
    private String displayLabel;
    private String roleInCluster;
    private String metadataJson;
    private LocalDateTime addedAt;
}

