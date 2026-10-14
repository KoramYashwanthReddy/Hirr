package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureDependencyStatsResponse {

    private long totalDependencies;
    private long activeDependencies;
    private long inactiveDependencies;
    private long featuresWithDependencies;
}
