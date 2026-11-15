package com.hyrrapp.common.tenant.isolation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.*;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class TenantResourceOwnershipDto {
    private String ruleId;
    private String resourceType;
    private String ownershipColumn;
    private String parentResourceType;
    private Boolean strictHierarchicalCheck;
    private String description;
    private Instant createdAt;
}

