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
public class FeatureDependencyHistoryResponse {

    private Long id;
    private Long dependencyId;
    private Long dependentFlagId;
    private Long requiredFlagId;
    private String action;
    private DependencyStatus previousStatus;
    private DependencyStatus newStatus;
    private String details;
    private String actor;
    private Long actorId;
    private Instant createdAt;
}
