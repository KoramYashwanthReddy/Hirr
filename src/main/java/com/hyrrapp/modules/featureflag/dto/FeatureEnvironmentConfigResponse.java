package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.FeatureFlagStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureEnvironmentConfigResponse {

    private Long id;
    private Long featureFlagId;
    private String featureFlagName;
    private String featureFlagKey;
    private String featureFlagCategory;
    private FeatureFlagStatus featureFlagStatus;
    private Long environmentId;
    private String environmentKey;
    private String environmentName;
    private boolean enabled;
    private Long version;
    private String updatedBy;
    private LocalDateTime updatedAt;
}
