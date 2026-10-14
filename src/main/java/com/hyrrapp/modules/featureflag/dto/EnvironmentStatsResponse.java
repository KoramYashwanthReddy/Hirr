package com.hyrrapp.modules.featureflag.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnvironmentStatsResponse {

    private long totalEnvironments;
    private long activeEnvironments;
    private long inactiveEnvironments;
    private long archivedEnvironments;
    private String defaultEnvironmentKey;
    private String runtimeEnvironmentKey;
}
