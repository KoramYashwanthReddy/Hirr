package com.hyrrapp.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureFlagDto {
    private Long id;
    private String name;
    private String flagKey;
    private String description;
    private String category;
    private String owner;
    private boolean enabled;
    private String status;
    private Long version;
    private String environment;
    private String targetingScope;
    private Integer rolloutPercentage;
    private String tags;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime archivedAt;
}
