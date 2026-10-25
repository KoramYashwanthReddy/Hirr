package com.hyrrapp.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFeatureFlagRequest {
    private String name;
    private String description;
    private String category;
    private String owner;
    private Boolean enabled;
    private String status;
    private String environment;
    private String targetingScope;
    private Integer rolloutPercentage;
    private String tags;
}
