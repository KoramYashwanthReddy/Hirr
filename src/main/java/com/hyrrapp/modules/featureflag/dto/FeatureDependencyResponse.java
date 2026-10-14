package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.DependencyStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureDependencyResponse {

    private Long id;
    private Long dependentFlagId;
    private String dependentFlagKey;
    private String dependentFlagName;
    private Long requiredFlagId;
    private String requiredFlagKey;
    private String requiredFlagName;
    private DependencyStatus status;
    private String description;
    private Long version;
    private String createdBy;
    private String updatedBy;
    private Instant createdAt;
    private Instant updatedAt;
}
