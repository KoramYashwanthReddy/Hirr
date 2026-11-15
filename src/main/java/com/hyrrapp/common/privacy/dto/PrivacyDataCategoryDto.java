package com.hyrrapp.common.privacy.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class PrivacyDataCategoryDto {
    private Long id;
    private String categoryCode;
    private String categoryName;
    private String sensitivityTier;
    private Integer retentionDurationDays;
    private Boolean isAnonymizable;
    private String description;
    private String storageLocation;
    private Instant createdAt;
    private Instant updatedAt;
}

