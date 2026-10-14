package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.RolloutStatus;
import com.hyrrapp.modules.featureflag.entity.RolloutUnit;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RolloutResponse {

    private Long id;
    private Long featureFlagId;
    private String featureFlagKey;
    private String featureFlagName;
    private Long environmentId;
    private String environmentKey;
    private String environmentName;
    private String name;
    private String description;
    private Integer rolloutPercentage;
    private RolloutUnit rolloutUnit;
    private String assignmentSalt;
    private RolloutStatus status;
    private Long version;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime startedAt;
    private LocalDateTime pausedAt;
    private LocalDateTime stoppedAt;
    private LocalDateTime archivedAt;
}
